package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.DisciplinaDashboardResponse;
import br.com.sistemaacademico.dto.ResumoProgresso;
import br.com.sistemaacademico.service.DisciplinaService;
import br.com.sistemaacademico.service.MetaDeQuantidadeService;
import br.com.sistemaacademico.service.MetaDeTempoService;
import br.com.sistemaacademico.service.ProgressoService;
import br.com.sistemaacademico.service.TempoDeEstudoService;
import io.javalin.http.Context;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

public class ProgressoController {

    private static final String USUARIO_ID_ATTRIBUTE =
            "usuarioId";

    private static final String USUARIO_NOME_SESSION =
            "usuarioNome";

    private final ProgressoService progressoService;

    private final TempoDeEstudoService tempoDeEstudoService;
    private final DisciplinaService disciplinaService;
    private final MetaDeTempoService metaDeTempoService;
    private final MetaDeQuantidadeService metaDeQuantidadeService;

    public ProgressoController(
            ProgressoService progressoService,
            TempoDeEstudoService tempoDeEstudoService,
            DisciplinaService disciplinaService,
            MetaDeTempoService metaDeTempoService,
            MetaDeQuantidadeService metaDeQuantidadeService
    ) {
        this.progressoService =
                progressoService;

        this.tempoDeEstudoService =
                tempoDeEstudoService;

        this.disciplinaService =
                disciplinaService;

        this.metaDeQuantidadeService = metaDeQuantidadeService;

        this.metaDeTempoService =
                metaDeTempoService;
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
                "titulo",
                "Meu progresso - EduPlanner"
        );

        model.put(
                "usuarioNome",
                usuarioNome
        );

        ResumoProgresso resumo =
                progressoService.obterResumo(
                        usuarioId
                );

        model.put("progressoGeral", resumo.progressoGeral());
        model.put("tarefasConcluidas", resumo.tarefasConcluidas());
        model.put("tarefasPendentes", resumo.tarefasPendentes());

        // Metas de TEMPO da semana (o estudado vem do Cronômetro).
        var metasDeTempo = metaDeTempoService.daSemana(usuarioId);
        model.put("metasDeTempo", metasDeTempo);
        model.put("metasCumpridas", metasDeTempo.stream().filter(m -> m.cumprida()).count());

        // Metas de QUANTIDADE ("ler 100 páginas"): a pessoa soma o feito na tela Metas.
        var metasDeQuantidade = metaDeQuantidadeService.listarPorUsuario(usuarioId);
        model.put("metasDeQuantidade", metasDeQuantidade);
        model.put("quantidadeCumpridas", metasDeQuantidade.stream().filter(m -> m.cumprida()).count());

        // Disciplinas: média e frequência gerais e a tabela (com o acompanhamento das faltas permitidas).
        DisciplinaDashboardResponse disciplinas = disciplinaService.obterResumoDashboard(usuarioId);
        model.put("disciplinas", disciplinas.getDisciplinas());
        model.put("mediaGeral", disciplinas.getMediaGeralTexto());
        model.put("frequenciaMedia", disciplinas.getFrequenciaMedia());

        // "Tempo de estudo": a semana vem no endereço (?semana=2026-11-16); data estragada cai na semana de hoje.
        model.put(
                "estudo",
                tempoDeEstudoService.semana(
                        usuarioId,
                        lerData(ctx.queryParam("semana"), Agora.hoje())
                )
        );

        ctx.render(
                "templates/progresso.html",
                model
        );
    }

    private static LocalDate lerData(
            String texto,
            LocalDate padrao
    ) {
        if (texto == null || texto.isBlank()) {
            return padrao;
        }

        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeException erro) {
            return padrao;
        }
    }

    private Long obterUsuarioId(
            Context ctx
    ) {
        return ctx.attribute(
                USUARIO_ID_ATTRIBUTE
        );
    }
}