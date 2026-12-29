package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.dto.LimiteDeLista;
import br.com.sistemaacademico.dto.AnotacaoRequest;
import br.com.sistemaacademico.dto.CadernosDeAnotacoes;
import br.com.sistemaacademico.service.AnotacaoService;
import br.com.sistemaacademico.service.DisciplinaService;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.Map;

public class AnotacaoController {

    private static final String USUARIO_ID_ATTRIBUTE =
            "usuarioId";

    private static final String USUARIO_NOME_SESSION =
            "usuarioNome";

    private final AnotacaoService anotacaoService;
    private final DisciplinaService disciplinaService;

    public AnotacaoController(
            AnotacaoService anotacaoService,
            DisciplinaService disciplinaService
    ) {
        this.anotacaoService = anotacaoService;
        this.disciplinaService = disciplinaService;
    }

    public void exibirPagina(
            Context ctx
    ) {
        Long usuarioId =
                obterUsuarioId(ctx);

        String usuarioNome =
                ctx.sessionAttribute(
                        USUARIO_NOME_SESSION
                );

        var anotacoes =
                anotacaoService.listarPorUsuario(
                        usuarioId
                );

        var disciplinas =
                disciplinaService.listarPorUsuario(
                        usuarioId
                );

        Map<String, Object> model =
                new HashMap<>();

        model.put(
                "tela",
                CadernosDeAnotacoes.montar(
                        anotacoes, disciplinas, ctx.queryParam("caderno"), ctx.queryParam("busca"),
                        LimiteDeLista.ler(ctx.queryParam("limite")))
        );

        model.put(
                "usuarioNome",
                usuarioNome
        );

        model.put(
                "disciplinas",
                disciplinas
        );

        String erroAnotacao =
                ctx.sessionAttribute(
                        "erroAnotacao"
                );

        String mensagemSucessoAnotacao =
                ctx.sessionAttribute(
                        "mensagemSucessoAnotacao"
                );

        model.put(
                "erroAnotacao",
                erroAnotacao
        );

        model.put(
                "mensagemSucessoAnotacao",
                mensagemSucessoAnotacao
        );

        ctx.sessionAttribute(
                "erroAnotacao",
                null
        );

        ctx.sessionAttribute(
                "mensagemSucessoAnotacao",
                null
        );

        model.put(
                "titulo",
                "Anotações - EduPlanner"
        );

        ctx.render(
                "templates/anotacoes.html",
                model
        );
    }

    public void cadastrar(
            Context ctx
    ) {
        AnotacaoRequest request =
                ctx.bodyAsClass(
                        AnotacaoRequest.class
                );

        ctx.status(201).json(
                anotacaoService.cadastrar(
                        request,
                        obterUsuarioId(ctx)
                )
        );
    }

    public void cadastrarFormulario(
            Context ctx
    ) {
        try {
            AnotacaoRequest request =
                    new AnotacaoRequest(
                            ctx.formParam("titulo"),
                            ctx.formParam("conteudo"),
                            obterLong(
                                    ctx.formParam("disciplinaId")
                            )
                    );

            anotacaoService.cadastrar(
                    request,
                    obterUsuarioId(ctx)
            );

            RetornoDeFormulario.sucesso(ctx, "mensagemSucessoAnotacao",
                    "Anotação salva com sucesso.", cadernoDeDestino(ctx, request.getDisciplinaId()));

        } catch (br.com.sistemaacademico.exception.ValidationException exception) {

            RetornoDeFormulario.erro(ctx, "erroAnotacao", exception.getMessage(), cadernoAberto(ctx));
        }
    }

    public void listar(
            Context ctx
    ) {
        ctx.status(200).json(
                anotacaoService.listarPorUsuario(
                        obterUsuarioId(ctx)
                )
        );
    }

    public void listarPorDisciplina(
            Context ctx
    ) {
        Long disciplinaId =
                Long.valueOf(
                        ctx.pathParam(
                                "disciplinaId"
                        )
                );

        ctx.status(200).json(
                anotacaoService.listarPorDisciplina(
                        disciplinaId,
                        obterUsuarioId(ctx)
                )
        );
    }

    public void buscarPorId(
            Context ctx
    ) {
        Long id =
                obterId(ctx);

        ctx.status(200).json(
                anotacaoService.buscarPorId(
                        id,
                        obterUsuarioId(ctx)
                )
        );
    }

    public void atualizar(
            Context ctx
    ) {
        Long id =
                obterId(ctx);

        AnotacaoRequest request =
                ctx.bodyAsClass(
                        AnotacaoRequest.class
                );

        ctx.status(200).json(
                anotacaoService.atualizar(
                        id,
                        request,
                        obterUsuarioId(ctx)
                )
        );
    }

    public void excluir(
            Context ctx
    ) {
        Long id =
                obterId(ctx);

        anotacaoService.excluir(
                id,
                obterUsuarioId(ctx)
        );

        ctx.status(204);
    }

    /** Salvar a janela de edição da tela de anotações (formulário HTML). */
    public void editarFormulario(
            Context ctx
    ) {
        try {
            AnotacaoRequest request =
                    new AnotacaoRequest(
                            ctx.formParam("titulo"),
                            ctx.formParam("conteudo"),
                            obterLong(
                                    ctx.formParam("disciplinaId")
                            )
                    );

            anotacaoService.atualizar(
                    obterId(ctx),
                    request,
                    obterUsuarioId(ctx)
            );

            RetornoDeFormulario.sucesso(ctx, "mensagemSucessoAnotacao",
                    "Anotação atualizada com sucesso.", cadernoDeDestino(ctx, request.getDisciplinaId()));

        } catch (br.com.sistemaacademico.exception.ValidationException exception) {

            RetornoDeFormulario.erro(ctx, "erroAnotacao", exception.getMessage(), cadernoAberto(ctx));
        }
    }

    public void excluirFormulario(
            Context ctx
    ) {
        Long id =
                obterId(ctx);

        anotacaoService.excluir(
                id,
                obterUsuarioId(ctx)
        );

        RetornoDeFormulario.sucesso(ctx, "mensagemSucessoAnotacao",
                "Anotação excluída.", cadernoAberto(ctx));
    }

    /** O endereço do caderno de onde veio o formulário. Só "soltas" ou número: não desvia para outro lugar. */
    private static String cadernoAberto(Context ctx) {
        String caderno = ctx.formParam("voltarCaderno");

        if (caderno != null && (caderno.equals(CadernosDeAnotacoes.SOLTAS) || caderno.matches("[0-9]{1,18}"))) {
            return "/anotacoes?caderno=" + caderno;
        }

        return "/anotacoes";
    }

    /** Quem estava num caderno vai para o caderno onde a anotação ficou; quem estava em "Todas" continua lá. */
    private static String cadernoDeDestino(Context ctx, Long disciplinaId) {
        if (cadernoAberto(ctx).equals("/anotacoes")) {
            return "/anotacoes";
        }

        return "/anotacoes?caderno=" + (disciplinaId == null ? CadernosDeAnotacoes.SOLTAS : disciplinaId);
    }

    private Long obterId(
            Context ctx
    ) {
        return Long.valueOf(
                ctx.pathParam("id")
        );
    }

    private Long obterUsuarioId(
            Context ctx
    ) {
        return ctx.attribute(
                USUARIO_ID_ATTRIBUTE
        );
    }

    private Long obterLong(
            String valor
    ) {
        if (valor == null || valor.isBlank()) {
            return null;
        }

        return Long.valueOf(
                valor.trim()
        );
    }
}