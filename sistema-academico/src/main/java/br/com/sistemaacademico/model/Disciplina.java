package br.com.sistemaacademico.model;

import br.com.sistemaacademico.enums.StatusDisciplina;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Disciplina {

    private Long id;
    private String nome;
    private String professor;
    private Integer cargaHoraria;
    private Integer totalAulas;
    private Integer faltas;
    /** Faltas que a instituição permite; nulo = a pessoa não informou (sem acompanhamento). */
    private Integer faltasPermitidas;
    private Integer cor;
    private StatusDisciplina status;
    private BigDecimal media;
    private Long usuarioId;
    private LocalDateTime dataCriacao;
    private LocalDateTime dataAtualizacao;

    public Disciplina() {
    }

    /*
     * Mantemos este construtor para não quebrar imediatamente
     * os códigos e testes que já criam disciplinas.
     */
    public Disciplina(
            Long id,
            String nome,
            String professor,
            Integer cargaHoraria,
            Integer totalAulas,
            Integer faltas,
            Long usuarioId,
            LocalDateTime dataCriacao,
            LocalDateTime dataAtualizacao
    ) {
        this(
                id,
                nome,
                professor,
                cargaHoraria,
                totalAulas,
                faltas,
                StatusDisciplina.EM_ANDAMENTO,
                null,
                usuarioId,
                dataCriacao,
                dataAtualizacao
        );
    }

    /*
     * Novo construtor completo, incluindo status e média.
     */
    public Disciplina(
            Long id,
            String nome,
            String professor,
            Integer cargaHoraria,
            Integer totalAulas,
            Integer faltas,
            StatusDisciplina status,
            BigDecimal media,
            Long usuarioId,
            LocalDateTime dataCriacao,
            LocalDateTime dataAtualizacao
    ) {
        this.id = id;
        this.nome = nome;
        this.professor = professor;
        this.cargaHoraria = cargaHoraria;
        this.totalAulas = totalAulas;
        this.faltas = faltas;
        this.status = status;
        this.media = media;
        this.usuarioId = usuarioId;
        this.dataCriacao = dataCriacao;
        this.dataAtualizacao = dataAtualizacao;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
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

    public Integer getFaltas() {
        return faltas;
    }

    public void setFaltas(Integer faltas) {
        this.faltas = faltas;
    }

    public StatusDisciplina getStatus() {
        return status;
    }

    public void setStatus(StatusDisciplina status) {
        this.status = status;
    }

    public BigDecimal getMedia() {
        return media;
    }

    public void setMedia(BigDecimal media) {
        this.media = media;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public LocalDateTime getDataCriacao() {
        return dataCriacao;
    }

    public void setDataCriacao(LocalDateTime dataCriacao) {
        this.dataCriacao = dataCriacao;
    }

    public LocalDateTime getDataAtualizacao() {
        return dataAtualizacao;
    }

    public void setDataAtualizacao(LocalDateTime dataAtualizacao) {
        this.dataAtualizacao = dataAtualizacao;
    }
}