package br.com.sistemaacademico.model;

import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class Tarefa {

    private Long id;
    private String titulo;
    private String descricao;
    private LocalDate dataEntrega;
    private PrioridadeTarefa prioridade;
    private StatusTarefa status;
    private Long usuarioId;
    private Long disciplinaId; // OPCIONAL,PODE SER NULO
    private LocalDateTime dataCriacao;
    private LocalDateTime dataAtualizacao;

    public Tarefa() {
    }

    public Tarefa(Long id, String titulo, String descricao,
                  LocalDate dataEntrega, PrioridadeTarefa prioridade,
                  StatusTarefa status, Long usuarioId, Long disciplinaId,
                  LocalDateTime dataCriacao, LocalDateTime dataAtualizacao) {
        this.id = id;
        this.titulo = titulo;
        this.descricao = descricao;
        this.dataEntrega = dataEntrega;
        this.prioridade = prioridade;
        this.status = status;
        this.usuarioId = usuarioId;
        this.disciplinaId = disciplinaId;
        this.dataCriacao = dataCriacao;
        this.dataAtualizacao = dataAtualizacao;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitulo() {
        return titulo;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public LocalDate getDataEntrega() {
        return dataEntrega;
    }

    public void setDataEntrega(LocalDate dataEntrega) {
        this.dataEntrega = dataEntrega;
    }

    public PrioridadeTarefa getPrioridade() {
        return prioridade;
    }

    public void setPrioridade(PrioridadeTarefa prioridade) {
        this.prioridade = prioridade;
    }

    public StatusTarefa getStatus() {
        return status;
    }

    public void setStatus(StatusTarefa status) {
        this.status = status;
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

    public Long getDisciplinaId() {
        return disciplinaId;
    }

    public void setDisciplinaId(Long disciplinaId) {
        this.disciplinaId = disciplinaId;
    }
}
