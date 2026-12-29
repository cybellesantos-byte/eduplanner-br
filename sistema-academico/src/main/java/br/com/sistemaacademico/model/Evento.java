package br.com.sistemaacademico.model;

import java.time.LocalDateTime;

public class Evento {

    private Long id;
    private Long usuarioId;

    private String titulo;
    private String descricao;
    private String categoria;

    private LocalDateTime dataEvento;
    private Long disciplinaId;

    public Evento() {
    }

    public Evento(
            Long id,
            Long usuarioId,
            String titutlo,
            String descricao,
            String categoria,
            LocalDateTime dataEvento
    ) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.titulo = titutlo;
        this.descricao = descricao;
        this.categoria = categoria;
        this.dataEvento = dataEvento;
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

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(String categoria) {
        this.categoria = categoria;
    }

    public LocalDateTime getDataEvento() {
        return dataEvento;
    }

    public void setDataEvento(LocalDateTime dataEvento) {
        this.dataEvento = dataEvento;
    }

    public Long getDisciplinaId() {
        return disciplinaId;
    }

    public void setDisciplinaId(Long disciplinaId) {
        this.disciplinaId = disciplinaId;
    }
}
