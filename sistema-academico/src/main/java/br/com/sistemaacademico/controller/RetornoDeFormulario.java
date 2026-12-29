package br.com.sistemaacademico.controller;

import io.javalin.http.Context;

/**
 * Para onde voltar depois de um formulário enviado pela tela de uma disciplina. O formulário manda
 * {@code voltarDisciplina} com o número dela; só número é aceito, então não dá para desviar a pessoa
 * para outro endereço. Sem esse campo, vale a tela de sempre.
 */
final class RetornoDeFormulario {

    static final String CAMPO = "voltarDisciplina";
    static final String AVISO_DA_DISCIPLINA = "avisoDisciplinaDetalhe";
    static final String ERRO_DA_DISCIPLINA = "erroDisciplinaDetalhe";

    private RetornoDeFormulario() {
    }

    static void sucesso(Context ctx, String chavePadrao, String mensagem, String telaPadrao) {
        voltar(ctx, chavePadrao, AVISO_DA_DISCIPLINA, mensagem, telaPadrao);
    }

    static void erro(Context ctx, String chavePadrao, String mensagem, String telaPadrao) {
        voltar(ctx, chavePadrao, ERRO_DA_DISCIPLINA, mensagem, telaPadrao);
    }

    /** O número da disciplina de onde veio o formulário, ou nulo. */
    static Long disciplinaDeOrigem(String valor) {
        if (valor == null) {
            return null;
        }

        try {
            long id = Long.parseLong(valor.trim());
            return id > 0 ? id : null;
        } catch (NumberFormatException naoENumero) {
            return null;
        }
    }

    private static void voltar(Context ctx, String chavePadrao, String chaveDaDisciplina, String mensagem,
                               String telaPadrao) {
        Long disciplina = disciplinaDeOrigem(ctx.formParam(CAMPO));

        if (mensagem != null) {
            ctx.sessionAttribute(disciplina == null ? chavePadrao : chaveDaDisciplina, mensagem);
        }

        ctx.redirect(disciplina == null ? telaPadrao : "/disciplinas/" + disciplina);
    }
}
