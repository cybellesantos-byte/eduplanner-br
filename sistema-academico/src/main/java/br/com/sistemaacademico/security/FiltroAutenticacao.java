package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.model.SituacaoDeAcesso;
import br.com.sistemaacademico.repository.UsuarioRepository;
import com.auth0.jwt.interfaces.DecodedJWT;
import io.javalin.http.Context;
import io.javalin.http.Handler;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Porteiro das rotas protegidas. Um token de login só abre a porta se:
 *
 * 1. a assinatura e a validade do token estão corretas;
 * 2. a conta ainda existe e está ativa;
 * 3. o token foi emitido DEPOIS da última troca de senha.
 *
 * Os passos 2 e 3 exigem consultar o banco a cada pedido. É o preço de poder
 * "cancelar" um token, o que um JWT sozinho não permite: sem isso, quem roubou
 * um token continuaria entrando por até 24 horas mesmo depois de a dona trocar
 * a senha ou desativar a conta.
 */
public class FiltroAutenticacao implements Handler {

    private static final Logger logger =
            LoggerFactory.getLogger(FiltroAutenticacao.class);

    private static final String AUTHORIZATION_HEADER =
            "Authorization";

    private static final String BEARER_PREFIX =
            "Bearer ";

    private static final String USUARIO_ID_ATTRIBUTE =
            "usuarioId";

    private static final String TOKEN_SESSION_ATTRIBUTE =
            "token";

    static final String MENSAGEM_SESSAO_ENCERRADA =
            "Sua sessão terminou. Faça login novamente.";

    private final UsuarioRepository usuarioRepository;

    public FiltroAutenticacao(
            UsuarioRepository usuarioRepository
    ) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    public void handle(
            @NotNull Context ctx
    ) {
        String token = extrairToken(ctx);

        DecodedJWT tokenValidado =
                GeradorTokenJwt.validarToken(token);

        Long usuarioId =
                GeradorTokenJwt.extrairUsuarioId(tokenValidado);

        conferirSeATokenAindaVale(
                usuarioId,
                tokenValidado.getId(),
                tokenValidado.getIssuedAtAsInstant(),
                ctx
        );

        ctx.attribute(
                USUARIO_ID_ATTRIBUTE,
                usuarioId
        );

        logger.debug(
                "Autenticação validada. UsuarioId={}, Rota={}",
                usuarioId,
                ctx.path()
        );
    }

    private void conferirSeATokenAindaVale(
            Long usuarioId,
            String jti,
            Instant emitidoEm,
            Context ctx
    ) {
        SituacaoDeAcesso situacao =
                usuarioRepository
                        .buscarSituacaoDeAcesso(usuarioId, jti)
                        .orElse(null);

        if (situacao == null || !situacao.ativo()) {
            throw recusar("conta inexistente ou inativa", usuarioId, ctx);
        }

        if (situacao.tokenRevogado()) {
            throw recusar("acesso encerrado pelo Sair", usuarioId, ctx);
        }

        // O token guarda a hora em segundos; compara-se na mesma precisão.
        Instant trocaDaSenha =
                situacao.senhaAlteradaEm().truncatedTo(ChronoUnit.SECONDS);

        if (emitidoEm == null || emitidoEm.isBefore(trocaDaSenha)) {
            throw recusar("token anterior à troca de senha", usuarioId, ctx);
        }
    }

    private UnauthorizedException recusar(
            String motivo,
            Long usuarioId,
            Context ctx
    ) {
        logger.warn(
                "Token recusado ({}). UsuarioId={}, Rota={}",
                motivo,
                usuarioId,
                ctx.path()
        );

        // A mesma mensagem para qualquer motivo: quem tem o token não precisa
        // saber por que ele deixou de valer.
        return new UnauthorizedException(MENSAGEM_SESSAO_ENCERRADA);
    }

    private String extrairToken(
            Context ctx
    ) {
        String tokenDoHeader =
                extrairTokenDoHeader(ctx);

        if (tokenDoHeader != null) {
            return tokenDoHeader;
        }

        String tokenDaSessao =
                ctx.sessionAttribute(
                        TOKEN_SESSION_ATTRIBUTE
                );

        if (tokenDaSessao != null
                && !tokenDaSessao.isBlank()) {

            return tokenDaSessao;
        }

        logger.warn(
                "Tentativa de acesso sem token de autenticação. Rota={}",
                ctx.path()
        );

        throw new UnauthorizedException(
                "Token de autenticação não informado."
        );
    }

    private String extrairTokenDoHeader(
            Context ctx
    ) {
        String authorizationHeader =
                ctx.header(AUTHORIZATION_HEADER);

        if (authorizationHeader == null
                || authorizationHeader.isBlank()) {

            return null;
        }

        if (!authorizationHeader.startsWith(BEARER_PREFIX)) {

            logger.warn(
                    "Cabeçalho Authorization inválido. Rota={}",
                    ctx.path()
            );

            throw new UnauthorizedException(
                    "Formato do token inválido."
            );
        }

        return authorizationHeader.substring(
                BEARER_PREFIX.length()
        );
    }
}
