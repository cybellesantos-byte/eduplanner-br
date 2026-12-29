package br.com.sistemaacademico.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class AnotacaoResponse {

    private LocalDateTime dataCriacao;

    private final Long id;
    private final String titulo;
    private final String conteudo;
    private final Long disciplinaId;

    public AnotacaoResponse(
            Long id,
            String titulo,
            String conteudo,
            Long disciplinaId
    ) {
        this.id = id;
        this.titulo = titulo;
        this.conteudo = conteudo;
        this.disciplinaId = disciplinaId;
    }

    public AnotacaoResponse(
            Long id,
            String titulo,
            String conteudo,
            Long disciplinaId,
            LocalDateTime dataCriacao
    ) {
        this(id, titulo, conteudo, disciplinaId);
        this.dataCriacao = dataCriacao;
    }

    /** "04/12/2026", para a tela; vazio se não se sabe. Fica fora do JSON da API. */
    @JsonIgnore
    public String getDataTexto() {
        return dataCriacao == null ? "" : dataCriacao.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getConteudo() {
        return conteudo;
    }

    public Long getDisciplinaId() {
        return disciplinaId;
    }
}