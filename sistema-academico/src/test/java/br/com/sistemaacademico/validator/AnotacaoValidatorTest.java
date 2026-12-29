package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.AnotacaoRequest;
import br.com.sistemaacademico.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes unitários do AnotacaoValidator")
class AnotacaoValidatorTest {

    private static final String TITULO_VALIDO = "Resumo da aula";
    private static final String CONTEUDO_VALIDO = "Conteúdo válido da anotação.";

    @Test
    @DisplayName("Deve validar anotação quando dados forem válidos")
    void deveValidarAnotacaoQuandoDadosForemValidos() {
        assertDoesNotThrow(() -> AnotacaoValidator.validar(criarRequestValido()));
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando request for nulo")
    void deveLancarValidationExceptionQuandoRequestForNulo() {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> AnotacaoValidator.validar(null));

        assertEquals("Dados da anotação são obrigatórios.", exception.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "  "})

    @DisplayName("Deve lançar ValidationException quando título for obrigatório")
    void deveLancarValidationExceptionQuandoTituloForObrigatorio(String titulo) {
        AnotacaoRequest request = criarRequest(titulo, CONTEUDO_VALIDO);

        ValidationException exception = assertThrows(ValidationException.class,
                () -> AnotacaoValidator.validar(request));

        assertEquals("Título é obrigatório.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"A", "AB"})
    @DisplayName("Deve lançar ValidationException quando título possuir menos de 3 caracteres")
    void deveLancarValidationExceptionQuandoTituloForMuitoCurto(String titulo) {
        AnotacaoRequest request = criarRequest(titulo, CONTEUDO_VALIDO);

        ValidationException exception = assertThrows(ValidationException.class,
                () -> AnotacaoValidator.validar(request));

        assertEquals("Título deve possuir no mínimo 3 caracteres.", exception.getMessage());
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando título exceder o limite permitido")
    void deveLancarValidationExcepetionQuandoTituloExcederLimitePermitido() {
        AnotacaoRequest request = criarRequest("A".repeat(101), CONTEUDO_VALIDO);

        ValidationException exception = assertThrows(ValidationException.class,
                () -> AnotacaoValidator.validar(request));

        assertEquals("Título excede o limite permitido.", exception.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "  "})
    @DisplayName("Deve lançar ValidationException quando conteúdo for obrigatório")
    void deveLancarValidationExceptionQuandoConteudoForObrigatorio(String conteudo) {
        AnotacaoRequest request = criarRequest(TITULO_VALIDO, conteudo);

        ValidationException exception = assertThrows(ValidationException.class,
                () -> AnotacaoValidator.validar(request));

        assertEquals("Conteúdo é obrigatório.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"A", "AB", "ABC", "ABCD"})
    @DisplayName("Deve lançar ValidationException quando conteúdo possuir menos de 5 caracteres")
    void deveLancarValidationExceptionQuandoConteudoForMuitoCurto(String conteudo) {
        AnotacaoRequest request = criarRequest(TITULO_VALIDO, conteudo);

        ValidationException exception = assertThrows(ValidationException.class,
                () -> AnotacaoValidator.validar(request));

        assertEquals("Conteúdo deve possuir no mínimo 5 caracteres.", exception.getMessage());
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando conteúdo exceder o limite permitido")
    void deveLancarValidationExceptionQuandoConteudoExcederLimitePermitido() {
        AnotacaoRequest request = criarRequest(TITULO_VALIDO, "A".repeat(5001));

        ValidationException exception = assertThrows(ValidationException.class,
                () -> AnotacaoValidator.validar(request));

        assertEquals("Conteúdo excede o limite permitido.", exception.getMessage());
    }

    @Test
    @DisplayName("Deve validar título e conteúdo com espaços nas extremidades")
    void deveValidarTituloEConteudoComEspacosNasExtremidades() {
        AnotacaoRequest request = criarRequest("   Resumo da aula   ", "   Conteúdo válido da anotação.   ");

        assertDoesNotThrow(() -> AnotacaoValidator.validar(request));
    }

    private AnotacaoRequest criarRequestValido() {
        return criarRequest(TITULO_VALIDO, CONTEUDO_VALIDO);
    }

    private AnotacaoRequest criarRequest(String titulo, String conteudo) {
        return new AnotacaoRequest(titulo, conteudo, 1L);
    }
}
