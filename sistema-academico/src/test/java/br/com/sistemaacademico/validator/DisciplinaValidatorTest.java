package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.DisciplinaRequest;
import br.com.sistemaacademico.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes unitários do DisciplinaValidator")
class DisciplinaValidatorTest {

    private static final String NOME_VALIDO = "Programação Orientada a Objetos";
    private static final String PROFESSOR_VALIDO = "Rodrigo Silva";
    private static final Integer CARGA_HORARIA_VALIDA = 60;
    private static final Integer TOTAL_AULAS_VALIDO = 30;

    @Test
    @DisplayName("Deve validar cadastro quando dados forem válidos")
    void deveValidarCadastroQuandoDadosForemValidos() {
        assertDoesNotThrow(() -> DisciplinaValidator.validarCadastro(criarRequestValido()));
    }

    @Test
    @DisplayName("Deve validar atualização quando dados forem válidos")
    void deveValidarAtualizacaoQuandoDadosForemValidos() {
        assertDoesNotThrow(() -> DisciplinaValidator.validarAtualizacao(criarRequestValido()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("dadosInvalidos")
    @DisplayName("Deve lançar ValidationException quando dados forem inválidos")
    void deveLancarValidationExceptionQuandoDadosForemInvalidos(
            String cenario,
            DisciplinaRequest request,
            String mensagemEsperada
    ) {
        ValidationException exception = assertThrows(ValidationException.class,
                () -> DisciplinaValidator.validarCadastro(request));

        assertEquals(mensagemEsperada, exception.getMessage());
    }

    private static Stream<Arguments> dadosInvalidos() {
        return Stream.of(
                Arguments.of(
                        "request nulo",
                        null,
                        "Dados da disciplina são obrigatórios."
                ),
                Arguments.of(
                        "nome nulo",
                        criarRequest(null, PROFESSOR_VALIDO, CARGA_HORARIA_VALIDA, TOTAL_AULAS_VALIDO),
                        "Nome da disciplina é obrigatório."
                ),
                Arguments.of(
                        "nome vazio",
                        criarRequest("", PROFESSOR_VALIDO, CARGA_HORARIA_VALIDA, TOTAL_AULAS_VALIDO),
                        "Nome da disciplina é obrigatório."
                ),
                Arguments.of(
                        "nome muito curto",
                        criarRequest("PO", PROFESSOR_VALIDO, CARGA_HORARIA_VALIDA, TOTAL_AULAS_VALIDO),
                        "Nome da disciplina deve possuir no mínimo 3 caracteres."
                ),
                Arguments.of(
                        "nome muito grande",
                        criarRequest("A".repeat(101), PROFESSOR_VALIDO, CARGA_HORARIA_VALIDA, TOTAL_AULAS_VALIDO),
                        "Nome da disciplina excede o tamanho máximo permitido."
                ),
                Arguments.of(
                        "professor nulo",
                        criarRequest(NOME_VALIDO, null, CARGA_HORARIA_VALIDA, TOTAL_AULAS_VALIDO),
                        "Professor é obrigatório."
                ),
                Arguments.of(
                        "professor vazio",
                        criarRequest(NOME_VALIDO, "", CARGA_HORARIA_VALIDA,TOTAL_AULAS_VALIDO),
                        "Professor é obrigatório."
                ),
                Arguments.of(
                        "professor muito curto",
                        criarRequest(NOME_VALIDO, "Jo", CARGA_HORARIA_VALIDA, TOTAL_AULAS_VALIDO),
                        "Nome do professor deve possuir no mínimo 3 caracteres."
                ),
                Arguments.of(
                        "professor muito grande",
                        criarRequest(NOME_VALIDO, "A".repeat(101), CARGA_HORARIA_VALIDA, TOTAL_AULAS_VALIDO),
                        "Nome do professor excede o tamanho máximo permitido."
                ),
                Arguments.of(
                        "carga horária nula",
                        criarRequest(NOME_VALIDO, PROFESSOR_VALIDO, null, TOTAL_AULAS_VALIDO),
                        "Carga horária é obrigatória."
                ),
                Arguments.of(
                        "carga horária zero",
                        criarRequest(NOME_VALIDO, PROFESSOR_VALIDO, 0, TOTAL_AULAS_VALIDO),
                        "Carga horária deve ser maior que zero."
                ),
                Arguments.of(
                        "carga horária negativa",
                        criarRequest(NOME_VALIDO, PROFESSOR_VALIDO, -1, TOTAL_AULAS_VALIDO),
                        "Carga horária deve ser maior que zero."
                ),
                Arguments.of(
                        "carga horária acima do limite",
                        criarRequest(NOME_VALIDO, PROFESSOR_VALIDO, 501, TOTAL_AULAS_VALIDO),
                        "Carga horária excede o limite permitido."
                ),
                Arguments.of(
                        "total de aulas nulo",
                        criarRequest(NOME_VALIDO, PROFESSOR_VALIDO, CARGA_HORARIA_VALIDA, null),
                        "Total de aulas é obrigatório."
                ),
                Arguments.of(
                        "total de aulas zero",
                        criarRequest(NOME_VALIDO, PROFESSOR_VALIDO, CARGA_HORARIA_VALIDA, 0),
                        "Total de aulas deve ser maior que zero."
                ),
                Arguments.of(
                        "total de aulas negativo",
                        criarRequest(NOME_VALIDO, PROFESSOR_VALIDO, CARGA_HORARIA_VALIDA, -1),
                        "Total de aulas deve ser maior que zero."
                ),
                Arguments.of(
                        "total de aulas acima do limite",
                        criarRequest(NOME_VALIDO, PROFESSOR_VALIDO, CARGA_HORARIA_VALIDA, 301),
                        "Total de aulas excede o limite permitido."
                ),
                Arguments.of(
                        "total de aulas incompatível com carga horária",
                        criarRequest(NOME_VALIDO, PROFESSOR_VALIDO, 10, 21),
                        "Total de aulas incompatível com a carga horária informada."
                )
        );
    }

    private static DisciplinaRequest criarRequestValido() {
        return criarRequest(
                NOME_VALIDO,
                PROFESSOR_VALIDO,
                CARGA_HORARIA_VALIDA,
                TOTAL_AULAS_VALIDO
        );
    }

    private static DisciplinaRequest criarRequest(
            String nome,
            String professor,
            Integer cargaHoraria,
            Integer totalAulas
    ) {
        return new DisciplinaRequest(nome, professor, cargaHoraria, totalAulas);
    }
}