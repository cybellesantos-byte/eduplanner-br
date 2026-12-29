package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.dto.LimiteDeLista;
import br.com.sistemaacademico.dto.TarefaRequest;
import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.service.DisciplinaService;
import br.com.sistemaacademico.service.PlanejamentoService;
import br.com.sistemaacademico.service.TarefaService;
import io.javalin.http.Context;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TarefaController {

    private static final String USUARIO_ID_ATTRIBUTE =
            "usuarioId";

    private static final String USUARIO_NOME_SESSION =
            "usuarioNome";

    private final TarefaService tarefaService;
    private final DisciplinaService disciplinaService;

    private final PlanejamentoService planejamentoService;

    public TarefaController(
            TarefaService tarefaService,
            DisciplinaService disciplinaService,
            PlanejamentoService planejamentoService
    ) {
        this.tarefaService = tarefaService;
        this.disciplinaService = disciplinaService;
        this.planejamentoService = planejamentoService;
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

        String criterioOrdenacao =
                ctx.queryParam("ordenacao");

        var tarefas =
                tarefaService.listarPorUsuario(
                        usuarioId,
                        criterioOrdenacao
                );

        Map<String, Object> model =
                new HashMap<>();

        model.put(
                "usuarioNome",
                usuarioNome
        );

        // A página mostra só as primeiras (os totais abaixo contam todas): "mostrar mais" soma outro passo.
        int limite = LimiteDeLista.ler(ctx.queryParam("limite"));
        var visiveis = tarefas.size() > limite ? tarefas.subList(0, limite) : tarefas;

        model.put("tarefas", visiveis);
        model.put("tarefasOcultas", tarefas.size() - visiveis.size());
        model.put("limite", limite);
        model.put("passo", LimiteDeLista.PASSO);
        model.put("ordenacao", criterioOrdenacao);

        model.put(
                "disciplinas",
                disciplinaService.listarPorUsuario(
                        usuarioId
                )
        );

        // "Planejar": o dia de hoje (a data mínima) e, para cada tarefa já planejada, o próximo dia com atividade pendente.
        model.put("hoje", Agora.hoje());
        model.put(
                "planejadas",
                planejamentoService.planejadasPorTarefa(
                        usuarioId,
                        visiveis.stream().map(tarefa -> tarefa.getId()).toList()
                )
        );

        model.put(
                "totalTarefas",
                tarefas.size()
        );

        model.put(
                "tarefasPendentes",
                tarefas.stream()
                        .filter(tarefa ->
                                tarefa.getStatus() == null
                                        || !"CONCLUIDA".equals(
                                        tarefa.getStatus().name()
                                )
                        )
                        .count()
        );

        model.put(
                "tarefasConcluidas",
                tarefas.stream()
                        .filter(tarefa ->
                                tarefa.getStatus() != null
                                        && "CONCLUIDA".equals(
                                        tarefa.getStatus().name()
                                )
                        )
                        .count()
        );

        model.put(
                "tarefasAltaPrioridade",
                tarefas.stream()
                        .filter(tarefa ->
                                tarefa.getPrioridade() != null
                                        && "ALTA".equals(
                                        tarefa.getPrioridade().name()
                                )
                        )
                        .count()
        );

        model.put(
                "titulo",
                "Tarefas - EduPlanner"
        );
        String erroTarefa =
                ctx.sessionAttribute(
                        "erroTarefa"
                );

        String mensagemSucessoTarefa =
                ctx.sessionAttribute(
                        "mensagemSucessoTarefa"
                );

        model.put(
                "erroTarefa",
                erroTarefa
        );

        model.put(
                "mensagemSucessoTarefa",
                mensagemSucessoTarefa
        );

        ctx.sessionAttribute(
                "erroTarefa",
                null
        );

        ctx.sessionAttribute(
                "mensagemSucessoTarefa",
                null
        );
        ctx.render(
                "templates/tarefas.html",
                model
        );
    }

    public void cadastrar(
            Context ctx
    ) {
        TarefaRequest request =
                ctx.bodyAsClass(
                        TarefaRequest.class
                );

        ctx.status(201).json(
                tarefaService.cadastrar(
                        request,
                        obterUsuarioId(ctx)
                )
        );
    }

    public void cadastrarFormulario(
            Context ctx
    ) {
        try {
            TarefaRequest request =
                    new TarefaRequest(
                            ctx.formParam("titulo"),
                            ctx.formParam("descricao"),
                            obterLocalDate(
                                    ctx.formParam("dataEntrega")
                            ),
                            ctx.formParam("prioridade"),
                            ctx.formParam("status"),
                            obterLong(
                                    ctx.formParam("disciplinaId")
                            )
                    );

            tarefaService.cadastrar(
                    request,
                    obterUsuarioId(ctx)
            );

            RetornoDeFormulario.sucesso(ctx, "mensagemSucessoTarefa",
                    "Tarefa cadastrada com sucesso.", "/tarefas");

        } catch (br.com.sistemaacademico.exception.ValidationException exception) {

            RetornoDeFormulario.erro(ctx, "erroTarefa", exception.getMessage(), "/tarefas");
        }
    }

    public void listar(
            Context ctx
    ) {
        String criterioOrdenacao =
                ctx.queryParam("ordenacao");

        ctx.status(200).json(
                tarefaService.listarPorUsuario(
                        obterUsuarioId(ctx),
                        criterioOrdenacao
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
                tarefaService.listarPorDisciplina(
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
                tarefaService.buscarPorId(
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

        TarefaRequest request =
                ctx.bodyAsClass(
                        TarefaRequest.class
                );

        ctx.status(200).json(
                tarefaService.atualizar(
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

        tarefaService.excluir(
                id,
                obterUsuarioId(ctx)
        );

        ctx.status(204);
    }

    /** Concluir/reabrir pelo botão da tela de tarefas (formulário HTML): volta para a lista. */
    public void alterarStatusFormulario(
            Context ctx
    ) {
        tarefaService.alterarStatus(
                obterId(ctx),
                ctx.formParam("status"),
                obterUsuarioId(ctx)
        );

        ctx.redirect(
                "/tarefas"
        );
    }

    /** Salvar a janela de edição da tela de tarefas (formulário HTML). */
    public void editarFormulario(
            Context ctx
    ) {
        try {
            TarefaRequest request =
                    new TarefaRequest(
                            ctx.formParam("titulo"),
                            ctx.formParam("descricao"),
                            obterLocalDate(
                                    ctx.formParam("dataEntrega")
                            ),
                            ctx.formParam("prioridade"),
                            ctx.formParam("status"),
                            obterLong(
                                    ctx.formParam("disciplinaId")
                            )
                    );

            tarefaService.atualizar(
                    obterId(ctx),
                    request,
                    obterUsuarioId(ctx)
            );

            ctx.sessionAttribute(
                    "mensagemSucessoTarefa",
                    "Tarefa atualizada com sucesso."
            );

        } catch (br.com.sistemaacademico.exception.ValidationException exception) {

            ctx.sessionAttribute(
                    "erroTarefa",
                    exception.getMessage()
            );
        }

        ctx.redirect(
                "/tarefas"
        );
    }

    public void excluirFormulario(
            Context ctx
    ) {
        Long id =
                obterId(ctx);

        tarefaService.excluir(
                id,
                obterUsuarioId(ctx)
        );

        ctx.redirect(
                "/tarefas"
        );
    }

    public void proximasTarefas(
            Context ctx
    ) {
        ctx.status(200).json(
                tarefaService.proximasTarefas(
                        obterUsuarioId(ctx)
                )
        );
    }

    public void tarefasPendentes(
            Context ctx
    ) {
        ctx.status(200).json(
                tarefaService.tarefasPendentes(
                        obterUsuarioId(ctx)
                )
        );
    }

    public void tarefasConcluidas(
            Context ctx
    ) {
        ctx.status(200).json(
                tarefaService.tarefasConcluidas(
                        obterUsuarioId(ctx)
                )
        );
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

    private LocalDate obterLocalDate(
            String valor
    ) {
        if (valor == null || valor.isBlank()) {
            return null;
        }

        try {
            return LocalDate.parse(
                    valor.trim()
            );
        } catch (java.time.format.DateTimeParseException invalida) {
            throw new br.com.sistemaacademico.exception.ValidationException("Informe uma data válida.");
        }
    }
}