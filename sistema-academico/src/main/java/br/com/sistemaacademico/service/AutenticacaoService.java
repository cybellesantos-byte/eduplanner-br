package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.LoginRequest;
import br.com.sistemaacademico.dto.LoginResponse;
import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.model.Usuario;
import br.com.sistemaacademico.repository.UsuarioRepository;
import br.com.sistemaacademico.security.GeradorTokenJwt;
import br.com.sistemaacademico.security.CodificadorSenha;
import br.com.sistemaacademico.security.TokenService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

public class AutenticacaoService {

    private static final Logger logger =
            LoggerFactory.getLogger(AutenticacaoService.class);

    private static final String MENSAGEM_CREDENCIAIS_INVALIDAS =
            "Email ou senha inválidos.";

    private final UsuarioRepository usuarioRepository;
    private final TokenService tokenService;

    public AutenticacaoService(
            UsuarioRepository usuarioRepository,
            TokenService tokenService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.tokenService = tokenService;
    }

    /**
     * Faz o login. Qualquer falha (e-mail desconhecido, senha errada ou conta
     * desativada) termina do MESMO jeito: a mesma mensagem e, quase, o mesmo
     * tempo. Assim, quem tenta o login não descobre quais e-mails existem nem
     * quais contas estão desativadas.
     */
    public LoginResponse autenticar(LoginRequest request) {
        validarRequest(request);

        String email = normalizarEmail(request.getEmail());

        Optional<Usuario> encontrado =
                usuarioRepository.buscarPorEmail(email);

        // A senha é sempre conferida com o BCrypt, mesmo quando o e-mail não
        // existe (contra um hash de mentira). Sem isso, e-mail inexistente
        // responderia em milissegundos e e-mail existente em ~250 ms, e a
        // diferença de tempo entregaria quais contas existem.
        String hashParaConferir = encontrado
                .map(Usuario::getSenha)
                .orElseGet(HashDeContaInexistente::valor);

        boolean senhaConfere = CodificadorSenha.verificar(
                request.getSenha(),
                hashParaConferir
        );

        if (encontrado.isEmpty()
                || !senhaConfere
                || !encontrado.get().isAtivo()) {

            registrarFalha(encontrado, senhaConfere);

            throw new UnauthorizedException(
                    MENSAGEM_CREDENCIAIS_INVALIDAS
            );
        }

        Usuario usuario = encontrado.get();

        atualizarHashAntigo(usuario, request.getSenha());

        String token = tokenService.gerarToken(
                usuario.getId(),
                usuario.getEmail()
        );

        logger.info(
                "Login realizado com sucesso. UsuarioId={}",
                usuario.getId()
        );

        return new LoginResponse(
                token,
                usuario.getId(),
                usuario.getNome(),
                usuario.getTemaCor(),
                usuario.getTemaModo()
        );
    }

    /** Se falhar, o login segue normal e a troca fica para a próxima vez. */
    private void atualizarHashAntigo(Usuario usuario, String senha) {
        if (!CodificadorSenha.precisaAtualizar(usuario.getSenha())) {
            return;
        }

        try {
            usuarioRepository.atualizarHash(
                    usuario.getId(),
                    usuario.getSenha(),
                    CodificadorSenha.gerarHash(senha)
            );
        } catch (RuntimeException erro) {
            logger.warn("Não foi possível atualizar o hash da senha. UsuarioId={}", usuario.getId(), erro);
        }
    }

    private void validarRequest(LoginRequest request) {
        if (request == null) {
            logger.warn("Tentativa de login com dados nulos.");
            lancarCredenciaisInvalidas();
        }

        if (campoVazio(request.getEmail()) || campoVazio(request.getSenha())) {
            logger.warn("Tentativa de login com email ou senha vazios.");
            lancarCredenciaisInvalidas();
        }
    }

    /**
     * O motivo real fica só no log (para quem opera o sistema) e NUNCA vai na
     * resposta. O e-mail digitado não é registrado: quem erra a digitação pode
     * ter colocado a senha no campo de e-mail.
     */
    private void registrarFalha(
            Optional<Usuario> encontrado,
            boolean senhaConfere
    ) {
        if (encontrado.isEmpty()) {
            logger.warn("Login recusado: e-mail não cadastrado.");
            return;
        }

        Usuario usuario = encontrado.get();

        if (!senhaConfere) {
            logger.warn(
                    "Login recusado: senha inválida. UsuarioId={}",
                    usuario.getId()
            );
            return;
        }

        logger.warn(
                "Login recusado: conta inativa. UsuarioId={}",
                usuario.getId()
        );
    }

    private String normalizarEmail(String email) {
        return email.trim().toLowerCase();
    }

    private boolean campoVazio(String valor) {
        return valor == null || valor.isBlank();
    }

    private void lancarCredenciaisInvalidas() {
        throw new UnauthorizedException(
                MENSAGEM_CREDENCIAIS_INVALIDAS
        );
    }

    /**
     * Hash de uma senha que não pertence a ninguém, calculado uma vez (com o
     * mesmo custo dos hashes reais) só para gastar o mesmo tempo de CPU.
     */
    /** "Sair": o token deixa de valer agora. Token inválido ou antigo (sem identificador) não precisa de nada. */
    public void encerrarAcesso(String token) {
        if (token == null || token.isBlank()) {
            return;
        }

        try {
            var lido = GeradorTokenJwt.validarToken(token);

            if (lido.getId() != null) {
                usuarioRepository.revogarToken(lido.getId(), lido.getExpiresAtAsInstant());
            }
        } catch (UnauthorizedException vencido) {
            // já não vale
        }
    }

    private static final class HashDeContaInexistente {

        private static final String VALOR =
                CodificadorSenha.gerarHash("senha-que-nao-pertence-a-ninguem");

        private static String valor() {
            return VALOR;
        }
    }
}
