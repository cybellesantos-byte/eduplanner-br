package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.service.BuscaService;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.Map;

/** A busca do topo: GET /busca?q=termo mostra os resultados da própria pessoa. */
public class BuscaController {

    private static final String USUARIO_ID_ATTRIBUTE = "usuarioId";

    private final BuscaService buscaService;

    public BuscaController(BuscaService buscaService) {
        this.buscaService = buscaService;
    }

    public void exibirPagina(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        Map<String, Object> model = new HashMap<>();
        model.put("titulo", "Busca - EduPlanner");
        model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));
        model.put("resposta", buscaService.buscar(usuarioId, ctx.queryParam("q")));

        ctx.render("templates/busca.html", model);
    }
}
