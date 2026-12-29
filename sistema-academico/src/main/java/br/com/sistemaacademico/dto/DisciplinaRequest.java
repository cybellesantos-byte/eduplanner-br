package br.com.sistemaacademico.dto;

import br.com.sistemaacademico.enums.StatusDisciplina;

import java.math.BigDecimal;

public class DisciplinaRequest {

    private String nome;
    private String professor;
    private Integer cargaHoraria;
    private Integer totalAulas;
    private StatusDisciplina status;
    private BigDecimal media;
    /** Faltas que a instituição permite (opcional; vazio = sem acompanhamento). */
    private Integer faltasPermitidas;
    private Integer cor;

    public DisciplinaRequest() {
    }

    /*
     * Mantemos o construtor antigo para não quebrar
     * os testes e códigos existentes.
     */
    public DisciplinaRequest(
            String nome,
            String professor,
            Integer cargaHoraria,
            Integer totalAulas
    ) {
        this(
                nome,
                professor,
                cargaHoraria,
                totalAulas,
                null,
                null
        );
    }

    public DisciplinaRequest(
            String nome,
            String professor,
            Integer cargaHoraria,
            Integer totalAulas,
            StatusDisciplina status,
            BigDecimal media
    ) {
        this.nome = nome;
        this.professor = professor;
        this.cargaHoraria = cargaHoraria;
        this.totalAulas = totalAulas;
        this.status = status;
        this.media = media;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getProfessor() {
        return professor;
    }

    public void setProfessor(String professor) {
        this.professor = professor;
    }

    public Integer getCargaHoraria() {
        return cargaHoraria;
    }

    public void setCargaHoraria(Integer cargaHoraria) {
        this.cargaHoraria = cargaHoraria;
    }

    public Integer getTotalAulas() {
        return totalAulas;
    }

    public void setTotalAulas(Integer totalAulas) {
        this.totalAulas = totalAulas;
    }

    public StatusDisciplina getStatus() {
        return status;
    }

    public void setStatus(StatusDisciplina status) {
        this.status = status;
    }

    public Integer getCor() {
        return cor;
    }

    public void setCor(Integer cor) {
        this.cor = cor;
    }

    public Integer getFaltasPermitidas() {
        return faltasPermitidas;
    }

    public void setFaltasPermitidas(Integer faltasPermitidas) {
        this.faltasPermitidas = faltasPermitidas;
    }

    public BigDecimal getMedia() {
        return media;
    }

    public void setMedia(BigDecimal media) {
        this.media = media;
    }
}