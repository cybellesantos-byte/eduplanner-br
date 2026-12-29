package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes unitários do SenhaValidator")
class SenhaValidatorTest {

    private static final String SENHA_VALIDA = "Senha@123";

    @Test
    @DisplayName("Deve validar senha quando for válida")
    void deveValidarSenhaQuandoForValida() {
        assertDoesNotThrow(() -> SenhaValidator.validar(SENHA_VALIDA));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "  "})
    @DisplayName("Deve lançar ValidationException quando senha for obrigatória")
    void deveLancarValidationExceptionQuandoSenhaForObrigatoria(String senha) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> SenhaValidator.validar(senha));

        assertEquals("Senha é obrigatória.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "A@1bc",
            "Ab1@",
            "Aa1@123"
    })
    @DisplayName("Deve lançar ValidationException quando senha possuir menos de 8 caracteres")
    void deveLancarValidationExceptionQuandoSenhaForMuitoCurta(String senha) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> SenhaValidator.validar(senha));

        assertEquals("Senha deve possuir no mínimo 8 caracteres.", exception.getMessage());
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando senha exceder o tamanho máximo")
    void deveLancarValidationExceptionQuandoSenhaExcederTamanhoMaximo() {
        String senha = "Aa1@".repeat(26);

        ValidationException exception = assertThrows(ValidationException.class,
                () -> SenhaValidator.validar(senha));

        assertTrue(exception.getMessage()
                .startsWith("Senha excede o tamanho máximo permitido"));
    }

    @Test
    @DisplayName("Senha de exatamente 72 bytes é aceita (limite do BCrypt)")
    void aceitaSenhaDeExatamente72Bytes() {
        // 18 repetições de "Aa1@" = 72 caracteres ASCII = 72 bytes.
        String senha = "Aa1@".repeat(18);

        assertEquals(72, senha.getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
        assertDoesNotThrow(() -> SenhaValidator.validar(senha));
    }

    @Test
    @DisplayName("Senha de 73 bytes é recusada, com mensagem clara em vez de erro 500")
    void recusaSenhaDe73Bytes() {
        String senha = "Aa1@".repeat(18) + "b";

        ValidationException exception = assertThrows(ValidationException.class,
                () -> SenhaValidator.validar(senha));

        assertTrue(exception.getMessage().contains("72 bytes"));
    }

    @Test
    @DisplayName("O limite conta bytes: letras com acento ocupam 2 bytes")
    void limiteContaBytesEnaoCaracteres() {
        // 55 caracteres (cabem folgados em 72), mas 95 bytes por causa dos acentos.
        String senha = "Aá1@".repeat(5) + "é".repeat(35);

        assertTrue(senha.length() <= 72);
        assertTrue(senha.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72);
        assertThrows(ValidationException.class, () -> SenhaValidator.validar(senha));
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando senha possuir espaços")
    void deveLancarValidationExceptionQuandoSenhaPossuirEspacos() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> SenhaValidator.validar("Senha @123"));

        assertEquals("Senha não pode conter espaços.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "senha@123",
            "senha123@"
    })
    @DisplayName("Deve lançar ValidationException quando senha não possuir letra maiúscula")
    void deveLancarValidationExceptionQuandoSenhaNaoPossuirLetraMaiuscula(String senha) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> SenhaValidator.validar(senha));

        assertEquals("Senha deve conter pelo menos uma letra maiúscula.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SENHA@123",
            "ABC@12345"
    })
    @DisplayName("Deve lançar ValidationException quando senha não possuir letra minúscula")
    void deveLancarValidationExceptionQuandoSenhaNaoPossuirLetraMinuscula(String senha) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> SenhaValidator.validar(senha));

        assertEquals("Senha deve conter pelo menos uma letra minúscula.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Senha@Ab",
            "Abcdef@G"
    })
    @DisplayName("Deve lançar ValidationException quando senha não possuir número")
    void deveLancarValidationExceptionQuandoSenhaNaoPossuirNumero(String senha) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> SenhaValidator.validar(senha));

        assertEquals("Senha deve conter pelo menos um número.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Senha123",
            "Abc12345"
    })
    @DisplayName("Deve lançar ValidationException quando senha não possuir caractere especial")
    void deveLancarValidationExceptionQuandoSenhaNaoPossuirCaractereEspecial(String senha) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> SenhaValidator.validar(senha));

        assertEquals("Senha deve conter pelo menos um caractere especial.", exception.getMessage());
    }
}