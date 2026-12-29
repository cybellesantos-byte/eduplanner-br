package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.DisciplinaRequest;
import br.com.sistemaacademico.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("DisciplinaValidator: faltas permitidas (opcional, de 0 até o total de aulas)")
class FaltasPermitidasValidatorTest {

    @Test
    @DisplayName("Vazio é aceito (sem acompanhamento), assim como 0, um valor comum e o total de aulas")
    void aceita() {
        for (Integer valor : new Integer[]{null, 0, 15, 30}) {
            assertDoesNotThrow(() -> DisciplinaValidator.validarCadastro(pedido(valor)), "" + valor);
        }
    }

    @Test
    @DisplayName("Negativo é recusado")
    void recusaNegativo() {
        ValidationException erro = assertThrows(ValidationException.class,
                () -> DisciplinaValidator.validarCadastro(pedido(-1)));

        assertEquals("Faltas permitidas não pode ser negativo.", erro.getMessage());
    }

    @Test
    @DisplayName("Maior que o total de aulas é recusado, no cadastro e na atualização")
    void recusaMaiorQueOTotal() {
        ValidationException erro = assertThrows(ValidationException.class,
                () -> DisciplinaValidator.validarCadastro(pedido(31)));

        assertEquals("Faltas permitidas não pode ser maior que o total de aulas.", erro.getMessage());
        assertThrows(ValidationException.class, () -> DisciplinaValidator.validarAtualizacao(pedido(31)));
    }

    private static DisciplinaRequest pedido(Integer faltasPermitidas) {
        DisciplinaRequest pedido = new DisciplinaRequest("Cálculo", "Prof. A", 60, 30);
        pedido.setFaltasPermitidas(faltasPermitidas);
        return pedido;
    }
}
