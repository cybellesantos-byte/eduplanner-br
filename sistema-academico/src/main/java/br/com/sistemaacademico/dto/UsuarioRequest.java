package br.com.sistemaacademico.dto;

public class UsuarioRequest {

    private String nome;
    private String email;
    private String senha;
    private String senhaAtual;
    private String temaCor;
    private String temaModo;

    public UsuarioRequest() {
    }

    public UsuarioRequest(String nome, String email, String senha) {
        this.nome = nome;
        this.email = email;
        this.senha = senha;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getTemaCor() {
        return temaCor;
    }

    /** Opcional: a cor escolhida no cadastro. Sem ela, vale o azul. */
    public void setTemaCor(String temaCor) {
        this.temaCor = temaCor;
    }

    public String getTemaModo() {
        return temaModo;
    }

    /** Opcional: o modo claro/escuro escolhido no cadastro. Sem ele, segue o computador. */
    public void setTemaModo(String temaModo) {
        this.temaModo = temaModo;
    }

    /**
     * Só para ATUALIZAR o perfil: a senha de hoje, exigida quando o e-mail muda (quem tem só a sessão
     * não pode trocar o e-mail e depois pedir "esqueci a senha" nele). Ignorada no cadastro.
     */
    public String getSenhaAtual() {
        return senhaAtual;
    }

    public void setSenhaAtual(String senhaAtual) {
        this.senhaAtual = senhaAtual;
    }

    public String getSenha() {
        return senha;
    }

    public void setSenha(String senha) {
        this.senha = senha;
    }
}
