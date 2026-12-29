package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.service.GradeService;
import br.com.sistemaacademico.service.DisciplinaDetalheService;
import br.com.sistemaacademico.service.NotaService;
import br.com.sistemaacademico.service.MaterialService;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.Map;

/** A tela de uma disciplina: GET /disciplinas/{id}. */
public class DisciplinaDetalheController {

    private final DisciplinaDetalheService servico;

    private final NotaService notaService;
    private final GradeService gradeService;
    private final MaterialService materialService;

    public DisciplinaDetalheController(DisciplinaDetalheService servico, NotaService notaService,
                                     GradeService gradeService, MaterialService materialService) {
        this.materialService = materialService;
        this.servico = servico;
        this.notaService = notaService;
        this.gradeService = gradeService;
    }

    public void exibirPagina(Context ctx) {
        Long usuarioId = ctx.attribute("usuarioId");

        long id = numeroDoCaminho(ctx, "id", "Disciplina não encontrada.");

        var detalhe = servico.montar(id, usuarioId);

        Map<String, Object> model = new HashMap<>();
        model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));
        model.put("titulo", detalhe.disciplina().getNome() + " - EduPlanner");
        model.put("detalhe", detalhe);
        var notas = notaService.listar(id, usuarioId);
        model.put("notas", notas);
        model.put("somaDasNotas", notas.stream().map(n -> n.valor().multiply(n.peso())).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add).stripTrailingZeros().toPlainString());
        model.put("somaDosPesos", notas.stream().map(n -> n.peso()).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add).stripTrailingZeros().toPlainString());
        model.put("aulas", gradeService.listar(usuarioId).stream().filter(a -> a.disciplinaId() == id).toList());
        model.put("materiais", materialService.listar(id, usuarioId));
        model.put("espacoDosPdfs", materialService.espacoTexto(usuarioId));
        model.put("aviso", consumir(ctx, RetornoDeFormulario.AVISO_DA_DISCIPLINA));
        model.put("erro", consumir(ctx, RetornoDeFormulario.ERRO_DA_DISCIPLINA));

        ctx.render("templates/disciplina.html", model);
    }

    /** POST /disciplinas/{id}/notas */
    public void lancarNota(Context ctx) {
        long id = numeroDoCaminho(ctx, "id", "Disciplina não encontrada.");

        try {
            notaService.lancar(id, ctx.formParam("descricao"), ctx.formParam("valor"), ctx.formParam("peso"), ctx.attribute("usuarioId"));
            ctx.sessionAttribute(RetornoDeFormulario.AVISO_DA_DISCIPLINA, "Nota lançada.");
        } catch (ValidationException invalida) {
            ctx.sessionAttribute(RetornoDeFormulario.ERRO_DA_DISCIPLINA, invalida.getMessage());
        }

        ctx.redirect("/disciplinas/" + id);
    }

    /** POST /disciplinas/{id}/notas/{notaId}/excluir */
    public void excluirNota(Context ctx) {
        long id = numeroDoCaminho(ctx, "id", "Disciplina não encontrada.");
        long notaId = numeroDoCaminho(ctx, "notaId", "Nota não encontrada.");

        notaService.excluir(id, notaId, ctx.attribute("usuarioId"));
        ctx.sessionAttribute(RetornoDeFormulario.AVISO_DA_DISCIPLINA, "Nota excluída.");
        ctx.redirect("/disciplinas/" + id);
    }

    private static long numeroDoCaminho(Context ctx, String nome, String mensagem) {
        try {
            return Long.parseLong(ctx.pathParam(nome));
        } catch (NumberFormatException e) {
            throw new NotFoundException(mensagem);
        }
    }

    /** Mensagem de uma vez só: lê da sessão e apaga. */
    private static String consumir(Context ctx, String chave) {
        String mensagem = ctx.sessionAttribute(chave);
        ctx.sessionAttribute(chave, null);
        return mensagem;
    }
}
