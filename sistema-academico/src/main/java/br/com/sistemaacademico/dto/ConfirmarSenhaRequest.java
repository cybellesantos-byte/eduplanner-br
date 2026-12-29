package br.com.sistemaacademico.dto;

/**
 * Corpo dos pedidos que só valem se a pessoa confirmar a senha de hoje (por exemplo, desativar a conta pela API).
 */
public class ConfirmarSenhaRequest {

    private String senhaAtual;

    public ConfirmarSenhaRequest() {
    }

    public ConfirmarSenhaRequest(String senhaAtual) {
        this.senhaAtual = senhaAtual;
    }

    public String getSenhaAtual() {
        return senhaAtual;
    }

    public void setSenhaAtual(String senhaAtual) {
        this.senhaAtual = senhaAtual;
    }
}
