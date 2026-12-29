package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.UnauthorizedException;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

public final class GeradorTokenJwt {

    private static final Logger logger =
            LoggerFactory.getLogger(GeradorTokenJwt.class);

    private static final String ISSUER = "EduPlanner";

    private static final long EXPIRACAO_EM_SEGUNDOS = 86400;

    /** Tamanho mínimo aceito para uma chave informada em JWT_SECRET. */
    static final int TAMANHO_MINIMO_DA_CHAVE = 32;

    private static final String SECRET = resolverChave(getConfig("JWT_SECRET"));

    private GeradorTokenJwt() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    /**
     * Chamado quando o sistema liga. Só de usar a classe, a chave é lida e
     * conferida; assim um JWT_SECRET inválido derruba o sistema na hora, e não
     * só quando a primeira pessoa tentar entrar.
     */
    public static void validarConfiguracao() {
        logger.info("Chave JWT carregada ({} caracteres).", SECRET.length());
    }

    public static String gerarToken(Long usuarioId, String email) {
        validarDados(usuarioId, email);

        Instant agora = Instant.now();
        Instant expiracao = agora.plusSeconds(EXPIRACAO_EM_SEGUNDOS);

        String token = JWT.create()
                .withIssuer(ISSUER)
                .withJWTId(java.util.UUID.randomUUID().toString())
                .withSubject(String.valueOf(usuarioId))
                .withClaim("usuarioId", usuarioId)
                .withClaim("email", email)
                .withIssuedAt(agora)
                .withExpiresAt(expiracao)
                .sign(getAlgorithm());

        logger.info("Token JWT gerado com sucesso para usuarioId={}", usuarioId);

        return token;
    }

    public static DecodedJWT validarToken(String token) {
        if (token == null || token.isBlank()) {
            logger.warn("Tentativa de autenticação sem token JWT.");
            throw new UnauthorizedException("Token JWT não informado.");
        }

        try {
            return JWT.require(getAlgorithm())
                    .withIssuer(ISSUER)
                    .build()
                    .verify(token);

        } catch (Exception e) {
            logger.warn("Token JWT inválido ou expirado.");

            throw new UnauthorizedException(
                    "Token inválido ou expirado.",
                    e
            );
        }
    }

    public static Long extrairUsuarioId(String token) {
        return extrairUsuarioId(validarToken(token));
    }

    public static Long extrairUsuarioId(DecodedJWT decodedJWT) {
        Long usuarioId = decodedJWT
                .getClaim("usuarioId")
                .asLong();

        if (usuarioId == null) {
            logger.warn("Token JWT sem usuarioId.");

            throw new UnauthorizedException(
                    "Token inválido: usuário não identificado."
            );
        }

        return usuarioId;
    }

    private static void validarDados(Long usuarioId, String email) {
        if (usuarioId == null) {
            throw new IllegalArgumentException(
                    "usuarioId é obrigatório para gerar token."
            );
        }

        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException(
                    "Email é obrigatório para gerar token."
            );
        }
    }

    private static Algorithm getAlgorithm() {
        return Algorithm.HMAC256(SECRET);
    }

    /**
     * Decide qual chave assina os tokens.
     * - Sem chave configurada: gera uma chave aleatória, só para esta execução.
     *   (Nenhuma chave conhecida fica escrita no código. Em contrapartida, os
     *   logins deixam de valer quando o sistema reinicia.)
     * - Chave curta demais: recusa, porque é fácil de adivinhar.
     * - Chave válida: usa como veio.
     */
    static String resolverChave(String configurada) {

        if (configurada == null || configurada.isBlank()) {
            logger.warn("JWT_SECRET não definido: usando uma chave aleatória "
                    + "temporária. Os logins serão perdidos a cada reinício. "
                    + "Defina JWT_SECRET para manter os logins.");
            return gerarChaveAleatoria();
        }

        if (configurada.length() < TAMANHO_MINIMO_DA_CHAVE) {
            throw new IllegalStateException(
                    "JWT_SECRET deve ter pelo menos "
                            + TAMANHO_MINIMO_DA_CHAVE + " caracteres."
            );
        }

        return configurada;
    }

    private static String gerarChaveAleatoria() {
        byte[] bytes = new byte[48];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * Lê uma configuração pela seguinte ordem:
     * 1. Propriedade da JVM (-DJWT_SECRET=...)
     * 2. Variável de ambiente (JWT_SECRET)
     * Se não existir em nenhuma, devolve null.
     */
    private static String getConfig(String nomeVariavel) {

        String valor = System.getProperty(nomeVariavel);

        if (valor == null || valor.isBlank()) {
            valor = System.getenv(nomeVariavel);
        }

        return valor;
    }
}