package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.TarefaRequest;
import br.com.sistemaacademico.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes unitários do TarefaValidator")
class TarefaValidatorTest {

    private static final String TITULO_VALIDO = "Estudar para a prova";
    private static final String DESCRICAO_VALIDA = "Revisar os capítulos 1 a 5.";
    private static final String PRIORIDADE_VALIDA = "ALTA";
    private static final String STATUS_VALIDO = "PENDENTE";
    private static final Long DISCIPLINA_ID_VALIDO = 1L;

    @Test
    @DisplayName("Deve validar cadastro quando dados forem válidos")
    void deveValidarCadastroQuandoDadosForemValidos() {
        assertDoesNotThrow(() ->
                TarefaValidator.validarCadastro(criarRequestValido())
        );
    }

    @Test
    @DisplayName("Deve validar atualização quando dados forem válidos")
    void deveValidarAtualizacaoQuandoDadosForemValidos() {
        assertDoesNotThrow(() ->
                TarefaValidator.validarAtualizacao(criarRequestValido())
        );
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando request for nulo")
    void deveLancarValidationExceptionQuandoRequestForNulo() {
        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> TarefaValidator.validarCadastro(null)
        );

        assertEquals("Dados da tarefa são obrigatórios.", exception.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("Deve lançar ValidationException quando título for obrigatório")
    void deveLancarValidationExceptionQuandoTituloForObrigatorio(String titulo) {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> TarefaValidator.validarCadastro(
                        criarRequest(
                                titulo,
                                DESCRICAO_VALIDA,
                                LocalDate.now().plusDays(1),
                                PRIORIDADE_VALIDA,
                                STATUS_VALIDO,
                                DISCIPLINA_ID_VALIDO
                        )
                )
        );

        assertEquals("Título da tarefa é obrigatório.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"A", "AB"})
    @DisplayName("Deve lançar ValidationException quando título possuir menos de 3 caracteres")
    void deveLancarValidationExceptionQuandoTituloForMuitoCurto(String titulo) {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> TarefaValidator.validarCadastro(
                        criarRequest(
                                titulo,
                                DESCRICAO_VALIDA,
                                LocalDate.now().plusDays(1),
                                PRIORIDADE_VALIDA,
                                STATUS_VALIDO,
                                DISCIPLINA_ID_VALIDO
                        )
                )
        );

        assertEquals(
                "Título da tarefa deve possuir no mínimo 3 caracteres.",
                exception.getMessage()
        );
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando título exceder o tamanho máximo")
    void deveLancarValidationExceptionQuandoTituloExcederTamanhoMaximo() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> TarefaValidator.validarCadastro(
                        criarRequest(
                                "A".repeat(101),
                                DESCRICAO_VALIDA,
                                LocalDate.now().plusDays(1),
                                PRIORIDADE_VALIDA,
                                STATUS_VALIDO,
                                DISCIPLINA_ID_VALIDO
                        )
                )
        );

        assertEquals(
                "Título da tarefa excede o tamanho máximo permitido.",
                exception.getMessage()
        );
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando descrição exceder o tamanho máximo")
    void deveLancarValidationExceptionQuandoDescricaoExcederTamanhoMaximo() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> TarefaValidator.validarCadastro(
                        criarRequest(
                                TITULO_VALIDO,
                                "A".repeat(501),
                                LocalDate.now().plusDays(1),
                                PRIORIDADE_VALIDA,
                                STATUS_VALIDO,
                                DISCIPLINA_ID_VALIDO
                        )
                )
        );

        assertEquals(
                "Descrição da tarefa deve possuir no máximo 500 caracteres.",
                exception.getMessage()
        );
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando data de entrega for nula")
    void deveLancarValidationExceptionQuandoDataEntregaForNula() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> TarefaValidator.validarCadastro(
                        criarRequest(
                                TITULO_VALIDO,
                                DESCRICAO_VALIDA,
                                null,
                                PRIORIDADE_VALIDA,
                                STATUS_VALIDO,
                                DISCIPLINA_ID_VALIDO
                        )
                )
        );

        assertEquals("Data de entrega é obrigatória.", exception.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("Deve lançar ValidationException quando prioridade for obrigatória")
    void deveLancarValidationExceptionQuandoPrioridadeForObrigatoria(String prioridade) {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> TarefaValidator.validarCadastro(
                        criarRequest(
                                TITULO_VALIDO,
                                DESCRICAO_VALIDA,
                                LocalDate.now().plusDays(1),
                                prioridade,
                                STATUS_VALIDO,
                                DISCIPLINA_ID_VALIDO
                        )
                )
        );

        assertEquals("Prioridade da tarefa é obrigatória.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"URGENTE", "XXX", "123"})
    @DisplayName("Deve lançar ValidationException quando prioridade for inválida")
    void deveLancarValidationExceptionQuandoPrioridadeForInvalida(String prioridade) {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> TarefaValidator.validarCadastro(
                        criarRequest(
                                TITULO_VALIDO,
                                DESCRICAO_VALIDA,
                                LocalDate.now().plusDays(1),
                                prioridade,
                                STATUS_VALIDO,
                                DISCIPLINA_ID_VALIDO
                        )
                )
        );

        assertEquals("Prioridade da tarefa é inválida.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"AAA", "TESTE", "123"})
    @DisplayName("Deve lançar ValidationException quando status for inválido")
    void deveLancarValidationExceptionQuandoStatusForInvalido(String status) {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> TarefaValidator.validarCadastro(
                        criarRequest(
                                TITULO_VALIDO,
                                DESCRICAO_VALIDA,
                                LocalDate.now().plusDays(1),
                                PRIORIDADE_VALIDA,
                                status,
                                DISCIPLINA_ID_VALIDO
                        )
                )
        );

        assertEquals("Status da tarefa é inválido.", exception.getMessage());
    }

    @ParameterizedTest
    @ValueSource(longs = {0L, -1L, -10L})
    @DisplayName("Deve lançar ValidationException quando ID da disciplina for inválido")
    void deveLancarValidationExceptionQuandoDisciplinaIdForInvalido(Long disciplinaId) {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> TarefaValidator.validarCadastro(
                        criarRequest(
                                TITULO_VALIDO,
                                DESCRICAO_VALIDA,
                                LocalDate.now().plusDays(1),
                                PRIORIDADE_VALIDA,
                                STATUS_VALIDO,
                                disciplinaId
                        )
                )
        );

        assertEquals("ID da disciplina é inválido.", exception.getMessage());
    }
    @Test
    @DisplayName("Deve validar cadastro quando descrição for nula")
    void deveValidarCadastroQuandoDescricaoForNula() {
        TarefaRequest request = criarRequest(
                TITULO_VALIDO,
                null,
                LocalDate.now().plusDays(1),
                PRIORIDADE_VALIDA,
                STATUS_VALIDO,
                DISCIPLINA_ID_VALIDO
        );

        assertDoesNotThrow(() ->
                TarefaValidator.validarCadastro(request)
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    @DisplayName("Deve validar cadastro quando status não for informado")
    void deveValidarCadastroQuandoStatusNaoForInformado(String status) {
        TarefaRequest request = criarRequest(
                TITULO_VALIDO,
                DESCRICAO_VALIDA,
                LocalDate.now().plusDays(1),
                PRIORIDADE_VALIDA,
                status,
                DISCIPLINA_ID_VALIDO
        );

        assertDoesNotThrow(() ->
                TarefaValidator.validarCadastro(request)
        );
    }

    private TarefaRequest criarRequestValido() {
        return criarRequest(
                TITULO_VALIDO,
                DESCRICAO_VALIDA,
                LocalDate.now().plusDays(1),
                PRIORIDADE_VALIDA,
                STATUS_VALIDO,
                DISCIPLINA_ID_VALIDO
        );
    }

    private TarefaRequest criarRequest(
            String titulo,
            String descricao,
            LocalDate dataEntrega,
            String prioridade,
            String status,
            Long disciplinaId
    ) {
        return new TarefaRequest(
                titulo,
                descricao,
                dataEntrega,
                prioridade,
                status,
                disciplinaId
        );
    }

}