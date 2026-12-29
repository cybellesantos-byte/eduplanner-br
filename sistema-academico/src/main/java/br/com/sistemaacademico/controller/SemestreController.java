package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.repository.SemestreRepositoryJdbc;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.Map;

/** Encerrar o semestre, ver o Histórico e reabrir um semestre encerrado. */
public class SemestreController {

    private static final int TAMANHO_MAXIMO_DO_NOME = 40;

    private final SemestreRepositoryJdbc semestres;

    public SemestreController(SemestreRepositoryJdbc semestres) {
        this.semestres = semestres;
    }

    public void exibirHistorico(Context ctx) {
        Long usuarioId = ctx.attribute("usuarioId");

        Map<String, Object> model = new HashMap<>();
        model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));
        model.put("titulo", "Histórico - EduPlanner");
        model.put("semestres", semestres.historico(usuarioId));
        model.put("avisoSemestre", pegarEApagar(ctx, "avisoSemestre"));
        model.put("erroSemestre", pegarEApagar(ctx, "erroSemestre"));

        ctx.render("templates/historico.html", model);
    }

    public void encerrar(Context ctx) {
        Long usuarioId = ctx.attribute("usuarioId");

        try {
            String nome = nomeValido(ctx.formParam("nome"));

            if (!semestres.encerrar(usuarioId, nome)) {
                throw new ValidationException("Não há semestre aberto para encerrar.");
            }

            ctx.sessionAttribute("avisoSemestre",
                    "Semestre " + nome + " encerrado. Ele ficou guardado aqui no Histórico.");
            ctx.redirect("/disciplinas/historico");

        } catch (ValidationException erro) {
            ctx.sessionAttribute("erroDisciplina", erro.getMessage());
            ctx.redirect("/disciplinas");
        }
    }

    public void reabrir(Context ctx) {
        Long usuarioId = ctx.attribute("usuarioId");

        if (semestres.reabrir(usuarioId, numero(ctx.pathParam("id")))) {
            ctx.sessionAttribute("mensagemSucessoDisciplina", "Semestre reaberto. As disciplinas dele voltaram.");
            ctx.redirect("/disciplinas");
            return;
        }

        ctx.sessionAttribute("erroSemestre",
                "Não deu para reabrir: encerre o semestre atual antes, ou este semestre não existe.");
        ctx.redirect("/disciplinas/historico");
    }

    private static String nomeValido(String informado) {
        String nome = informado == null ? "" : informado.trim();

        if (nome.isEmpty()) {
            throw new ValidationException("Dê um nome ao semestre (por exemplo, 2026.1).");
        }
        if (nome.length() > TAMANHO_MAXIMO_DO_NOME) {
            throw new ValidationException("O nome do semestre pode ter até " + TAMANHO_MAXIMO_DO_NOME + " letras.");
        }

        return nome;
    }

    private static Long numero(String valor) {
        try {
            return Long.parseLong(valor);
        } catch (NumberFormatException naoENumero) {
            return -1L;
        }
    }

    private static Object pegarEApagar(Context ctx, String chave) {
        Object valor = ctx.sessionAttribute(chave);
        ctx.sessionAttribute(chave, null);
        return valor;
    }
}
