package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.service.DisciplinaService;
import br.com.sistemaacademico.service.MetaDeTempoService;
import br.com.sistemaacademico.service.MetaDeQuantidadeService;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

/**
 * A tela Metas: as METAS DE TEMPO (horas por semana, medidas pelo cronômetro) e as METAS DE QUANTIDADE
 * ("ler 100 páginas", que a pessoa vai somando).
 */
public class MetaController {

    private static final String USUARIO_ID_ATTRIBUTE = "usuarioId";
    private static final String USUARIO_NOME_SESSION = "usuarioNome";

    private static final String ERRO_NA_SESSAO = "erroMeta";
    private static final String SUCESSO_NA_SESSAO = "mensagemSucessoMeta";

    private final MetaDeQuantidadeService metaDeQuantidadeService;
    private final MetaDeTempoService metaDeTempoService;
    private final DisciplinaService disciplinaService;

    public MetaController(
            MetaDeQuantidadeService metaDeQuantidadeService,
            MetaDeTempoService metaDeTempoService,
            DisciplinaService disciplinaService
    ) {
        this.metaDeQuantidadeService = metaDeQuantidadeService;
        this.metaDeTempoService = metaDeTempoService;
        this.disciplinaService = disciplinaService;
    }

    public void exibirPagina(Context ctx) {
        Long usuarioId = obterUsuarioId(ctx);

        var metasDeTempo = metaDeTempoService.daSemana(usuarioId);

        Map<String, Object> model = new HashMap<>();
        model.put("usuarioNome", ctx.sessionAttribute(USUARIO_NOME_SESSION));
        model.put("titulo", "Metas de estudo - EduPlanner");
        model.put("metasDeTempo", metasDeTempo);
        model.put("metasCumpridas", metasDeTempo.stream().filter(m -> m.cumprida()).count());
        var metasDeQuantidade = metaDeQuantidadeService.listarPorUsuario(usuarioId);
        model.put("metasDeQuantidade", metasDeQuantidade);
        model.put("quantidadeCumpridas", metasDeQuantidade.stream().filter(m -> m.cumprida()).count());
        model.put("disciplinas", disciplinaService.listarPorUsuario(usuarioId));
        model.put("erroMeta", consumir(ctx, ERRO_NA_SESSAO));
        model.put("mensagemSucessoMeta", consumir(ctx, SUCESSO_NA_SESSAO));

        ctx.render("templates/metas.html", model);
    }

    // ------------------------------------------------------- metas de tempo (formulários)

    public void cadastrarMetaDeTempo(Context ctx) {
        try {
            metaDeTempoService.cadastrar(obterUsuarioId(ctx), lerDisciplina(ctx), lerMinutos(ctx));
            ctx.sessionAttribute(SUCESSO_NA_SESSAO, "Meta criada.");
        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
        }

        ctx.redirect("/metas");
    }

    public void editarMetaDeTempo(Context ctx) {
        try {
            metaDeTempoService.atualizar(obterId(ctx), obterUsuarioId(ctx), lerDisciplina(ctx), lerMinutos(ctx));
            ctx.sessionAttribute(SUCESSO_NA_SESSAO, "Meta atualizada.");
        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
        }

        ctx.redirect("/metas");
    }

    public void excluirMetaDeTempo(Context ctx) {
        metaDeTempoService.excluir(obterId(ctx), obterUsuarioId(ctx));
        ctx.sessionAttribute(SUCESSO_NA_SESSAO, "Meta excluída.");
        ctx.redirect("/metas");
    }

    // ------------------------------------------------------- metas de quantidade (formulários)

    public void cadastrarMetaDeQuantidade(Context ctx) {
        try {
            metaDeQuantidadeService.cadastrar(obterUsuarioId(ctx), ctx.formParam("titulo"), ctx.formParam("unidade"),
                    lerInteiro(ctx, "alvo", "A quantidade da meta é inválida."), lerPrazo(ctx), lerDisciplina(ctx));
            ctx.sessionAttribute(SUCESSO_NA_SESSAO, "Meta criada.");
        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
        }

        ctx.redirect("/metas");
    }

    public void editarMetaDeQuantidade(Context ctx) {
        try {
            metaDeQuantidadeService.atualizar(obterId(ctx), obterUsuarioId(ctx), ctx.formParam("titulo"),
                    ctx.formParam("unidade"), lerInteiro(ctx, "alvo", "A quantidade da meta é inválida."),
                    lerPrazo(ctx), lerDisciplina(ctx));
            ctx.sessionAttribute(SUCESSO_NA_SESSAO, "Meta atualizada.");
        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
        }

        ctx.redirect("/metas");
    }

    /** Os botões + e − mandam 1 e -1; o campo aceita "20", "+20" ou "-5". */
    public void somarMetaDeQuantidade(Context ctx) {
        try {
            metaDeQuantidadeService.somar(obterId(ctx), obterUsuarioId(ctx),
                    lerInteiro(ctx, "valor", "Informe um número inteiro (ex.: 20, +20 ou -5)."));
        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
        }

        ctx.redirect("/metas");
    }

    public void excluirMetaDeQuantidade(Context ctx) {
        metaDeQuantidadeService.excluir(obterId(ctx), obterUsuarioId(ctx));
        ctx.sessionAttribute(SUCESSO_NA_SESSAO, "Meta excluída.");
        ctx.redirect("/metas");
    }

    // ------------------------------------------------------------------------------- API

    public void listar(Context ctx) {
        ctx.status(200).json(metaDeQuantidadeService.listarPorUsuario(obterUsuarioId(ctx)));
    }

    // ------------------------------------------------------------------- interno

    private static Long lerDisciplina(Context ctx) {
        String valor = ctx.formParam("disciplinaId");

        if (valor == null || valor.isBlank()) {
            return null;
        }

        try {
            return Long.valueOf(valor.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException("Disciplina inválida.");
        }
    }

    private static Integer lerInteiro(Context ctx, String campo, String mensagem) {
        String valor = ctx.formParam(campo);

        if (valor == null || valor.isBlank()) {
            throw new ValidationException(mensagem);
        }

        try {
            String limpo = valor.trim();

            return Integer.valueOf(limpo.startsWith("+") ? limpo.substring(1) : limpo);
        } catch (NumberFormatException e) {
            throw new ValidationException(mensagem);
        }
    }

    private static LocalDate lerPrazo(Context ctx) {
        String valor = ctx.formParam("prazo");

        if (valor == null || valor.isBlank()) {
            return null;
        }

        try {
            return LocalDate.parse(valor.trim());
        } catch (DateTimeParseException e) {
            throw new ValidationException("Prazo inválido.");
        }
    }

    /** O campo vem em horas ("10" ou "4.5"/"4,5") e vira minutos. */
    private static Integer lerMinutos(Context ctx) {
        String valor = ctx.formParam("horas");

        if (valor == null || valor.isBlank()) {
            throw new ValidationException("Informe quantas horas por semana.");
        }

        try {
            return new BigDecimal(valor.trim().replace(',', '.'))
                    .multiply(BigDecimal.valueOf(60))
                    .setScale(0, RoundingMode.HALF_UP)
                    .intValueExact();
        } catch (NumberFormatException | ArithmeticException e) {
            throw new ValidationException("Horas por semana inválidas.");
        }
    }

    private static String consumir(Context ctx, String chave) {
        String valor = ctx.sessionAttribute(chave);
        ctx.sessionAttribute(chave, null);
        return valor;
    }

    private static Long obterId(Context ctx) {
        return Long.valueOf(ctx.pathParam("id"));
    }

    private static Long obterUsuarioId(Context ctx) {
        return ctx.attribute(USUARIO_ID_ATTRIBUTE);
    }
}
