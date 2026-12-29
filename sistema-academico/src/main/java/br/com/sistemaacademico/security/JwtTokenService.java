package br.com.sistemaacademico.security;

public class JwtTokenService implements TokenService {

    @Override
    public String gerarToken(Long usuarioId, String email) {
        return GeradorTokenJwt.gerarToken(usuarioId, email);
    }
}