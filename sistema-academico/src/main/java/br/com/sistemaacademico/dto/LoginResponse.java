package br.com.sistemaacademico.dto;

import br.com.sistemaacademico.enums.CorDoTema;
import br.com.sistemaacademico.enums.ModoDoTema;

public class LoginResponse {
    private final String token;
    private final Long usuarioId;
    private final String nome;
    private final String temaCor;
    private final String temaModo;

    public LoginResponse(
            String token,
            Long usuarioId,
            String nome
    ) {
        this(token, usuarioId, nome, CorDoTema.PADRAO.valor(), ModoDoTema.PADRAO.valor());
    }

    public LoginResponse(
            String token,
            Long usuarioId,
            String nome,
            String temaCor
    ) {
        this(token, usuarioId, nome, temaCor, ModoDoTema.PADRAO.valor());
    }

    public LoginResponse(
            String token,
            Long usuarioId,
            String nome,
            String temaCor,
            String temaModo
    ) {
        this.token = token;
        this.usuarioId = usuarioId;
        this.nome = nome;
        this.temaCor = temaCor;
        this.temaModo = temaModo;
    }

    /** O modo claro/escuro que a pessoa escolheu. */
    public String getTemaModo() {
        return temaModo;
    }

    /** A cor de tema que a pessoa escolheu (as telas de dentro a usam). */
    public String getTemaCor() {
        return temaCor;
    }

    public String getToken() {
        return token;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getNome() {
        return nome;
    }
}
