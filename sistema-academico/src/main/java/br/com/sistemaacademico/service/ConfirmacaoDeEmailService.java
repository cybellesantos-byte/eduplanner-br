package br.com.sistemaacademico.service;

import br.com.sistemaacademico.email.EnviadorEmail;
import br.com.sistemaacademico.repository.ConfirmacaoDeEmailRepository;
import br.com.sistemaacademico.security.GeradorTokenRecuperacao;
import br.com.sistemaacademico.security.LimiteDiario;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executor;

/**
 * Confirmação de e-mail no cadastro. Só vale quando há envio de e-mail configurado: sem ele ninguém conseguiria
 * receber o link, então as contas entram direto, como antes (computador local e testes).
 */
public class ConfirmacaoDeEmailService {

    private static final Logger logger = LoggerFactory.getLogger(ConfirmacaoDeEmailService.class);

    static final int LINKS_POR_DIA = 3;
    static final int TROCAS_POR_DIA = 3;

    private final LimiteDiario trocasPorConta = new LimiteDiario(TROCAS_POR_DIA);

    /** O aviso de "você já tem conta" não pode servir para lotar a caixa de alguém. */
    private final LimiteDiario avisosPorEndereco = new LimiteDiario(2);

    public static final String MENSAGEM_CADASTRO =
            "Enviamos um e-mail para você. Abra o link para confirmar e depois entre. "
                    + "Confira também a caixa de spam.";

    private final ConfirmacaoDeEmailRepository repository;
    private final EnviadorEmail enviador;
    private final String urlBase;
    private final Executor executor;

    public ConfirmacaoDeEmailService(ConfirmacaoDeEmailRepository repository, EnviadorEmail enviador,
                                     String urlBase, Executor executor) {
        this.repository = repository;
        this.enviador = enviador;
        this.urlBase = urlBase;
        this.executor = executor;
    }

    public boolean ativo() {
        return enviador.disponivel();
    }

    /** Conta recém-criada: fica pendente até a pessoa abrir o link. */
    public void iniciar(Long usuarioId, String nome, String email) {
        repository.marcarComoPendente(usuarioId);
        enviarLink(usuarioId, nome, email);
    }

    public boolean pendente(Long usuarioId) {
        return ativo() && repository.pendente(usuarioId);
    }

    public void enviarLink(Long usuarioId, String nome, String email) {
        if (repository.criadosNoUltimoDia(usuarioId) >= LINKS_POR_DIA) {
            return;
        }

        String token = GeradorTokenRecuperacao.gerar();
        repository.guardarToken(usuarioId, GeradorTokenRecuperacao.hash(token));

        enviar(email, "EduPlanner: confirme o seu e-mail",
                "Olá, " + nome + "!\n\n"
                        + "Para ativar a sua conta no EduPlanner, abra o link abaixo. Ele vale por 24 horas:\n\n"
                        + urlBase + "/confirmar-email?token=" + token + "\n\n"
                        + "Se você não criou essa conta, ignore este e-mail.\n");
    }

    /**
     * Cadastro com um e-mail que já tem conta: a tela responde igual a um cadastro novo, e só o dono do e-mail
     * fica sabendo.
     */
    public void avisarContaExistente(String email) {
        if (!avisosPorEndereco.permitir(email.trim().toLowerCase())) {
            return;
        }

        enviar(email.trim().toLowerCase(), "EduPlanner: você já tem uma conta",
                "Alguém tentou criar uma conta no EduPlanner com este e-mail, mas você já tem uma.\n\n"
                        + "Para entrar: " + urlBase + "/login\n"
                        + "Esqueceu a senha? " + urlBase + "/esqueci-senha\n\n"
                        + "Se não foi você, pode ignorar: nada mudou na sua conta.\n");
    }

    /**
     * Pede a troca do e-mail da conta. Quem pede recebe a mesma resposta com o endereço livre ou já usado por outra
     * pessoa: senão daria para descobrir quais e-mails têm conta. Por isso o limite é contado antes de saber.
     */
    public void pedirTroca(Long usuarioId, String nome, String emailAtual, String novoEmail, boolean emUso) {
        trocasPorConta.exigir(String.valueOf(usuarioId));

        if (emUso) {
            repository.descartarTroca(usuarioId);
            if (avisosPorEndereco.permitir(novoEmail)) {
                enviar(novoEmail, "EduPlanner: este e-mail já tem uma conta",
                        "Alguém tentou colocar este e-mail em outra conta do EduPlanner, mas ele já é da sua.\n\n"
                                + "Nada mudou. Se não foi você, pode ignorar.\n");
            }
        } else {
            String token = GeradorTokenRecuperacao.gerar();
            repository.guardarTroca(usuarioId, novoEmail, GeradorTokenRecuperacao.hash(token));
            enviar(novoEmail, "EduPlanner: confirme o seu novo e-mail",
                    "Olá, " + nome + "!\n\n"
                            + "Para passar a usar este e-mail na sua conta, abra o link abaixo. Ele vale por 24 horas:\n\n"
                            + urlBase + "/confirmar-troca-email?token=" + token + "\n\n"
                            + "Se você não pediu essa troca, ignore este e-mail.\n");
        }

        enviar(emailAtual, "EduPlanner: pedido para trocar o e-mail da sua conta",
                "Olá, " + nome + "!\n\n"
                        + "Pediram para trocar o e-mail da sua conta. Ele só muda depois de confirmado no endereço novo.\n\n"
                        + "Se não foi você, troque a sua senha agora (isso cancela o pedido):\n"
                        + urlBase + "/esqueci-senha\n");
    }

    public boolean trocaValida(String token) {
        return token != null && !token.isBlank() && repository.trocaValida(GeradorTokenRecuperacao.hash(token));
    }

    public boolean trocar(String token) {
        return token != null && !token.isBlank() && repository.trocar(GeradorTokenRecuperacao.hash(token));
    }

    public boolean linkValido(String token) {
        return token != null && !token.isBlank() && repository.tokenValido(GeradorTokenRecuperacao.hash(token));
    }

    public boolean confirmar(String token) {
        return token != null && !token.isBlank() && repository.confirmar(GeradorTokenRecuperacao.hash(token));
    }

    private void enviar(String destinatario, String assunto, String texto) {
        executor.execute(() -> {
            try {
                enviador.enviar(destinatario, assunto, texto);
            } catch (RuntimeException erro) {
                logger.warn("Falha ao enviar e-mail de cadastro. Erro={}", erro.getClass().getSimpleName());
            }
        });
    }
}
