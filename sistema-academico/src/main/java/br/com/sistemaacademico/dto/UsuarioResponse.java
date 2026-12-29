package br.com.sistemaacademico.dto;

import br.com.sistemaacademico.enums.CorDoTema;
import br.com.sistemaacademico.enums.ModoDoTema;

public class UsuarioResponse {

    private Long id;
    private String nome;
    private String email;
    private boolean ativo;
    private String temaCor;
    private String temaModo;

    public UsuarioResponse(Long id, String nome, String email, boolean ativo) {
        this(id, nome, email, ativo, CorDoTema.PADRAO.valor());
    }

    public UsuarioResponse(Long id, String nome, String email, boolean ativo, String temaCor) {
        this(id, nome, email, ativo, temaCor, ModoDoTema.PADRAO.valor());
    }

    public UsuarioResponse(Long id, String nome, String email, boolean ativo, String temaCor, String temaModo) {
        this.id = id;
        this.nome = nome;
        this.email = email;
        this.ativo = ativo;
        this.temaCor = temaCor;
        this.temaModo = temaModo;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getEmail() {
        return email;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public String getTemaCor() {
        return temaCor;
    }

    public String getTemaModo() {
        return temaModo;
    }
}
