package br.com.sistemaacademico.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Textos curtos do gráfico de estudo (DiaDeEstudo e duração compacta)")
class DiaDeEstudoTest {

    @Test
    @DisplayName("Duração compacta: 25min, 1h, 1h10, 1h05, e um traço quando não há nada")
    void textoCompacto() {
        assertEquals("—", AtividadePlanejadaResponse.textoCompacto(0));
        assertEquals("—", AtividadePlanejadaResponse.textoCompacto(-10));
        assertEquals("1min", AtividadePlanejadaResponse.textoCompacto(1));
        assertEquals("25min", AtividadePlanejadaResponse.textoCompacto(25));
        assertEquals("59min", AtividadePlanejadaResponse.textoCompacto(59));
        assertEquals("1h", AtividadePlanejadaResponse.textoCompacto(60));
        assertEquals("1h05", AtividadePlanejadaResponse.textoCompacto(65));
        assertEquals("1h10", AtividadePlanejadaResponse.textoCompacto(70));
        assertEquals("1h35", AtividadePlanejadaResponse.textoCompacto(95));
        assertEquals("2h", AtividadePlanejadaResponse.textoCompacto(120));
        assertEquals("5h38", AtividadePlanejadaResponse.textoCompacto(338));
        assertEquals("12h", AtividadePlanejadaResponse.textoCompacto(720));
    }

    @Test
    @DisplayName("O dia mostra planejado e estudado em texto curto, e o texto completo na dica")
    void textosDoDia() {
        DiaDeEstudo dia = new DiaDeEstudo(LocalDate.of(2026, 11, 16), true, 70, 1500, 58, 21);

        assertEquals("25min", dia.estudadoCompacto());
        assertEquals("1h10", dia.planejadoCompacto());
        assertEquals("25min", dia.estudadoTexto());
        assertEquals("1h 10min", dia.planejadoTexto());
        assertEquals("SEG 16: planejado 1h 10min, estudado 25min", dia.detalhe());
        assertTrue(dia.estudou());
    }

    @Test
    @DisplayName("Dia sem planejamento e sem estudo: traços, e não conta como dia estudado")
    void diaVazio() {
        DiaDeEstudo dia = new DiaDeEstudo(LocalDate.of(2026, 11, 17), false, 0, 0, 0, 0);

        assertEquals("—", dia.estudadoCompacto());
        assertEquals("—", dia.planejadoCompacto());
        assertEquals("—", dia.planejadoTexto());
        assertFalse(dia.estudou());
    }

    @Test
    @DisplayName("Menos de 1 minuto de estudo não conta como dia estudado")
    void quaseNada() {
        assertFalse(new DiaDeEstudo(LocalDate.of(2026, 11, 17), false, 0, 59, 0, 0).estudou());
        assertTrue(new DiaDeEstudo(LocalDate.of(2026, 11, 17), false, 0, 60, 0, 0).estudou());
    }

    @Test
    @DisplayName("A inicial do dia, para as bolinhas da constância: S T Q Q S S D")
    void inicialDosDias() {
        LocalDate segunda = LocalDate.of(2026, 11, 16);
        StringBuilder iniciais = new StringBuilder();

        for (int i = 0; i < 7; i++) {
            iniciais.append(new DiaDeEstudo(segunda.plusDays(i), false, 0, 0, 0, 0).inicial());
        }

        assertEquals("STQQSSD", iniciais.toString());
    }
}
