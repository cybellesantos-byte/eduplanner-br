package br.com.sistemaacademico.model;

import java.time.Instant;

/**
 * O mínimo que o filtro de autenticação precisa saber de uma conta para decidir
 * se um token de login ainda vale: a conta está ativa e quando a senha mudou
 * pela última vez.
 */
public record SituacaoDeAcesso(
        boolean ativo,
        Instant senhaAlteradaEm
,
        boolean tokenRevogado) {

    public SituacaoDeAcesso(boolean ativo, java.time.Instant senhaAlteradaEm) {
        this(ativo, senhaAlteradaEm, false);
    }
}
