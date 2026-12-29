package br.com.sistemaacademico.dto;

import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;

import java.time.LocalDate;

public class TarefaResponse {

    private final Long id;
    private final String titulo;
    private final String descricao;
    private final LocalDate dataEntrega;
    private final PrioridadeTarefa prioridade;
    private final StatusTarefa status;
    private final Long disciplinaId;

    public TarefaResponse(
            Long id,
            String titulo,
            String descricao,
            LocalDate dataEntrega,
            PrioridadeTarefa prioridade,
            StatusTarefa status,
            Long disciplinaId
    ) {
        this.id = id;
        this.titulo = titulo;
        this.descricao = descricao;
        this.dataEntrega = dataEntrega;
        this.prioridade = prioridade;
        this.status = status;
        this.disciplinaId = disciplinaId;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescricao() {
        return descricao;
    }

    public LocalDate getDataEntrega() {
        return dataEntrega;
    }

    public PrioridadeTarefa getPrioridade() {
        return prioridade;
    }

    public StatusTarefa getStatus() {
        return status;
    }

    public Long getDisciplinaId() {
        return disciplinaId;
    }
}
