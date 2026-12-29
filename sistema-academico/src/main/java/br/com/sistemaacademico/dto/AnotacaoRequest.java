package br.com.sistemaacademico.dto;

public class AnotacaoRequest {

    private String titulo;
    private String conteudo;
    private Long disciplinaId;

    public AnotacaoRequest() {
    }

    public AnotacaoRequest(
            String titulo,
            String conteudo,
            Long disciplinaId
    ) {
        this.titulo = titulo;
        this.conteudo = conteudo;
        this.disciplinaId = disciplinaId;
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

    public Long getDisciplinaId() {
        return disciplinaId;
    }

    public void setDisciplinaId(Long disciplinaId) {
        this.disciplinaId = disciplinaId;
    }
}