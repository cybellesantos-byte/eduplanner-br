package br.com.sistemaacademico.model;

import java.time.LocalDateTime;

public class Anotacao {

    private Long id;
    private String titulo;
    private String conteudo;

    private Long usuarioId;
    // É OPCIONAL,SE NÃO QUISER RELACIONAR , O BANCO DE DADOS ACEITARÁ
    private Long disciplinaId;

    private LocalDateTime dataCriacao;
    private LocalDateTime dataAtualizacao;

    public Anotacao() {
    }

    public Anotacao(Long id, String titulo, String conteudo, Long usuarioId,
                    Long disciplinaId, LocalDateTime dataCriacao,
                    LocalDateTime dataAtualizacao) {
        this.id = id;
        this.titulo = titulo;
        this.conteudo = conteudo;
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

    public String getConteudo() {
        return conteudo;
    }

    public void setConteudo(String conteudo) {
        this.conteudo = conteudo;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public void setUsuarioId(Long usuarioId) {
        this.usuarioId = usuarioId;
    }

    public Long getDisciplinaId() {
        return disciplinaId;
    }

    public void setDisciplinaId(Long disciplinaId) {
        this.disciplinaId = disciplinaId;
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
