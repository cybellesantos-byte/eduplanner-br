package br.com.sistemaacademico.security;

public interface TokenService {

    String gerarToken(Long usuarioId, String email);
}