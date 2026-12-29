package br.com.sistemaacademico.model;

/** Uma meta de tempo: quantos minutos estudar por semana, no geral (sem disciplina) ou de uma disciplina. */
public class MetaDeTempo {

    private Long id;
    private Long usuarioId;
    private Long disciplinaId;
    private int minutosPorSemana;

    public MetaDeTempo() {
    }

    public MetaDeTempo(Long id, Long usuarioId, Long disciplinaId, int minutosPorSemana) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.disciplinaId = disciplinaId;
        this.minutosPorSemana = minutosPorSemana;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    /** Nulo = meta geral (conta todo o estudo). */
    public Long getDisciplinaId() {
        return disciplinaId;
    }

    public void setDisciplinaId(Long disciplinaId) {
        this.disciplinaId = disciplinaId;
    }

    public int getMinutosPorSemana() {
        return minutosPorSemana;
    }

    public void setMinutosPorSemana(int minutosPorSemana) {
        this.minutosPorSemana = minutosPorSemana;
    }
}
