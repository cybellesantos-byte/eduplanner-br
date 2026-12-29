package br.com.sistemaacademico.dto;

/** Corpo do pedido para trocar o modo claro/escuro: {"temaModo": "escuro"}. */
public class TemaModoRequest {

    private String temaModo;

    public TemaModoRequest() {
    }

    public TemaModoRequest(String temaModo) {
        this.temaModo = temaModo;
    }

    public String getTemaModo() {
        return temaModo;
    }

    public void setTemaModo(String temaModo) {
        this.temaModo = temaModo;
    }
}
