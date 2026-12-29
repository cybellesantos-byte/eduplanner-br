package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes unitários do NomeValidator")
class NomeValidatorTest {

    private static final String NOME_VALIDO = "Maria José";

    @Test
    @DisplayName("Deve validar nome quando for válido")
    void deveValidarNomeQuandoForValido() {
        assertDoesNotThrow(() -> NomeValidator.validar(NOME_VALIDO));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("Deve lançar exceção quando nome for obrigatório")
    void deveLancarExceptionQuandoNomeForObrigatorio(String nome) {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> NomeValidator.validar(nome)
        );

        assertEquals(
                "Nome é obrigatório.",
                exception.getMessage()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"A", "Jo"})
    @DisplayName("Deve lançar exceção quando nome possuir menos de 3 caracteres")
    void deveLancarExceptionQuandoNomeForMuitoCurto(String nome) {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> NomeValidator.validar(nome)
        );

        assertEquals(
                "Nome deve possuir no mínimo 3 caracteres.",
                exception.getMessage()
        );
    }

    @Test
    @DisplayName("Deve lançar exceção quando nome ultrapassar o tamanho máximo")
    void deveLancarExceptionQuandoNomeForMuitoGrande() {

        String nome = "A".repeat(151);

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> NomeValidator.validar(nome)
        );

        assertEquals(
                "Nome excede o tamanho máximo permitido.",
                exception.getMessage()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Maria123",
            "João@",
            "Pedro!",
            "Ana#",
            "Carlos_"
    })
    @DisplayName("Deve lançar exceção quando nome possuir caracteres inválidos")
    void deveLancarExceptionQuandoNomePossuirCaracteresInvalidos(String nome) {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> NomeValidator.validar(nome)
        );

        assertEquals(
                "Nome deve conter apenas letras e espaços.",
                exception.getMessage()
        );
    }

    @Test
    @DisplayName("Deve validar nome com espaços nas extremidades")
    void deveValidarNomeComEspacosNasExtremidades() {

        assertDoesNotThrow(() ->
                NomeValidator.validar("   Maria José   ")
        );
    }
}