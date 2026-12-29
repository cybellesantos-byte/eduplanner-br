package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.MuitasTentativasException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Freio contra adivinhação de senha. Sem ele, um programa pode testar milhares
 * de senhas por minuto contra uma conta.
 *
 * Duas travas, ambas contando só tentativas ERRADAS numa janela de 15 minutos:
 *
 * 1. por conta + origem: 5 erros do mesmo endereço (IP) para o mesmo e-mail
 *    bloqueiam novas tentativas daquele IP naquele e-mail;
 * 2. por origem: 20 erros de um IP, em quaisquer e-mails, bloqueiam o IP (barra
 *    quem testa uma senha comum em muitas contas).
 *
 * Por que a trava de conta inclui o IP: se fosse só o e-mail, qualquer pessoa
 * poderia trancar a conta de outra apenas errando a senha dela de propósito.
 *
 * A trava vale igualmente para e-mails que não existem, então o bloqueio não
 * revela quais contas existem. Um login correto zera a contagem da conta.
 *
 * Limitação conhecida: a contagem fica na memória deste processo. Reiniciar o
 * sistema a zera, e vários servidores não compartilham a contagem. Para um
 * sistema de um servidor só, é suficiente.
 */
public class LimiteDeTentativasDeLogin {

    public static final int MAXIMO_POR_CONTA = 5;
    public static final int MAXIMO_POR_ORIGEM = 20;
    /** Somando todos os endereços: freia quem ataca uma conta trocando de IP. */
    public static final int MAXIMO_POR_EMAIL = 30;
    public static final long JANELA_EM_MS = 15 * 60 * 1000L;

    // Proteção da própria memória: com muitos e-mails inventados, o mapa não
    // cresce sem limite.
    private static final int LIMITE_DE_CHAVES = 50_000;

    private final LongSupplier relogioEmMs;
    private final int maximoPorConta;
    private final int maximoPorOrigem;
    private final Map<String, Deque<Long>> falhas = new HashMap<>();

    public LimiteDeTentativasDeLogin() {
        this(System::currentTimeMillis);
    }

    public LimiteDeTentativasDeLogin(LongSupplier relogioEmMs) {
        this(MAXIMO_POR_CONTA, MAXIMO_POR_ORIGEM, relogioEmMs);
    }

    public LimiteDeTentativasDeLogin(int maximoPorConta, int maximoPorOrigem) {
        this(maximoPorConta, maximoPorOrigem, System::currentTimeMillis);
    }

    public LimiteDeTentativasDeLogin(int maximoPorConta, int maximoPorOrigem, LongSupplier relogioEmMs) {
        if (maximoPorConta < 1 || maximoPorOrigem < 1) {
            throw new IllegalArgumentException("Os limites precisam ser de pelo menos 1.");
        }

        this.maximoPorConta = maximoPorConta;
        this.maximoPorOrigem = maximoPorOrigem;
        this.relogioEmMs = relogioEmMs;
    }

    /**
     * O freio dos CADASTROS. O limite por computador (20 contas por janela) vem de LIMITE_CADASTRO_POR_ORIGEM, para
     * um ambiente de testes que cria muitas contas seguidas poder aumentá-lo; em produção vale o padrão.
     */
    public static LimiteDeTentativasDeLogin paraCadastro() {
        String valor = System.getProperty("LIMITE_CADASTRO_POR_ORIGEM");

        if (valor == null || valor.isBlank()) {
            valor = System.getenv("LIMITE_CADASTRO_POR_ORIGEM");
        }

        if (valor == null || valor.isBlank()) {
            return new LimiteDeTentativasDeLogin();
        }

        try {
            return new LimiteDeTentativasDeLogin(MAXIMO_POR_CONTA, Integer.parseInt(valor.trim()));
        } catch (IllegalArgumentException erro) {
            throw new IllegalStateException("LIMITE_CADASTRO_POR_ORIGEM inválido: \"" + valor
                    + "\". Informe um número inteiro de 1 em diante.", erro);
        }
    }

    /**
     * Chamado ANTES de conferir a senha. Se a pessoa já estourou o limite,
     * lança a exceção (mesmo que a senha agora esteja certa).
     */
    public synchronized void verificar(String origem, String email) {
        long agora = relogioEmMs.getAsLong();

        long espera = Math.max(
                esperaParaLiberar(chaveDaConta(origem, email), maximoPorConta, agora),
                esperaParaLiberar(chaveDaOrigem(origem), maximoPorOrigem, agora)
        );

        if (temEmail(email)) {
            espera = Math.max(espera, esperaParaLiberar(chaveDoEmail(email), MAXIMO_POR_EMAIL, agora));
        }

        if (espera > 0) {
            throw new MuitasTentativasException((espera + 999) / 1000);
        }
    }

    public synchronized void registrarFalha(String origem, String email) {
        long agora = relogioEmMs.getAsLong();

        if (falhas.size() > LIMITE_DE_CHAVES) {
            descartarVencidas(agora);
        }

        anotar(chaveDaOrigem(origem), agora);

        if (falhas.size() <= LIMITE_DE_CHAVES) {
            anotar(chaveDaConta(origem, email), agora);
            if (temEmail(email)) {
                anotar(chaveDoEmail(email), agora);
            }
        }
    }

    public synchronized void registrarSucesso(String origem, String email) {
        falhas.remove(chaveDaConta(origem, email));
    }

    // ------------------------------------------------------------------

    private long esperaParaLiberar(String chave, int maximo, long agora) {
        Deque<Long> tentativas = falhas.get(chave);

        if (tentativas == null) {
            return 0;
        }

        while (!tentativas.isEmpty()
                && agora - tentativas.peekFirst() >= JANELA_EM_MS) {
            tentativas.pollFirst();
        }

        if (tentativas.isEmpty()) {
            falhas.remove(chave);
            return 0;
        }

        if (tentativas.size() < maximo) {
            return 0;
        }

        // Libera quando a falha mais antiga que conta sai da janela.
        long maisAntigaQueConta = tentativas.stream()
                .skip(tentativas.size() - maximo)
                .findFirst()
                .orElseThrow();

        return maisAntigaQueConta + JANELA_EM_MS - agora;
    }

    private void anotar(String chave, long agora) {
        falhas.computeIfAbsent(chave, k -> new ArrayDeque<>()).addLast(agora);
    }

    private void descartarVencidas(long agora) {
        falhas.values().removeIf(tentativas -> {
            while (!tentativas.isEmpty()
                    && agora - tentativas.peekFirst() >= JANELA_EM_MS) {
                tentativas.pollFirst();
            }
            return tentativas.isEmpty();
        });
    }

    private static String chaveDaOrigem(String origem) {
        return "origem:" + (origem == null ? "?" : origem);
    }

    // O e-mail entra só como hash: assim ele não fica guardado em texto na memória.
    private static boolean temEmail(String email) {
        return email != null && !email.isBlank();
    }

    private static String chaveDoEmail(String email) {
        return "email:" + hash(email.trim().toLowerCase());
    }

    private static String chaveDaConta(String origem, String email) {
        String normalizado = email == null ? "" : email.trim().toLowerCase();

        return "conta:" + (origem == null ? "?" : origem) + "|" + hash(normalizado);
    }

    private static String hash(String texto) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");

            return HexFormat.of().formatHex(
                    sha.digest(texto.getBytes(StandardCharsets.UTF_8))
            );

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
