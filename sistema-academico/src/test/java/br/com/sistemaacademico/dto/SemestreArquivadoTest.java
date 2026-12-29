package br.com.sistemaacademico.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SemestreArquivadoTest {

    private static SemestreArquivado.Materia materia(String media, int faltas, Integer permitidas) {
        return new SemestreArquivado.Materia(1L, "Banco de Dados", "Profa. Lima",
                media == null ? null : new BigDecimal(media), faltas, permitidas, false);
    }

    @Test
    @DisplayName("Média no Histórico tem o mesmo texto da lista: 7,25 não vira 7,2")
    void mediaComoNaLista() {
        assertEquals("7,25", materia("7.25", 0, null).mediaTexto());
        assertEquals("7,0", materia("7.00", 0, null).mediaTexto());
        assertEquals("8,5", materia("8.50", 0, null).mediaTexto());
        assertEquals("\u2014", materia(null, 0, null).mediaTexto());
    }

    @Test
    @DisplayName("Faltas mostram o limite permitido, não o total de aulas")
    void faltasComLimite() {
        assertEquals("6 de 7 permitidas", materia(null, 6, 7).faltasTexto());
        assertEquals("0 de 0 permitidas", materia(null, 0, 0).faltasTexto());
    }

    @Test
    @DisplayName("Sem limite informado, só conta as faltas")
    void faltasSemLimite() {
        assertEquals("1 falta", materia(null, 1, null).faltasTexto());
        assertEquals("2 faltas", materia(null, 2, null).faltasTexto());
        assertEquals("0 faltas", materia(null, 0, null).faltasTexto());
    }
}
