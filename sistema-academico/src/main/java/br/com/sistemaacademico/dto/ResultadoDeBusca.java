package br.com.sistemaacademico.dto;

/** Um item encontrado pela busca. */
public class ResultadoDeBusca {

    private final String titulo;
    private final String detalhe;
    private final String link;

    public ResultadoDeBusca(String titulo, String detalhe, String link) {
        this.titulo = titulo;
        this.detalhe = detalhe;
        this.link = link;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDetalhe() {
        return detalhe;
    }

    public String getLink() {
        return link;
    }
}
