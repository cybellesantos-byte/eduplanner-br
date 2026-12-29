package br.com.sistemaacademico.dto;

import br.com.sistemaacademico.enums.StatusDisciplina;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Barras de média e de frequência de uma disciplina")
class DisciplinaResponseBarrasTest {

    private static DisciplinaResponse com(BigDecimal media, Double frequencia) {
        return new DisciplinaResponse(1L, "Cálculo", "Prof", 60, 30, 2, frequencia,
                StatusDisciplina.EM_ANDAMENTO, media);
    }

    @Test
    @DisplayName("a nota é mostrada com vírgula e sem perder casas: 7,0 · 8,5 · 7,25 · 10,0; sem nota, nulo")
    void notaComVirgula() {
        assertEquals("7,0", com(new BigDecimal("7.00"), 90.0).mediaTexto());
        assertEquals("8,5", com(new BigDecimal("8.50"), 90.0).mediaTexto());
        assertEquals("7,25", com(new BigDecimal("7.25"), 90.0).mediaTexto());
        assertEquals("10,0", com(BigDecimal.TEN, 90.0).mediaTexto());
        assertEquals(null, com(null, 90.0).mediaTexto());
    }

    @Test
    @DisplayName("a média de 0 a 10 vira barra de 0 a 100; sem média a barra fica vazia")
    void barraDaMedia() {
        assertEquals(75, com(new BigDecimal("7.5"), 90.0).mediaPercentual());
        assertEquals(100, com(BigDecimal.TEN, 90.0).mediaPercentual());
        assertEquals(0, com(BigDecimal.ZERO, 90.0).mediaPercentual());
        assertEquals(0, com(null, 90.0).mediaPercentual());
    }

    @Test
    @DisplayName("a barra da média nunca passa de 100 nem fica abaixo de 0, mesmo com valor fora do normal")
    void barraDaMediaTemLimites() {
        assertEquals(100, com(new BigDecimal("15"), 90.0).mediaPercentual());
        assertEquals(0, com(new BigDecimal("-3"), 90.0).mediaPercentual());
    }

    @Test
    @DisplayName("a frequência é arredondada e fica entre 0 e 100; sem dado, vazia")
    void barraDaFrequencia() {
        assertEquals(93, com(null, 92.6).frequenciaPercentual());
        assertEquals(100, com(null, 100.0).frequenciaPercentual());
        assertEquals(100, com(null, 130.0).frequenciaPercentual());
        assertEquals(0, com(null, -5.0).frequenciaPercentual());
        assertEquals(0, com(null, null).frequenciaPercentual());
    }
}
