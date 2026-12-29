package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.service.DashboardService;
import br.com.sistemaacademico.service.DisciplinaService;
import io.javalin.http.Context;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class DashboardController {

    private static final String USUARIO_ID_ATTRIBUTE =
            "usuarioId";

    private static final String USUARIO_NOME_SESSION =
            "usuarioNome";

    private final DashboardService dashboardService;
    private final DisciplinaService disciplinaService;

    private final br.com.sistemaacademico.service.PrimeirosPassosService primeirosPassosService;

    private final br.com.sistemaacademico.service.MetasDoPainelService metasDoPainelService;
    private final br.com.sistemaacademico.service.GradeService gradeService;
    private final br.com.sistemaacademico.service.SugestaoDeEstudoService sugestaoService;

    public DashboardController(
            DashboardService dashboardService,
            DisciplinaService disciplinaService,
            br.com.sistemaacademico.service.PrimeirosPassosService primeirosPassosService,
            br.com.sistemaacademico.service.MetasDoPainelService metasDoPainelService,
            br.com.sistemaacademico.service.GradeService gradeService,
            br.com.sistemaacademico.service.SugestaoDeEstudoService sugestaoService
    ) {
        this.sugestaoService = sugestaoService;
        this.gradeService = gradeService;
        this.metasDoPainelService = metasDoPainelService;
        this.primeirosPassosService = primeirosPassosService;
        this.dashboardService = dashboardService;
        this.disciplinaService = disciplinaService;
    }

    public void exibirDashboard(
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
                "resumo",
                dashboardService.obterResumo(
                        usuarioId
                )
        );

        model.put(
                "disciplinas",
                disciplinaService.obterResumoDashboard(
                        usuarioId
                )
        );

        model.put("passos", primeirosPassosService.de(usuarioId));
        model.put("sugestoes", sugestaoService.sugerir(usuarioId));
        model.put("plano", sugestaoService.planoDeHoje(usuarioId));
        model.put("metas", metasDoPainelService.de(usuarioId));
        model.put("aulasDeHoje", gradeService.doDia(usuarioId,
                br.com.sistemaacademico.config.Agora.hoje().getDayOfWeek().getValue()));

        model.put(
                "titulo",
                "Dashboard - EduPlanner"
        );

        LocalDate hoje =
                Agora.hoje();

        YearMonth mesAtual;

        String mesParam =
                ctx.queryParam("mes");

        String anoParam =
                ctx.queryParam("ano");

        if (mesParam != null
                && anoParam != null) {

            try {
                int mes =
                        Integer.parseInt(
                                mesParam
                        );

                int ano =
                        Integer.parseInt(
                                anoParam
                        );

                mesAtual =
                        YearMonth.of(
                                ano,
                                mes
                        );

            } catch (Exception exception) {

                mesAtual =
                        YearMonth.from(
                                hoje
                        );
            }

        } else {

            mesAtual =
                    YearMonth.from(
                            hoje
                    );
        }

        List<Integer> diasCalendario =
                new ArrayList<>();

        int primeiroDiaSemana =
                mesAtual
                        .atDay(1)
                        .getDayOfWeek()
                        .getValue();

        int espacosAntes =
                primeiroDiaSemana % 7;

        for (int i = 0;
             i < espacosAntes;
             i++) {

            diasCalendario.add(
                    null
            );
        }

        for (int dia = 1;
             dia <= mesAtual.lengthOfMonth();
             dia++) {

            diasCalendario.add(
                    dia
            );
        }

        String nomeMes =
                mesAtual
                        .getMonth()
                        .getDisplayName(
                                TextStyle.FULL,
                                new Locale(
                                        "pt",
                                        "BR"
                                )
                        );

        nomeMes =
                nomeMes.substring(
                        0,
                        1
                ).toUpperCase()
                        + nomeMes.substring(
                        1
                );

        model.put(
                "diasCalendario",
                diasCalendario
        );

        model.put(
                "mesCalendario",
                nomeMes
                        + " "
                        + mesAtual.getYear()
        );

        if (mesAtual.equals(
                YearMonth.from(
                        hoje
                )
        )) {

            model.put(
                    "diaAtual",
                    hoje.getDayOfMonth()
            );

        } else {

            model.put(
                    "diaAtual",
                    null
            );
        }

        YearMonth mesAnterior =
                mesAtual.minusMonths(
                        1
                );

        YearMonth proximoMes =
                mesAtual.plusMonths(
                        1
                );

        model.put(
                "mesAnterior",
                mesAnterior.getMonthValue()
        );

        model.put(
                "anoMesAnterior",
                mesAnterior.getYear()
        );

        model.put(
                "proximoMes",
                proximoMes.getMonthValue()
        );

        model.put(
                "anoProximoMes",
                proximoMes.getYear()
        );

        ctx.render(
                "templates/dashboard.html",
                model
        );
    }

    public void obterResumo(
            Context ctx
    ) {
        Long usuarioId =
                obterUsuarioId(ctx);

        ctx.status(200)
                .json(
                        dashboardService.obterResumo(
                                usuarioId
                        )
                );
    }

    private Long obterUsuarioId(
            Context ctx
    ) {
        return ctx.attribute(
                USUARIO_ID_ATTRIBUTE
        );
    }
}