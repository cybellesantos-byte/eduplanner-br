package br.com.sistemaacademico.dto;

/**
 * Um aviso do sino.
 *
 * nivel: "erro" (atrasada), "alerta" (vence logo) ou "info" (agenda e resumo).
 */
public class Notificacao {

    private final String tipo;
    private final String nivel;
    private final String titulo;
    private final String detalhe;
    private final String link;

    public Notificacao(String tipo, String nivel, String titulo, String detalhe, String link) {
        this.tipo = tipo;
        this.nivel = nivel;
        this.titulo = titulo;
        this.detalhe = detalhe;
        this.link = link;
    }

    public String getTipo() {
        return tipo;
    }

    public String getNivel() {
        return nivel;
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
