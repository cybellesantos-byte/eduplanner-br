package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.UnauthorizedException;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("GeradorTokenJwt")
class GeradorTokenJwtTest {

    /** Chave que antes ficava escrita no código e que ninguém mais deve aceitar. */
    private static final String CHAVE_ANTIGA_CONHECIDA =
            "eduplanner-jwt-secret-2026";

    @Test
    @DisplayName("Sem chave configurada, gera uma chave aleatória forte")
    void semChaveGeraChaveAleatoriaForte() {
        String chave = GeradorTokenJwt.resolverChave(null);

        assertTrue(chave.length() >= GeradorTokenJwt.TAMANHO_MINIMO_DA_CHAVE);
        assertNotEquals(CHAVE_ANTIGA_CONHECIDA, chave);
    }

    @Test
    @DisplayName("Chave em branco é tratada como ausente")
    void chaveEmBrancoGeraChaveAleatoria() {
        String chave = GeradorTokenJwt.resolverChave("   ");

        assertTrue(chave.length() >= GeradorTokenJwt.TAMANHO_MINIMO_DA_CHAVE);
    }

    @Test
    @DisplayName("Cada chamada sem chave gera uma chave diferente")
    void chavesAleatoriasSaoDiferentes() {
        assertNotEquals(
                GeradorTokenJwt.resolverChave(null),
                GeradorTokenJwt.resolverChave(null)
        );
    }

    @Test
    @DisplayName("Recusa chave curta demais")
    void recusaChaveCurta() {
        assertThrows(
                IllegalStateException.class,
                () -> GeradorTokenJwt.resolverChave("curta")
        );
    }

    @Test
    @DisplayName("Aceita chave com o tamanho mínimo e a usa como veio")
    void aceitaChaveValida() {
        String chave = "a".repeat(GeradorTokenJwt.TAMANHO_MINIMO_DA_CHAVE);

        assertEquals(chave, GeradorTokenJwt.resolverChave(chave));
    }

    @Test
    @DisplayName("Rejeita token falsificado com a chave antiga que estava no código")
    void rejeitaTokenAssinadoComChaveAntiga() {
        String tokenFalso = JWT.create()
                .withIssuer("EduPlanner")
                .withSubject("1")
                .withClaim("usuarioId", 1L)
                .withClaim("email", "invasor@exemplo.com")
                .withExpiresAt(Instant.now().plusSeconds(3600))
                .sign(Algorithm.HMAC256(CHAVE_ANTIGA_CONHECIDA));

        assertThrows(
                UnauthorizedException.class,
                () -> GeradorTokenJwt.validarToken(tokenFalso)
        );
    }

    @Test
    @DisplayName("Token gerado pelo sistema é aceito e devolve o usuário")
    void tokenGeradoEhAceito() {
        String token = GeradorTokenJwt.gerarToken(7L, "aluna@exemplo.com");

        assertEquals(7L, GeradorTokenJwt.extrairUsuarioId(token));
    }
}
