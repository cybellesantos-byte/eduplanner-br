package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.dto.AtividadeParaEstudar;
import br.com.sistemaacademico.dto.EstadoDoCronometro;
import br.com.sistemaacademico.dto.ResultadoDoEncerramento;
import br.com.sistemaacademico.dto.SessaoAtiva;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.ModoDeEstudo;
import br.com.sistemaacademico.service.CronometroService;
import br.com.sistemaacademico.service.DisciplinaService;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * A tela Cronômetro. As ações (iniciar, pausar, retomar, encerrar) são formulários comuns que voltam para a tela;
 * o JavaScript só faz o relógio andar e, de vez em quando, pergunta ao servidor a hora certa (GET /cronometro/estado).
 */
public class CronometroController {

    private static final String USUARIO_ID_ATTRIBUTE = "usuarioId";
    private static final String ERRO_NA_SESSAO = "erroCronometro";
    private static final String AVISO_NA_SESSAO = "avisoCronometro";

    private final CronometroService cronometroService;
    private final DisciplinaService disciplinaService;

    public CronometroController(CronometroService cronometroService, DisciplinaService disciplinaService) {
        this.cronometroService = cronometroService;
        this.disciplinaService = disciplinaService;
    }

    // ---------------------------------------------------------------- telas

    public void exibirPagina(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        EstadoDoCronometro estado = cronometroService.estado(usuarioId);

        Map<String, Object> model = new HashMap<>();
        model.put("titulo", "Cronômetro - EduPlanner");
        model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));
        model.put("estado", estado);
        model.put("disciplinas", disciplinaService.listarPorUsuario(usuarioId));
        Object erro = consumirDaSessao(ctx, ERRO_NA_SESSAO);

        // "Começar a estudar" numa atividade do Planejamento chega aqui com ?atividade=ID.
        String pedida = ctx.queryParam("atividade");
        AtividadeParaEstudar paraEstudar = null;

        if (pedida != null && !pedida.isBlank()) {
            Optional<AtividadeParaEstudar> atividade = cronometroService.atividadeParaEstudar(usuarioId, lerIdOuNulo(pedida));

            if (estado.ativa() != null) {
                erro = erro != null ? erro : "Já existe um cronômetro em andamento. Encerre-o antes de estudar outra atividade.";
            } else if (atividade.isEmpty()) {
                erro = erro != null ? erro : "Essa atividade não está disponível para estudar (não existe ou já foi concluída).";
            } else {
                paraEstudar = atividade.get();
            }
        }

        model.put("paraEstudar", paraEstudar);
        model.put("erroCronometro", erro);
        model.put("avisoCronometro", consumirDaSessao(ctx, AVISO_NA_SESSAO));

        ctx.render("templates/cronometro.html", model);
    }

    /** O estado de agora em JSON: o relógio da tela se acerta por aqui (ao voltar para a aba, ao fim de uma fase). */
    public void estado(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        SessaoAtiva ativa = cronometroService.estado(usuarioId).ativa();

        Map<String, Object> resposta = new HashMap<>();
        resposta.put("ativa", ativa != null);

        if (ativa != null) {
            resposta.put("id", ativa.id());
            resposta.put("modo", ativa.modo());
            resposta.put("rodando", ativa.rodando());
            resposta.put("sentido", ativa.contaParaBaixo() ? "desce" : "sobe");
            resposta.put("relogioSeg", ativa.relogioSeg());
            resposta.put("fase", ativa.fase());
            resposta.put("faseRotulo", ativa.getFaseRotulo());
            resposta.put("ciclo", ativa.ciclo());
            resposta.put("decorridoSeg", ativa.decorridoSeg());
            resposta.put("estudadoSeg", ativa.estudadoSeg());
        }

        ctx.header("Cache-Control", "no-store");
        ctx.json(resposta);
    }

    // ------------------------------------------------------------- escrever

    public void iniciar(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        try {
            cronometroService.iniciar(
                    usuarioId,
                    lerModo(ctx.formParam("modo")),
                    lerInteiroOuNulo(ctx.formParam("minutos")),
                    lerInteiroOuNulo(ctx.formParam("foco")),
                    lerInteiroOuNulo(ctx.formParam("pausa")),
                    lerInteiroOuNulo(ctx.formParam("pausaLonga")),
                    lerLongOuNulo(ctx.formParam("disciplinaId"), "Disciplina inválida."),
                    lerLongOuNulo(ctx.formParam("atividadeId"), "Atividade inválida.")
            );

        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
        }

        ctx.redirect("/cronometro");
    }

    public void pausar(Context ctx) {
        executar(ctx, () -> cronometroService.pausar(ctx.attribute(USUARIO_ID_ATTRIBUTE)));
    }

    public void retomar(Context ctx) {
        executar(ctx, () -> cronometroService.retomar(ctx.attribute(USUARIO_ID_ATTRIBUTE)));
    }

    public void finalizar(Context ctx) {
        try {
            // "Encerrar e concluir a atividade" manda concluir=true; "Encerrar e deixar pendente" (ou sem atividade) não.
            boolean concluir = "true".equals(ctx.formParam("concluir"));

            ResultadoDoEncerramento resultado =
                    cronometroService.finalizar(ctx.attribute(USUARIO_ID_ATTRIBUTE), concluir);

            ctx.sessionAttribute(AVISO_NA_SESSAO, resultado.getMensagem());

        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
        }

        ctx.redirect("/cronometro");
    }

    // -------------------------------------------------------------- interno

    /** "Corrigir" uma sessão encerrada: minutos (só para menos) e disciplina. */
    public void corrigirSessao(Context ctx) {
        executar(ctx, () -> {
            cronometroService.corrigirSessao(ctx.attribute("usuarioId"), numeroDaSessao(ctx),
                    inteiroOuNulo(ctx.formParam("minutos")), longoOuNulo(ctx.formParam("disciplinaId")));
            ctx.sessionAttribute(AVISO_NA_SESSAO, "Sessão corrigida.");
        });
    }

    public void excluirSessao(Context ctx) {
        executar(ctx, () -> {
            cronometroService.excluirSessao(ctx.attribute("usuarioId"), numeroDaSessao(ctx));
            ctx.sessionAttribute(AVISO_NA_SESSAO, "Sessão excluída.");
        });
    }

    private static Long numeroDaSessao(Context ctx) {
        Long id = longoOuNulo(ctx.pathParam("id"));

        if (id == null) {
            throw new br.com.sistemaacademico.exception.NotFoundException("Sessão não encontrada.");
        }

        return id;
    }

    private static Integer inteiroOuNulo(String valor) {
        Long numero = longoOuNulo(valor);
        return numero == null || numero > Integer.MAX_VALUE ? null : numero.intValue();
    }

    private static Long longoOuNulo(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }

        try {
            return Long.valueOf(valor.trim());
        } catch (NumberFormatException naoENumero) {
            throw new ValidationException("Informe um número inteiro.");
        }
    }

    private static void executar(Context ctx, Runnable acao) {
        try {
            acao.run();

        } catch (ValidationException erro) {
            ctx.sessionAttribute(ERRO_NA_SESSAO, erro.getMessage());
        }

        ctx.redirect("/cronometro");
    }

    private static ModoDeEstudo lerModo(String texto) {
        if (texto == null || texto.isBlank()) {
            return null; // o serviço avisa "Escolha o modo do cronômetro."
        }

        try {
            return ModoDeEstudo.valueOf(texto.trim().toUpperCase());
        } catch (IllegalArgumentException erro) {
            throw new ValidationException("Modo inválido.");
        }
    }

    private static Integer lerInteiroOuNulo(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }

        try {
            return Integer.valueOf(texto.trim());
        } catch (NumberFormatException erro) {
            throw new ValidationException("Informe os minutos com números inteiros.");
        }
    }

    /** Número vindo do endereço: o que não for número simplesmente não escolhe nada. */
    private static Long lerIdOuNulo(String texto) {
        try {
            return Long.valueOf(texto.trim());
        } catch (NumberFormatException erro) {
            return null;
        }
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

    private static Object consumirDaSessao(Context ctx, String chave) {
        Object valor = ctx.sessionAttribute(chave);
        ctx.sessionAttribute(chave, null);
        return valor;
    }
}
