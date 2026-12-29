package br.com.sistemaacademico.service;

import br.com.sistemaacademico.email.EnviadorEmail;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Usuario;
import br.com.sistemaacademico.repository.TokenRecuperacaoSenhaRepository;
import br.com.sistemaacademico.repository.UsuarioRepository;
import br.com.sistemaacademico.security.CodificadorSenha;
import br.com.sistemaacademico.security.GeradorTokenRecuperacao;
import br.com.sistemaacademico.validator.SenhaValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.concurrent.Executor;

public class RecuperacaoSenhaService {

    private static final Logger logger =
            LoggerFactory.getLogger(RecuperacaoSenhaService.class);

    static final long VALIDADE_EM_SEGUNDOS = 30 * 60;

    static final long JANELA_DO_LIMITE_EM_SEGUNDOS = 60 * 60;

    static final int LIMITE_DE_PEDIDOS_NA_JANELA = 3;

    static final String ASSUNTO =
            "EduPlanner: redefinição de senha";

    static final String MENSAGEM_LINK_INVALIDO =
            "Este link é inválido ou expirou. Peça um novo link de recuperação.";

    private final UsuarioRepository usuarioRepository;
    private final TokenRecuperacaoSenhaRepository tokenRepository;
    private final EnviadorEmail enviadorEmail;
    private final String urlBase;
    private final Executor executor;

    public RecuperacaoSenhaService(
            UsuarioRepository usuarioRepository,
            TokenRecuperacaoSenhaRepository tokenRepository,
            EnviadorEmail enviadorEmail,
            String urlBase,
            Executor executor
    ) {
        this.usuarioRepository = usuarioRepository;
        this.tokenRepository = tokenRepository;
        this.enviadorEmail = enviadorEmail;
        this.urlBase = urlBase;
        this.executor = executor;
    }

    public boolean disponivel() {
        return enviadorEmail.disponivel();
    }

    /**
     * Começa a recuperação: se a conta existir (ativa ou desativada) e não passou
     * do limite de pedidos, cria um token e manda o link por e-mail.
     *
     * O método NÃO diz se a conta existe: em todos os casos ele termina do
     * mesmo jeito. Quem chama deve mostrar sempre a mesma mensagem.
     */
    public void solicitar(String emailInformado) {

        if (!disponivel()) {
            throw new IllegalStateException(
                    "Recuperação de senha indisponível: e-mail não configurado."
            );
        }

        if (emailInformado == null || emailInformado.isBlank()) {
            throw new ValidationException("Informe o e-mail da sua conta.");
        }

        String email = emailInformado.trim().toLowerCase();

        Optional<Usuario> encontrado = email.contains("@")
                ? usuarioRepository.buscarPorEmail(email)
                : Optional.empty();

        // Conta DESATIVADA também recebe o link: é por ele que a pessoa volta (ao definir a senha
        // nova, a conta é reativada). Quem tem acesso ao e-mail já poderia redefinir a senha de uma
        // conta ativa, então isso não dá poder novo a ninguém.
        if (encontrado.isEmpty()) {
            logger.info("Pedido de recuperação ignorado: conta inexistente.");
            return;
        }

        Usuario usuario = encontrado.get();

        long pedidosRecentes = tokenRepository.contarCriadosNosUltimosSegundos(
                usuario.getId(),
                JANELA_DO_LIMITE_EM_SEGUNDOS
        );

        if (pedidosRecentes >= LIMITE_DE_PEDIDOS_NA_JANELA) {
            logger.warn(
                    "Pedido de recuperação ignorado: limite por hora atingido. UsuarioId={}",
                    usuario.getId()
            );
            return;
        }

        String token = GeradorTokenRecuperacao.gerar();

        tokenRepository.criar(
                usuario.getId(),
                GeradorTokenRecuperacao.hash(token),
                VALIDADE_EM_SEGUNDOS
        );

        enviarEmailEmSegundoPlano(usuario, token);
    }

    /**
     * O link ainda serve? Usado para mostrar a tela de nova senha ou, se o link
     * não vale mais, uma mensagem clara.
     */
    public boolean linkValido(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }

        return tokenRepository.estaValido(
                GeradorTokenRecuperacao.hash(token)
        );
    }

    public void redefinirSenha(
            String token,
            String novaSenha,
            String confirmacao
    ) {
        if (!linkValido(token)) {
            throw new ValidationException(MENSAGEM_LINK_INVALIDO);
        }

        // Valida a senha ANTES de consumir o token: uma senha fraca não pode
        // gastar o link da pessoa.
        SenhaValidator.validar(novaSenha);

        if (!novaSenha.equals(confirmacao)) {
            throw new ValidationException("A confirmação da senha não confere.");
        }

        boolean trocada = tokenRepository.redefinirSenha(
                GeradorTokenRecuperacao.hash(token),
                CodificadorSenha.gerarHash(novaSenha)
        );

        if (!trocada) {
            // O link venceu ou foi usado entre a conferência e a troca.
            throw new ValidationException(MENSAGEM_LINK_INVALIDO);
        }

        logger.info("Senha redefinida por link de recuperação.");
    }

    private void enviarEmailEmSegundoPlano(
            Usuario usuario,
            String token
    ) {
        String destinatario = usuario.getEmail();
        String texto = montarTexto(usuario.getNome(), token);
        Long usuarioId = usuario.getId();

        // Em segundo plano para que a resposta da tela não demore mais quando a
        // conta existe (o que denunciaria quais e-mails estão cadastrados) e
        // para que um servidor de e-mail lento não trave o usuário.
        executor.execute(() -> {
            try {
                enviadorEmail.enviar(destinatario, ASSUNTO, texto);

                logger.info(
                        "E-mail de recuperação enviado. UsuarioId={}",
                        usuarioId
                );

            } catch (RuntimeException e) {
                // Nunca registra o token nem o link.
                logger.error(
                        "Falha ao enviar e-mail de recuperação. UsuarioId={}, Erro={}",
                        usuarioId,
                        e.getClass().getSimpleName()
                );
            }
        });
    }

    String montarTexto(
            String nome,
            String token
    ) {
        String link = urlBase + "/redefinir-senha?token=" + token;

        return "Olá, " + nome + "!\n\n"
                + "Recebemos um pedido para redefinir a senha da sua conta no EduPlanner.\n\n"
                + "Para escolher uma senha nova, abra o link abaixo. Ele vale por "
                + (VALIDADE_EM_SEGUNDOS / 60)
                + " minutos e só pode ser usado uma vez:\n\n"
                + link + "\n\n"
                + "Se você não pediu isso, ignore este e-mail: a sua senha continua a mesma.\n";
    }
}
