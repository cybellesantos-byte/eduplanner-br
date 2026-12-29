package br.com.sistemaacademico.dto;

/** Um cartão de estudo: a pergunta de um lado, a resposta do outro. */
public record Cartao(Long id, Long disciplinaId, String pergunta, String resposta) {
}
