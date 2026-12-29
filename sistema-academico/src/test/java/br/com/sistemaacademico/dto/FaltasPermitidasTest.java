package br.com.sistemaacademico.dto;

import br.com.sistemaacademico.enums.SituacaoDeFaltas;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

@DisplayName("Faltas permitidas: situação e textos da disciplina")
class FaltasPermitidasTest {

    @Test
    @DisplayName("Sem limite informado não há o que acompanhar")
    void semLimite() {
        DisciplinaResponse d = disciplina(5, null);

        assertEquals(SituacaoDeFaltas.SEM_LIMITE, d.getSituacaoFaltas());
        assertNull(d.getFaltasRestantes());
        assertEquals("5", d.faltasTexto());
        assertEquals("", d.situacaoTexto());
    }

    @Test
    @DisplayName("Com limite de 10: ok até 7, atenção a partir de 8 (80%), no limite em 10 e acima em 11")
    void fronteiras() {
        assertEquals(SituacaoDeFaltas.OK, SituacaoDeFaltas.de(0, 10));
        assertEquals(SituacaoDeFaltas.OK, SituacaoDeFaltas.de(7, 10));
        assertEquals(SituacaoDeFaltas.ATENCAO, SituacaoDeFaltas.de(8, 10));
        assertEquals(SituacaoDeFaltas.ATENCAO, SituacaoDeFaltas.de(9, 10));
        assertEquals(SituacaoDeFaltas.NO_LIMITE, SituacaoDeFaltas.de(10, 10));
        assertEquals(SituacaoDeFaltas.EXCEDIDO, SituacaoDeFaltas.de(11, 10));
    }

    @Test
    @DisplayName("Limite zero: sem faltas já está no limite, e qualquer falta passa dele")
    void limiteZero() {
        assertEquals(SituacaoDeFaltas.NO_LIMITE, SituacaoDeFaltas.de(0, 0));
        assertEquals(SituacaoDeFaltas.EXCEDIDO, SituacaoDeFaltas.de(1, 0));
    }

    @Test
    @DisplayName("Textos: 'N de M', 'restam N', 'resta 1', 'no limite' e 'passou do limite'")
    void textos() {
        assertEquals("3 de 7", disciplina(3, 7).faltasTexto());
        assertEquals(4, disciplina(3, 7).getFaltasRestantes());
        assertEquals("restam 4", disciplina(3, 7).situacaoTexto());
        assertEquals("resta 1", disciplina(6, 7).situacaoTexto());
        assertEquals("no limite", disciplina(7, 7).situacaoTexto());
        assertEquals("passou do limite", disciplina(9, 7).situacaoTexto());
    }

    @Test
    @DisplayName("As faltas restantes nunca ficam negativas, mesmo acima do limite")
    void restantesNaoFicamNegativas() {
        assertEquals(0, disciplina(9, 7).getFaltasRestantes());
    }

    private static DisciplinaResponse disciplina(int faltas, Integer permitidas) {
        return new DisciplinaResponse(1L, "Cálculo", "Prof", 60, 30, faltas, 90.0, null, null, permitidas);
    }
}
