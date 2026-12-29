package br.com.sistemaacademico.dto;

/** Corpo do pedido para trocar a cor do tema: {"temaCor": "rosa"}. */
public class TemaCorRequest {

    private String temaCor;

    public TemaCorRequest() {
    }

    public TemaCorRequest(String temaCor) {
        this.temaCor = temaCor;
    }

    public String getTemaCor() {
        return temaCor;
    }

    public void setTemaCor(String temaCor) {
        this.temaCor = temaCor;
    }
}