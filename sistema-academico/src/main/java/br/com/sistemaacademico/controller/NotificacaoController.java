package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.dto.Notificacao;
import br.com.sistemaacademico.service.NotificacaoService;
import br.com.sistemaacademico.service.UsuarioService;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** O sino do topo: a página com os avisos e o resumo (contador) que o sino consulta. */
public class NotificacaoController {

    private static final String USUARIO_ID_ATTRIBUTE = "usuarioId";

    private final NotificacaoService notificacaoService;
    private final UsuarioService usuarioService;

    public NotificacaoController(NotificacaoService notificacaoService, UsuarioService usuarioService) {
        this.notificacaoService = notificacaoService;
        this.usuarioService = usuarioService;
    }

    public void exibirPagina(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        Map<String, Object> model = new HashMap<>();
        model.put("titulo", "Notificações - EduPlanner");
        model.put("usuarioNome", ctx.sessionAttribute("usuarioNome"));
        model.put("avisos", notificacaoService.listar(usuarioId));
        model.put("preferencias", usuarioService.preferenciasDeNotificacao(usuarioId));

        ctx.render("templates/notificacoes.html", model);
    }

    /** {"total": 3, "urgentes": 1}: o sino mostra o total e destaca se houver urgentes (atrasadas). */
    public void resumo(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        List<Notificacao> avisos = notificacaoService.listar(usuarioId);
        long urgentes = avisos.stream().filter(a -> "erro".equals(a.getNivel())).count();

        ctx.header("Cache-Control", "no-store");
        ctx.json(Map.of("total", avisos.size(), "urgentes", urgentes));
    }
}
