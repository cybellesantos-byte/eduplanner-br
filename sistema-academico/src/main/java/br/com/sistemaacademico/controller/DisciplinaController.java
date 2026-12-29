package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.exception.ConflictException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.dto.DisciplinaRequest;
import br.com.sistemaacademico.enums.StatusDisciplina;
import br.com.sistemaacademico.service.DisciplinaService;
import io.javalin.http.Context;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

public class DisciplinaController {

    private static final String USUARIO_ID_ATTRIBUTE =
            "usuarioId";

    private static final String USUARIO_NOME_SESSION =
            "usuarioNome";

    private final DisciplinaService disciplinaService;

    private br.com.sistemaacademico.repository.SemestreRepositoryJdbc semestres;

    /** Sem isto (testes unitários) a tela simplesmente não mostra o semestre. */
    public void usarSemestres(br.com.sistemaacademico.repository.SemestreRepositoryJdbc semestres) {
        this.semestres = semestres;
    }

    public DisciplinaController(
            DisciplinaService disciplinaService
    ) {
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

        Map<String, Object> model =
                new HashMap<>();

        model.put(
                "usuarioNome",
                usuarioNome
        );

        model.put(
                "disciplinas",
                disciplinaService.listarPorUsuario(
                        usuarioId
                )
        );

        model.put(
                "resumo",
                disciplinaService.obterResumoDashboard(
                        usuarioId
                )
        );

        model.put(
                "semestreAtual",
                semestres == null ? "" : semestres.nomeDoAberto(usuarioId).orElse("")
        );

        model.put(
                "titulo",
                "Disciplinas - EduPlanner"
        );
        String erroDisciplina =
                ctx.sessionAttribute(
                        "erroDisciplina"
                );

        String mensagemSucessoDisciplina =
                ctx.sessionAttribute(
                        "mensagemSucessoDisciplina"
                );

        model.put(
                "erroDisciplina",
                erroDisciplina
        );

        model.put(
                "mensagemSucessoDisciplina",
                mensagemSucessoDisciplina
        );

        ctx.sessionAttribute(
                "erroDisciplina",
                null
        );

        ctx.sessionAttribute(
                "mensagemSucessoDisciplina",
                null
        );

        ctx.render(
                "templates/disciplinas.html",
                model
        );
    }

    public void cadastrar(
            Context ctx
    ) {
        DisciplinaRequest request =
                ctx.bodyAsClass(
                        DisciplinaRequest.class
                );

        ctx.status(201).json(
                disciplinaService.cadastrar(
                        request,
                        obterUsuarioId(ctx)
                )
        );
    }

    public void cadastrarFormulario(
            Context ctx
    ) {
        try {
            DisciplinaRequest request =
                    new DisciplinaRequest(
                            ctx.formParam("nome"),
                            ctx.formParam("professor"),
                            obterInteger(
                                    ctx.formParam("cargaHoraria")
                            ),
                            obterInteger(
                                    ctx.formParam("totalAulas")
                            ),
                            obterStatus(
                                    ctx.formParam("status")
                            ),
                            obterBigDecimal(
                                    ctx.formParam("media")
                            )
                    );

            request.setCor(obterInteger(ctx.formParam("cor")));

            request.setFaltasPermitidas(
                    obterInteger(
                            ctx.formParam("faltasPermitidas")
                    )
            );

            disciplinaService.cadastrar(
                    request,
                    obterUsuarioId(ctx)
            );

            ctx.sessionAttribute(
                    "mensagemSucessoDisciplina",
                    "Disciplina cadastrada com sucesso."
            );

            ctx.redirect(
                    "/disciplinas"
            );

        } catch (br.com.sistemaacademico.exception.ValidationException exception) {

            ctx.sessionAttribute(
                    "erroDisciplina",
                    exception.getMessage()
            );

            ctx.redirect(
                    "/disciplinas"
            );
        }
    }

    public void listar(
            Context ctx
    ) {
        ctx.status(200).json(
                disciplinaService.listarPorUsuario(
                        obterUsuarioId(ctx)
                )
        );
    }

    public void obterResumoDashboard(
            Context ctx
    ) {
        ctx.status(200).json(
                disciplinaService.obterResumoDashboard(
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
                disciplinaService.buscarPorId(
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

        DisciplinaRequest request =
                ctx.bodyAsClass(
                        DisciplinaRequest.class
                );

        ctx.status(200).json(
                disciplinaService.atualizar(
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

        disciplinaService.excluir(
                id,
                obterUsuarioId(ctx)
        );

        ctx.status(204);
    }

    /** Salvar a janela de edição da tela de disciplinas (formulário HTML). */
    public void editarFormulario(
            Context ctx
    ) {
        try {
            DisciplinaRequest request =
                    new DisciplinaRequest(
                            ctx.formParam("nome"),
                            ctx.formParam("professor"),
                            obterInteger(
                                    ctx.formParam("cargaHoraria")
                            ),
                            obterInteger(
                                    ctx.formParam("totalAulas")
                            ),
                            obterStatus(
                                    ctx.formParam("status")
                            ),
                            obterBigDecimal(
                                    ctx.formParam("media")
                            )
                    );

            request.setCor(obterInteger(ctx.formParam("cor")));

            request.setFaltasPermitidas(
                    obterInteger(
                            ctx.formParam("faltasPermitidas")
                    )
            );

            disciplinaService.atualizar(
                    obterId(ctx),
                    request,
                    obterUsuarioId(ctx)
            );

            ctx.sessionAttribute(
                    "mensagemSucessoDisciplina",
                    "Disciplina atualizada com sucesso."
            );

        } catch (br.com.sistemaacademico.exception.ValidationException exception) {

            ctx.sessionAttribute(
                    "erroDisciplina",
                    exception.getMessage()
            );
        }

        ctx.redirect(
                "/disciplinas"
        );
    }

    /** Excluir pelo botão da tela de disciplinas (formulário HTML): volta para a lista. */
    public void excluirFormulario(
            Context ctx
    ) {
        disciplinaService.excluir(
                obterId(ctx),
                obterUsuarioId(ctx)
        );

        ctx.redirect("/disciplinas");
    }

    /** Botões de + e - falta da tela de disciplinas (formulário HTML). */
    public void ajustarFaltasFormulario(
            Context ctx
    ) {
        String acao = ctx.formParam("acao");

        int delta;
        if ("mais".equals(acao)) {
            delta = 1;
        } else if ("menos".equals(acao)) {
            delta = -1;
        } else {
            throw new ValidationException("Ação inválida.");
        }

        try {
            disciplinaService.ajustarFaltas(
                    obterId(ctx),
                    delta,
                    obterUsuarioId(ctx)
            );

            RetornoDeFormulario.sucesso(ctx, "mensagemSucessoDisciplina", null, "/disciplinas");

        } catch (ValidationException | ConflictException exception) {
            RetornoDeFormulario.erro(ctx, "erroDisciplina", exception.getMessage(), "/disciplinas");
        }
    }

    public void atualizarFaltas(
            Context ctx
    ) {
        Long id =
                obterId(ctx);

        Integer faltas =
                ctx.bodyAsClass(
                        FaltasRequest.class
                ).getFaltas();

        ctx.status(200).json(
                disciplinaService.atualizarFaltas(
                        id,
                        faltas,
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

    private Integer obterInteger(
            String valor
    ) {
        if (valor == null || valor.isBlank()) {
            return null;
        }

        return Integer.valueOf(
                valor.trim()
        );
    }

    private BigDecimal obterBigDecimal(
            String valor
    ) {
        if (valor == null || valor.isBlank()) {
            return null;
        }

        return new BigDecimal(
                valor.trim().replace(",", ".")
        );
    }

    private StatusDisciplina obterStatus(
            String valor
    ) {
        if (valor == null || valor.isBlank()) {
            return null;
        }

        try {
            return StatusDisciplina.valueOf(
                    valor.trim().toUpperCase()
            );
        } catch (IllegalArgumentException desconhecido) {
            throw new ValidationException("Escolha uma situação válida para a disciplina.");
        }
    }

    public static class FaltasRequest {

        private Integer faltas;

        public FaltasRequest() {
        }

        public Integer getFaltas() {
            return faltas;
        }

        public void setFaltas(
                Integer faltas
        ) {
            this.faltas = faltas;
        }
    }
}