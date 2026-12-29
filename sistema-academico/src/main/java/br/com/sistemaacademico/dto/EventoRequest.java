package br.com.sistemaacademico.dto;

import java.time.LocalDateTime;

public class EventoRequest {

    private String titulo;
    private String descricao;
    private String categoria;
    private LocalDateTime dataEvento;
    private Long disciplinaId;

    public EventoRequest() {
    }

    public EventoRequest(
            String titulo,
            String descricao,
            String categoria,
            LocalDateTime dataEvento
    ) {
        this.titulo = titulo;
        this.descricao = descricao;
        this.categoria = categoria;
        this.dataEvento = dataEvento;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getCategoria() {
        return categoria;
    }

    public LocalDateTime getDataEvento() {
        return dataEvento;
    }

    public Long getDisciplinaId() {
        return disciplinaId;
    }

    public void setDisciplinaId(Long disciplinaId) {
        this.disciplinaId = disciplinaId;
    }

    public void setTitulo(String titulo) {
        this.titulo = titulo;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public void setDataEvento(LocalDateTime dataEvento) {
        this.dataEvento = dataEvento;
    }
}
