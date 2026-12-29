package br.com.sistemaacademico.dto;

import java.math.BigDecimal;
import java.util.List;

public class DisciplinaDashboardResponse {

    private final List<DisciplinaResponse> disciplinas;
    private final Integer totalDisciplinas;
    private final Integer disciplinasEmAndamento;
    private final Integer disciplinasConcluidas;
    private final BigDecimal mediaGeral;
    private final Double frequenciaMedia;

    public DisciplinaDashboardResponse(
            List<DisciplinaResponse> disciplinas,
            Integer totalDisciplinas,
            Integer disciplinasEmAndamento,
            Integer disciplinasConcluidas,
            BigDecimal mediaGeral,
            Double frequenciaMedia
    ) {
        this.disciplinas = disciplinas;
        this.totalDisciplinas = totalDisciplinas;
        this.disciplinasEmAndamento = disciplinasEmAndamento;
        this.disciplinasConcluidas = disciplinasConcluidas;
        this.mediaGeral = mediaGeral;
        this.frequenciaMedia = frequenciaMedia;
    }

    public List<DisciplinaResponse> getDisciplinas() {
        return disciplinas;
    }

    public Integer getTotalDisciplinas() {
        return totalDisciplinas;
    }

    public Integer getDisciplinasEmAndamento() {
        return disciplinasEmAndamento;
    }

    public Integer getDisciplinasConcluidas() {
        return disciplinasConcluidas;
    }

    public String getMediaGeralTexto() {
        return DisciplinaResponse.formatarNota(mediaGeral);
    }

    public BigDecimal getMediaGeral() {
        return mediaGeral;
    }

    public Double getFrequenciaMedia() {
        return frequenciaMedia;
    }
}