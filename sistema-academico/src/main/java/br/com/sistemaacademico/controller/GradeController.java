package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.service.DisciplinaService;
import br.com.sistemaacademico.service.GradeService;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.Map;

public class GradeController {

    private static final String ERRO = "erroGrade";
    private static final String SUCESSO = "mensagemSucessoGrade";
    private static final String TELA = "/grade";

    private final GradeService servico;
    private final DisciplinaService disciplinaService;

    public GradeController(GradeService servico, DisciplinaService disciplinaService) {
        this.servico = servico;
        this.disciplinaService = disciplinaService;
    }

    public void exibirPagina(Context ctx) {
        Long usuarioId = ctx.attribute("usuarioId");

        Map<String, Object> model = new HashMap<>();
        model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));
        model.put("titulo", "Grade de aulas - EduPlanner");
        model.put("grade", servico.semana(usuarioId));
        model.put("disciplinas", disciplinaService.listarPorUsuario(usuarioId));
        model.put("erroGrade", consumir(ctx, ERRO));
        model.put("mensagemSucessoGrade", consumir(ctx, SUCESSO));

        ctx.render("templates/grade.html", model);
    }

    /** POST /grade/aulas */
    public void cadastrar(Context ctx) {
        try {
            servico.cadastrar(ctx.attribute("usuarioId"), ctx.formParam("disciplinaId"), ctx.formParam("dia"),
                    ctx.formParam("inicio"), ctx.formParam("fim"), ctx.formParam("sala"));
            RetornoDeFormulario.sucesso(ctx, SUCESSO, "Aula adicionada.", TELA);
        } catch (ValidationException invalida) {
            RetornoDeFormulario.erro(ctx, ERRO, invalida.getMessage(), TELA);
        }
    }

    /** POST /grade/aulas/{id}/editar */
    public void editar(Context ctx) {
        try {
            servico.atualizar(id(ctx), ctx.attribute("usuarioId"), ctx.formParam("disciplinaId"),
                    ctx.formParam("dia"), ctx.formParam("inicio"), ctx.formParam("fim"), ctx.formParam("sala"));
            RetornoDeFormulario.sucesso(ctx, SUCESSO, "Aula atualizada.", TELA);
        } catch (ValidationException invalida) {
            RetornoDeFormulario.erro(ctx, ERRO, invalida.getMessage(), TELA);
        }
    }

    /** POST /grade/aulas/{id}/excluir */
    public void excluir(Context ctx) {
        servico.excluir(id(ctx), ctx.attribute("usuarioId"));
        RetornoDeFormulario.sucesso(ctx, SUCESSO, "Aula excluída.", TELA);
    }

    private static long id(Context ctx) {
        try {
            return Long.parseLong(ctx.pathParam("id"));
        } catch (NumberFormatException e) {
            throw new NotFoundException("Aula não encontrada.");
        }
    }

    private static String consumir(Context ctx, String chave) {
        String mensagem = ctx.sessionAttribute(chave);
        ctx.sessionAttribute(chave, null);
        return mensagem;
    }
}
