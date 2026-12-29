package br.com.sistemaacademico.integration.support;

public class UsuarioAutenticadoTestData {

    private final String nome;
    private final String email;
    private final String senha;
    private final String token;

    public UsuarioAutenticadoTestData(
            String nome,
            String email,
            String senha,
            String token
    ) {
        this.nome = nome;
        this.email = email;
        this.senha = senha;
        this.token = token;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    public String getSenha() {
        return senha;
    }

    public String getToken() {
        return token;
    }
}