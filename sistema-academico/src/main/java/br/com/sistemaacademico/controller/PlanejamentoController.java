package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.AtividadePlanejadaRequest;
import br.com.sistemaacademico.dto.AtividadePlanejadaResponse;
import br.com.sistemaacademico.dto.DiaPlanejado;
import br.com.sistemaacademico.dto.EtapaMarcada;
import br.com.sistemaacademico.dto.ResultadoDaCopia;
import br.com.sistemaacademico.dto.SemanaPlanejada;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.service.DisciplinaService;
import br.com.sistemaacademico.service.PlanejamentoService;
import io.javalin.http.Context;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.Map;

/**
 * A tela Planejamento: a semana em uma faixa de sete dias, o dia escolhido em detalhe e o resumo da semana.
 *
 * O endereço guarda onde a pessoa está: /planejamento?semana=2026-11-16&dia=2026-11-18.
 * Datas inválidas não dão erro: a tela cai na semana de hoje.
 */
public class PlanejamentoController {

    private static final String USUARIO_ID_ATTRIBUTE = "usuarioId";
    public static final String ERRO_NA_SESSAO = "erroPlanejamento";
    public static final String AVISO_NA_SESSAO = "avisoPlanejamento";

    private final PlanejamentoService planejamentoService;
    private final DisciplinaService disciplinaService;

    public PlanejamentoController(PlanejamentoService planejamentoService, DisciplinaService disciplinaService) {
        this.planejamentoService = planejamentoService;
        this.disciplinaService = disciplinaService;
    }

    // ---------------------------------------------------------------- tela

    public void exibirPagina(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        LocalDate hoje = Agora.hoje();
        SemanaPlanejada semana = planejamentoService.semana(usuarioId, lerDataOu(ctx.queryParam("semana"), hoje));

        Map<String, Object> model = new HashMap<>();
        model.put("titulo", "Planejamento - EduPlanner");
        model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));
        model.put("semana", semana);
        model.put("hoje", hoje);
        model.put("diaSelecionado", escolherDia(semana, lerDataOu(ctx.queryParam("dia"), null)));
        model.put("disciplinas", disciplinaService.listarPorUsuario(usuarioId));
        model.put("erroPlanejamento", consumirDaSessao(ctx, ERRO_NA_SESSAO));
        model.put("avisoPlanejamento", consumirDaSessao(ctx, AVISO_NA_SESSAO));
        // A atividade cujas etapas ficam abertas (vem no endereço depois de mexer numa etapa).
        model.put("etapaAberta", lerIdOuNulo(ctx.queryParam("abrir")));

        ctx.render("templates/planejamento.html", model);
    }

    // ------------------------------------------------------------- escrever

    public void criar(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        try {
            AtividadePlanejadaResponse criada = planejamentoService.cadastrar(usuarioId, lerPedido(ctx));

            ctx.redirect(destino(criada.getDia()));

        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
            ctx.redirect(destinoDaVista(ctx));
        }
    }

    public void editar(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        try {
            AtividadePlanejadaResponse editada =
                    planejamentoService.atualizar(lerId(ctx), usuarioId, lerPedido(ctx));

            // Se a atividade mudou de dia, a tela vai para o dia novo: a pessoa vê onde ela foi parar.
            ctx.redirect(destino(editada.getDia()));

        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
            ctx.redirect(destinoDaVista(ctx));
        }
    }

    /** "Mover para outro dia": um atalho (hoje, amanhã, próxima segunda) ou uma data escolhida. */
    public void moverDeDia(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        try {
            java.time.LocalDate dia = PlanejamentoService.diaDoAtalho(ctx.formParam("atalho"));
            if (dia == null) {
                dia = lerData(ctx.formParam("dia"));
            }

            AtividadePlanejadaResponse movida = planejamentoService.moverParaODia(lerId(ctx), usuarioId, dia);

            ctx.sessionAttribute(AVISO_NA_SESSAO, "Atividade movida para "
                    + movida.getDia().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM")) + ".");
            ctx.redirect(destino(movida.getDia()));

        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
            ctx.redirect(destinoDaVista(ctx));
        }
    }

    public void excluir(Context ctx) {
        planejamentoService.excluir(lerId(ctx), ctx.attribute(USUARIO_ID_ATTRIBUTE));

        ctx.redirect(destinoDaVista(ctx));
    }

    /**
     * Marca ou desmarca como feita. O navegador pede JSON (sem recarregar a tela) e recebe as contas
     * novas do dia e da semana; sem JavaScript, o formulário comum volta para a mesma tela.
     */
    public void concluir(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);
        boolean feita = "true".equals(ctx.formParam("feita"));

        AtividadePlanejadaResponse atividade = planejamentoService.marcarConcluida(lerId(ctx), usuarioId, feita);

        if (!querJson(ctx)) {
            ctx.redirect(destinoDaVista(ctx));
            return;
        }

        SemanaPlanejada semana = planejamentoService.semana(usuarioId, atividade.getDia());
        DiaPlanejado dia = semana.getDias().stream()
                .filter(d -> d.getDia().equals(atividade.getDia()))
                .findFirst()
                .orElseThrow();

        Map<String, Object> resposta = new HashMap<>();
        resposta.put("ok", true);
        resposta.put("concluida", atividade.isConcluida());
        resposta.put("dia", atividade.getDia().toString());
        resposta.put("diaFeitas", dia.getFeitas());
        resposta.put("diaTotal", dia.getTotal());
        resposta.put("diaPercentual", dia.getPercentual());
        resposta.put("semanaFeitas", semana.getFeitas());
        resposta.put("semanaTotal", semana.getTotal());
        resposta.put("semanaPercentual", semana.getPercentual());

        ctx.header("Cache-Control", "no-store");
        ctx.json(resposta);
    }

    // ------------------------------------------------------ organizar o dia

    /** Sobe ou desce uma atividade sem horário na lista do dia (direcao = subir ou descer). */
    public void mover(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);
        String direcao = ctx.formParam("direcao");

        try {
            if (!"subir".equals(direcao) && !"descer".equals(direcao)) {
                throw new ValidationException("Direção inválida.");
            }

            planejamentoService.mover(lerId(ctx), usuarioId, "subir".equals(direcao));

        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
        }

        ctx.redirect(destinoDaVista(ctx, null));
    }

    /** Repete a semana anterior na semana que a pessoa está olhando. */
    public void copiarSemana(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);
        LocalDate semana = lerDataOu(ctx.formParam("semana"), Agora.hoje());

        ResultadoDaCopia resultado = planejamentoService.copiarSemanaAnterior(usuarioId, semana);

        ctx.sessionAttribute(AVISO_NA_SESSAO, resultado.getMensagem());
        ctx.redirect("/planejamento?semana=" + PlanejamentoService.segundaDaSemana(semana));
    }

    // --------------------------------------------------------------- etapas

    public void adicionarEtapa(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);
        Long atividadeId = lerId(ctx);

        try {
            planejamentoService.adicionarEtapa(atividadeId, usuarioId, ctx.formParam("titulo"));

        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
        }

        ctx.redirect(destinoDaVista(ctx, atividadeId));
    }

    /** Marca ou desmarca uma etapa; mesmo esquema da atividade: JSON sem recarregar, ou formulário comum. */
    public void marcarEtapa(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);
        boolean feita = "true".equals(ctx.formParam("feita"));

        EtapaMarcada marcada = planejamentoService.marcarEtapa(lerId(ctx), usuarioId, feita);

        if (!querJson(ctx)) {
            ctx.redirect(destinoDaVista(ctx, marcada.atividadeId()));
            return;
        }

        Map<String, Object> resposta = new HashMap<>();
        resposta.put("ok", true);
        resposta.put("concluida", marcada.concluida());
        resposta.put("atividadeId", marcada.atividadeId());
        resposta.put("etapasFeitas", marcada.etapasFeitas());
        resposta.put("etapasTotal", marcada.etapasTotal());

        ctx.header("Cache-Control", "no-store");
        ctx.json(resposta);
    }

    public void excluirEtapa(Context ctx) {
        Long atividadeId = planejamentoService.excluirEtapa(lerId(ctx), ctx.attribute(USUARIO_ID_ATTRIBUTE));

        ctx.redirect(destinoDaVista(ctx, atividadeId));
    }

    // -------------------------------------------------------------- interno

    private static DiaPlanejado escolherDia(SemanaPlanejada semana, LocalDate pedido) {
        if (pedido != null) {
            for (DiaPlanejado dia : semana.getDias()) {
                if (dia.getDia().equals(pedido)) {
                    return dia;
                }
            }
        }

        // Sem dia pedido (ou fora da semana): hoje, se a semana for a atual; senão, a segunda-feira.
        return semana.getDias().stream()
                .filter(DiaPlanejado::isHoje)
                .findFirst()
                .orElse(semana.getDias().get(0));
    }

    private static String destino(LocalDate dia) {
        return "/planejamento?semana=" + PlanejamentoService.segundaDaSemana(dia) + "&dia=" + dia;
    }

    private static String destinoDaVista(Context ctx) {
        return destinoDaVista(ctx, null);
    }

    /**
     * De volta para a tela de onde a pessoa veio (a semana e o dia vêm em campos escondidos).
     * Com {@code abrir}, a atividade indicada volta com as etapas abertas.
     */
    private static String destinoDaVista(Context ctx, Long abrir) {
        LocalDate semana = lerDataOuNulo(ctx.formParam("semana"));
        LocalDate dia = lerDataOuNulo(ctx.formParam("selecionado"));

        String endereco = semana == null
                ? "/planejamento"
                : "/planejamento?semana=" + PlanejamentoService.segundaDaSemana(semana)
                + (dia == null ? "" : "&dia=" + dia);

        if (abrir == null) {
            return endereco;
        }

        return endereco + (endereco.contains("?") ? "&" : "?") + "abrir=" + abrir;
    }

    /** Número vindo do endereço: o que não for número simplesmente não abre nada. */
    private static Long lerIdOuNulo(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }

        try {
            return Long.valueOf(texto.trim());
        } catch (NumberFormatException erro) {
            return null;
        }
    }

    private static AtividadePlanejadaRequest lerPedido(Context ctx) {
        return new AtividadePlanejadaRequest(
                ctx.formParam("titulo"),
                lerData(ctx.formParam("dia")),
                lerLongOuNulo(ctx.formParam("disciplinaId")),
                lerHora(ctx.formParam("horaInicio")),
                lerInteiroOuNulo(ctx.formParam("duracaoMin")),
                lerLongOuNulo(ctx.formParam("tarefaId"), "Tarefa inválida.")
        );
    }

    private static Long lerId(Context ctx) {
        return Long.valueOf(ctx.pathParam("id"));
    }

    /** Data obrigatória do formulário: vazia ou estragada vira erro de validação com mensagem clara. */
    private static LocalDate lerData(String texto) {
        if (texto == null || texto.isBlank()) {
            return null; // o serviço avisa "Informe o dia da atividade."
        }

        LocalDate data = lerDataOuNulo(texto);

        if (data == null) {
            throw new ValidationException("Dia inválido.");
        }

        return data;
    }

    private static LocalDate lerDataOu(String texto, LocalDate padrao) {
        LocalDate data = lerDataOuNulo(texto);

        return data == null ? padrao : data;
    }

    private static LocalDate lerDataOuNulo(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }

        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeException erro) {
            return null;
        }
    }

    private static LocalTime lerHora(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }

        try {
            return LocalTime.parse(texto.trim());
        } catch (DateTimeException erro) {
            throw new ValidationException("Horário inválido.");
        }
    }

    private static Long lerLongOuNulo(String texto) {
        return lerLongOuNulo(texto, "Disciplina inválida.");
    }

    private static Long lerLongOuNulo(String texto, String mensagemSeInvalido) {
        if (texto == null || texto.isBlank()) {
            return null;
        }

        try {
            return Long.valueOf(texto.trim());
        } catch (NumberFormatException erro) {
            throw new ValidationException(mensagemSeInvalido);
        }
    }

    private static Integer lerInteiroOuNulo(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }

        try {
            return Integer.valueOf(texto.trim());
        } catch (NumberFormatException erro) {
            throw new ValidationException("Duração inválida.");
        }
    }

    private static boolean querJson(Context ctx) {
        String aceita = ctx.header("Accept");

        return aceita != null && aceita.contains("application/json");
    }

    private static Object consumirDaSessao(Context ctx, String chave) {
        Object valor = ctx.sessionAttribute(chave);
        ctx.sessionAttribute(chave, null);
        return valor;
    }
}
