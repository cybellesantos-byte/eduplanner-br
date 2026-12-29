package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.EventoRequest;
import br.com.sistemaacademico.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes unitários do EventoValidator")
class EventoValidatorTest {

    private static final String TITULO_VALIDO = "Prova de POO";
    private static final String DESCRICAO_VALIDA = "Estudar os conteúdos da unidade";
    private static final String CATEGORIA_VALIDA = "PROVA";

    @Test
    void deveValidarEventoQuandoDescricaoForNula() {
        EventoRequest request = criarRequest(
                TITULO_VALIDO,
                null,
                CATEGORIA_VALIDA,
                dataFutura()
        );

        assertDoesNotThrow(() -> EventoValidator.validarCadastro(request));
    }

    @Test
    void deveValidarCamposComEspacosNasExtremidades() {
        EventoRequest request = criarRequest(
                "   Prova de POO   ",
                "   Estudar os conteúdos da unidade.   ",
                "   prova   ",
                dataFutura()
        );

        assertDoesNotThrow(() -> EventoValidator.validarCadastro(request));
    }

    @ParameterizedTest
    @ValueSource(strings = {"prova", "trabalho", "seminario", "entrega", "lembrete", "outro"})
    void deveValidarCategoriaIgnorandoMaiusculasEMinusculas(String categoria) {
        EventoRequest request = criarRequest(
                TITULO_VALIDO,
                DESCRICAO_VALIDA,
                categoria,
                dataFutura()
        );

        assertDoesNotThrow(() -> EventoValidator.validarCadastro(request));
    }

    @Test
    void deveLancarValidationExceptionQuandoRequestForNulo() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventoValidator.validarCadastro(null));

        assertEquals("Dados do evento são obrigatórios.", exception.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "  "})
    void deveLancarValidationExceptionQuandoTituloForObrigatorio(String titulo) {
        EventoRequest request = criarRequest(
                titulo,
                DESCRICAO_VALIDA,
                CATEGORIA_VALIDA,
                dataFutura()
        );

        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventoValidator.validarCadastro(request));

        assertEquals("Título é obrigatório.", exception.getMessage());
    }

    @Test
    void deveLancarValidationExceptionQuandoTituloExcederTamanhoMaximo() {
        EventoRequest request = criarRequest(
                "A".repeat(101),
                DESCRICAO_VALIDA,
                CATEGORIA_VALIDA,
                dataFutura()
        );

        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventoValidator.validarCadastro(request));

        assertEquals("Título deve possuir no máximo 100 caracteres.", exception.getMessage());
    }

    @Test
    void deveLancarValidationExceptionQuandoDescricaoExcederTamanhoMaximo() {
        EventoRequest request = criarRequest(
                TITULO_VALIDO,
                "A".repeat(501),
                CATEGORIA_VALIDA,
                dataFutura()
        );

        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventoValidator.validarCadastro(request));

        assertEquals("Descrição deve possuir no máximo 500 caracteres.", exception.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "  "})
    void deveLancarValidationExceptionQuandoCategoriaForObrigatoria(String categoria) {
        EventoRequest request = criarRequest(
                TITULO_VALIDO,
                DESCRICAO_VALIDA,
                categoria,
                dataFutura()
        );

        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventoValidator.validarCadastro(request));

        assertEquals("Categoria é obrigatória.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"INVALIDA", "AULA", "REUNIAO", "ESTUDO"})
    void deveLancarValidationExceptionQuandoCategoriaForInvalida(String categoria) {
        EventoRequest request = criarRequest(
                TITULO_VALIDO,
                DESCRICAO_VALIDA,
                categoria,
                dataFutura()
        );

        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventoValidator.validarCadastro(request));

        assertEquals("Categoria inválida.", exception.getMessage());
    }

    @Test
    void deveLancarValidationExceptionQuandoDataForNula() {
        EventoRequest request = criarRequest(
                TITULO_VALIDO,
                DESCRICAO_VALIDA,
                CATEGORIA_VALIDA,
                null
        );

        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventoValidator.validarCadastro(request));

        assertEquals("Data do evento é obrigatória.", exception.getMessage());
    }

    @Test
    void deveLancarValidationExceptionQuandoDataForNoPassado() {
        EventoRequest request = criarRequest(
                TITULO_VALIDO,
                DESCRICAO_VALIDA,
                CATEGORIA_VALIDA,
                LocalDateTime.now().minusDays(1)
        );

        ValidationException exception = assertThrows(ValidationException.class,
                () -> EventoValidator.validarCadastro(request));

        assertEquals("Evento não pode ser criado no passado.", exception.getMessage());
    }

    private EventoRequest criarRequest(
            String titulo,
            String descricao,
            String categoria,
            LocalDateTime dataEvento
    ) {
        return new EventoRequest(titulo, descricao, categoria, dataEvento);
    }

    private static LocalDateTime dataFutura() {
        return LocalDateTime.now().plusDays(1);
    }
}
