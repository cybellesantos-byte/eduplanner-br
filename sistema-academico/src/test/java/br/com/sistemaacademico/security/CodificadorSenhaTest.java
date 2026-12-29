package br.com.sistemaacademico.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("CodificadorSenha")
class CodificadorSenhaTest {

    private static final String SENHA_72_BYTES = "Aa1@".repeat(18);

    @Test
    @DisplayName("A senha certa confere e a errada não")
    void confereASenhaCerta() {
        String hash = CodificadorSenha.gerarHash("Senha@123");

        assertTrue(CodificadorSenha.verificar("Senha@123", hash));
        assertFalse(CodificadorSenha.verificar("Senha@124", hash));
    }

    @Test
    @DisplayName("O hash nunca contém a senha e é diferente a cada vez (sal aleatório)")
    void hashTemSal() {
        String hash1 = CodificadorSenha.gerarHash("Senha@123");
        String hash2 = CodificadorSenha.gerarHash("Senha@123");

        assertFalse(hash1.contains("Senha@123"));
        assertNotEquals(hash1, hash2);
    }

    @Test
    @DisplayName("Senha de exatamente 72 bytes é aceita")
    void aceita72Bytes() {
        String hash = assertDoesNotThrow(() -> CodificadorSenha.gerarHash(SENHA_72_BYTES));

        assertTrue(CodificadorSenha.verificar(SENHA_72_BYTES, hash));
    }

    @Test
    @DisplayName("Gerar hash de senha com mais de 72 bytes é recusado, em vez de truncar em silêncio")
    void naoTruncaEmSilencio() {
        IllegalArgumentException erro = assertThrows(
                IllegalArgumentException.class,
                () -> CodificadorSenha.gerarHash(SENHA_72_BYTES + "x")
        );

        // A mensagem é a do nosso código (e não a da biblioteca de BCrypt, que
        // também recusaria): prova que a checagem é nossa e explica o motivo.
        assertEquals("Senha maior que 72 bytes.", erro.getMessage());
    }

    @Test
    @DisplayName("Conferir senha com mais de 72 bytes dá falso, sem erro")
    void verificarSenhaGrandeDaFalso() {
        String hash = CodificadorSenha.gerarHash("Senha@123");

        assertFalse(CodificadorSenha.verificar(SENHA_72_BYTES + "x", hash));
    }

    @Test
    @DisplayName("O limite conta bytes: 40 letras acentuadas já passam de 72 bytes")
    void limiteContaBytes() {
        String acentuada = "é".repeat(40);

        assertThrows(
                IllegalArgumentException.class,
                () -> CodificadorSenha.gerarHash(acentuada)
        );
    }

    @Test
    @DisplayName("Hash novo não precisa de atualização; hash com custo antigo precisa")
    void precisaAtualizarSoOCustoAntigo() {
        assertFalse(CodificadorSenha.precisaAtualizar(CodificadorSenha.gerarHash("Senha@123")));
        assertTrue(CodificadorSenha.precisaAtualizar("$2a$12$qualquercoisa"));
    }
}
