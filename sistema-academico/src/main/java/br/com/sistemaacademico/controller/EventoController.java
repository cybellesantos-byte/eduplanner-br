package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.dto.EventoRequest;
import br.com.sistemaacademico.service.EventoService;
import br.com.sistemaacademico.service.PlanejamentoService;
import io.javalin.http.Context;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class EventoController {

    private static final String USUARIO_ID_ATTRIBUTE =
            "usuarioId";

    private static final String USUARIO_NOME_SESSION =
            "usuarioNome";

    private final EventoService eventoService;

    public EventoController(
            EventoService eventoService
    ) {
        this.eventoService = eventoService;
    }

    /** A Agenda virou parte do Planejamento: o endereço antigo leva para lá (os eventos continuam os mesmos). */
    public void exibirPagina(
            Context ctx
    ) {
        ctx.redirect(
                "/planejamento"
        );
    }

    public void cadastrar(
            Context ctx
    ) {
        EventoRequest request =
                ctx.bodyAsClass(
                        EventoRequest.class
                );

        ctx.status(201).json(
                eventoService.cadastrar(
                        request,
                        obterUsuarioId(ctx)
                )
        );
    }

    /** Novo evento pela janela do Planejamento. Volta para o dia do evento. */
    public void cadastrarFormulario(
            Context ctx
    ) {
        LocalDateTime data = null;

        try {
            data = obterLocalDateTime(
                    ctx.formParam("dataEvento")
            );

            eventoService.cadastrar(
                    lerFormulario(ctx, data),
                    obterUsuarioId(ctx)
            );

            ctx.sessionAttribute(
                    PlanejamentoController.AVISO_NA_SESSAO,
                    "Evento cadastrado com sucesso."
            );

        } catch (br.com.sistemaacademico.exception.ValidationException exception) {

            ctx.sessionAttribute(
                    PlanejamentoController.ERRO_NA_SESSAO,
                    exception.getMessage()
            );
        }

        voltarParaOPlanejamento(ctx, data);
    }

    public void listar(
            Context ctx
    ) {
        ctx.status(200).json(
                eventoService.listarPorUsuario(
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
                eventoService.buscarPorId(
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

        EventoRequest request =
                ctx.bodyAsClass(
                        EventoRequest.class
                );

        ctx.status(200).json(
                eventoService.atualizar(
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

        eventoService.excluir(
                id,
                obterUsuarioId(ctx)
        );

        ctx.status(204);
    }

    /** Salvar a janela de edição do evento (formulário HTML). Volta para o dia do evento. */
    public void editarFormulario(
            Context ctx
    ) {
        LocalDateTime data = null;

        try {
            data = obterLocalDateTime(
                    ctx.formParam("dataEvento")
            );

            eventoService.atualizar(
                    obterId(ctx),
                    lerFormulario(ctx, data),
                    obterUsuarioId(ctx)
            );

            ctx.sessionAttribute(
                    PlanejamentoController.AVISO_NA_SESSAO,
                    "Evento atualizado com sucesso."
            );

        } catch (br.com.sistemaacademico.exception.ValidationException exception) {

            ctx.sessionAttribute(
                    PlanejamentoController.ERRO_NA_SESSAO,
                    exception.getMessage()
            );
        }

        voltarParaOPlanejamento(ctx, data);
    }

    /** Excluir pela tela. Volta para o dia em que o evento estava. */
    public void excluirFormulario(
            Context ctx
    ) {
        Long id =
                obterId(ctx);

        Long usuarioId =
                obterUsuarioId(ctx);

        LocalDateTime data =
                eventoService.buscarPorId(
                        id,
                        usuarioId
                ).getDataEvento();

        eventoService.excluir(
                id,
                usuarioId
        );

        ctx.sessionAttribute(
                PlanejamentoController.AVISO_NA_SESSAO,
                "Evento excluído."
        );

        voltarParaOPlanejamento(ctx, data);
    }

    /**
     * Volta para a semana e o dia do evento. O endereço é montado aqui, só com a data:
     * nada que venha do formulário vira endereço de redirecionamento.
     */
    private void voltarParaOPlanejamento(
            Context ctx,
            LocalDateTime data
    ) {
        if (data == null) {
            ctx.redirect("/planejamento");
            return;
        }

        LocalDate dia = data.toLocalDate();

        ctx.redirect(
                "/planejamento?semana="
                        + PlanejamentoService.segundaDaSemana(dia)
                        + "&dia="
                        + dia
        );
    }

    private EventoRequest lerFormulario(
            Context ctx,
            LocalDateTime data
    ) {
        EventoRequest request = new EventoRequest(
                ctx.formParam("titulo"),
                ctx.formParam("descricao"),
                ctx.formParam("categoria"),
                data
        );

        String disciplina = ctx.formParam("disciplinaId");
        if (disciplina != null && !disciplina.isBlank()) {
            try {
                request.setDisciplinaId(Long.valueOf(disciplina.trim()));
            } catch (NumberFormatException e) {
                throw new br.com.sistemaacademico.exception.ValidationException("Disciplina inválida.");
            }
        }

        return request;
    }

    public void eventosDaSemana(
            Context ctx
    ) {
        ctx.status(200).json(
                eventoService.eventosDaSemana(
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

    private LocalDateTime obterLocalDateTime(
            String valor
    ) {
        if (valor == null || valor.isBlank()) {
            return null;
        }

        try {
            return LocalDateTime.parse(
                    valor.trim()
            );
        } catch (java.time.format.DateTimeParseException exception) {
            throw new br.com.sistemaacademico.exception.ValidationException(
                    "Data do evento inválida."
            );
        }
    }
}