package br.com.sistemaacademico.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("GeradorTokenRecuperacao")
class GeradorTokenRecuperacaoTest {

    @Test
    @DisplayName("O token tem 256 bits e só caracteres seguros para um link")
    void tokenTemTamanhoECaracteresSeguros() {
        String token = GeradorTokenRecuperacao.gerar();

        // 32 bytes em Base64 sem preenchimento = 43 caracteres.
        assertEquals(43, token.length());
        assertTrue(token.matches("[A-Za-z0-9_-]+"));
    }

    @Test
    @DisplayName("Tokens gerados nunca se repetem")
    void tokensNaoSeRepetem() {
        Set<String> tokens = new HashSet<>();

        for (int i = 0; i < 1000; i++) {
            tokens.add(GeradorTokenRecuperacao.gerar());
        }

        assertEquals(1000, tokens.size());
    }

    @Test
    @DisplayName("O hash tem 64 caracteres hexadecimais")
    void hashTemFormatoEsperado() {
        String hash = GeradorTokenRecuperacao.hash("qualquer-token");

        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]{64}"));
    }

    @Test
    @DisplayName("O mesmo token sempre gera o mesmo hash")
    void hashEhDeterministico() {
        assertEquals(
                GeradorTokenRecuperacao.hash("abc"),
                GeradorTokenRecuperacao.hash("abc")
        );
    }

    @Test
    @DisplayName("Tokens diferentes geram hashes diferentes")
    void tokensDiferentesGeramHashesDiferentes() {
        assertNotEquals(
                GeradorTokenRecuperacao.hash("abc"),
                GeradorTokenRecuperacao.hash("abd")
        );
    }

    @Test
    @DisplayName("O hash não revela o token")
    void hashNaoContemOToken() {
        String token = GeradorTokenRecuperacao.gerar();

        assertTrue(!GeradorTokenRecuperacao.hash(token).contains(token));
    }

    @Test
    @DisplayName("Espaços em volta do token não mudam o hash")
    void espacosSaoIgnorados() {
        assertEquals(
                GeradorTokenRecuperacao.hash("abc"),
                GeradorTokenRecuperacao.hash("  abc \n")
        );
    }

    @Test
    @DisplayName("Recusa token vazio ou nulo")
    void recusaTokenVazio() {
        assertThrows(
                IllegalArgumentException.class,
                () -> GeradorTokenRecuperacao.hash(null)
        );
        assertThrows(
                IllegalArgumentException.class,
                () -> GeradorTokenRecuperacao.hash("   ")
        );
    }
}
