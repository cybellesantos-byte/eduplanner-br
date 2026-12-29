package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.service.CartaoService;
import br.com.sistemaacademico.service.DisciplinaService;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.Map;

/** Cartões de estudo de uma disciplina: GET /disciplinas/{id}/cartoes e os formulários dela. */
public class CartaoController {

    private static final String ERRO = "erroCartoes";
    private static final String SUCESSO = "mensagemSucessoCartoes";

    private final CartaoService servico;
    private final DisciplinaService disciplinaService;

    public CartaoController(CartaoService servico, DisciplinaService disciplinaService) {
        this.servico = servico;
        this.disciplinaService = disciplinaService;
    }

    public void exibirPagina(Context ctx) {
        Long usuarioId = ctx.attribute("usuarioId");
        long disciplinaId = numero(ctx, "id", "Disciplina não encontrada.");

        Map<String, Object> model = new HashMap<>();
        model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));
        model.put("disciplina", disciplinaService.buscarPorId(disciplinaId, usuarioId));
        model.put("cartoes", servico.listar(disciplinaId, usuarioId));
        model.put("titulo", "Cartões de estudo - EduPlanner");
        model.put("erroCartoes", consumir(ctx, ERRO));
        model.put("mensagemSucessoCartoes", consumir(ctx, SUCESSO));

        ctx.render("templates/cartoes.html", model);
    }

    /** POST /disciplinas/{id}/cartoes */
    public void criar(Context ctx) {
        long disciplinaId = numero(ctx, "id", "Disciplina não encontrada.");
        try {
            servico.criar(disciplinaId, ctx.attribute("usuarioId"), ctx.formParam("pergunta"), ctx.formParam("resposta"));
            voltar(ctx, disciplinaId, SUCESSO, "Cartão criado.");
        } catch (ValidationException invalida) {
            voltar(ctx, disciplinaId, ERRO, invalida.getMessage());
        }
    }

    /** POST /disciplinas/{id}/cartoes/{cartaoId}/editar */
    public void editar(Context ctx) {
        long disciplinaId = numero(ctx, "id", "Disciplina não encontrada.");
        try {
            servico.atualizar(numero(ctx, "cartaoId", "Cartão não encontrado."), disciplinaId, ctx.attribute("usuarioId"),
                    ctx.formParam("pergunta"), ctx.formParam("resposta"));
            voltar(ctx, disciplinaId, SUCESSO, "Cartão atualizado.");
        } catch (ValidationException invalida) {
            voltar(ctx, disciplinaId, ERRO, invalida.getMessage());
        }
    }

    /** POST /disciplinas/{id}/cartoes/{cartaoId}/excluir */
    public void excluir(Context ctx) {
        long disciplinaId = numero(ctx, "id", "Disciplina não encontrada.");
        servico.excluir(numero(ctx, "cartaoId", "Cartão não encontrado."), disciplinaId, ctx.attribute("usuarioId"));
        voltar(ctx, disciplinaId, SUCESSO, "Cartão excluído.");
    }

    private static void voltar(Context ctx, long disciplinaId, String chave, String mensagem) {
        ctx.sessionAttribute(chave, mensagem);
        ctx.redirect("/disciplinas/" + disciplinaId + "/cartoes");
    }

    private static long numero(Context ctx, String nome, String mensagem) {
        try {
            return Long.parseLong(ctx.pathParam(nome));
        } catch (NumberFormatException e) {
            throw new NotFoundException(mensagem);
        }
    }

    private static String consumir(Context ctx, String chave) {
        String mensagem = ctx.sessionAttribute(chave);
        ctx.sessionAttribute(chave, null);
        return mensagem;
    }
}
