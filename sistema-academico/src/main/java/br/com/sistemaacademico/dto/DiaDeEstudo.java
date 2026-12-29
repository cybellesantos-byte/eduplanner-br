package br.com.sistemaacademico.dto;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Um dia da semana no gráfico do tempo de estudo: quanto foi planejado e quanto foi estudado.
 *
 * @param planejadoMin  soma da duração das atividades planejadas para o dia (atividade sem duração não entra)
 * @param estudadoSeg   soma do tempo estudado nas sessões do cronômetro que COMEÇARAM nesse dia
 * @param planejadoPct  0 a 100: o tamanho da barra do planejado, em relação ao maior valor da semana
 * @param estudadoPct   idem, para o estudado
 */
public record DiaDeEstudo(
        LocalDate dia,
        boolean hoje,
        int planejadoMin,
        long estudadoSeg,
        int planejadoPct,
        int estudadoPct
) {

    private static final Locale PT_BR = Locale.of("pt", "BR");

    public long estudadoMin() {
        return estudadoSeg / 60;
    }

    public boolean estudou() {
        return estudadoSeg >= 60;
    }

    /** "SEG", "TER"... ("SÁB" com acento). */
    public String nomeCurto() {
        String nome = dia.getDayOfWeek().getDisplayName(TextStyle.FULL, PT_BR);

        return nome.substring(0, 3).toUpperCase(PT_BR);
    }

    /** A inicial do dia ("S", "T", "Q"...), para as bolinhas da constância. */
    public String inicial() {
        return nomeCurto().substring(0, 1);
    }

    public int diaDoMes() {
        return dia.getDayOfMonth();
    }

    /** "1h 30min", ou um traço quando nada foi planejado. */
    public String planejadoTexto() {
        return planejadoMin <= 0 ? "—" : AtividadePlanejadaResponse.textoDeDuracao(planejadoMin);
    }

    /** "45min", ou um traço quando não se estudou. */
    public String estudadoTexto() {
        return estudadoMin() <= 0 ? "—" : AtividadePlanejadaResponse.textoDeDuracao((int) estudadoMin());
    }

    /** O estudado em texto curto ("1h35"), para embaixo da coluna. */
    public String estudadoCompacto() {
        return AtividadePlanejadaResponse.textoCompacto(estudadoMin());
    }

    /** O planejado em texto curto ("1h10"), para embaixo da coluna. */
    public String planejadoCompacto() {
        return AtividadePlanejadaResponse.textoCompacto(planejadoMin);
    }

    /** O texto completo do dia, para o leitor de tela e para a dica ao passar o mouse. */
    public String detalhe() {
        return nomeCurto() + " " + diaDoMes() + ": planejado " + planejadoTexto() + ", estudado " + estudadoTexto();
    }
}
