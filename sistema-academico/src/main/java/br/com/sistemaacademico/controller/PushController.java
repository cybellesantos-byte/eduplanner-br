package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.dto.AssinaturaPushRequest;
import br.com.sistemaacademico.service.PushService;
import io.javalin.http.Context;

import java.util.Map;

/**
 * Notificações push, chamadas pelo JavaScript da tela de Configurações (push.js).
 * Todas exigem login (filtro em /push/*) e, nos POST, o pedido tem de vir do próprio site.
 */
public class PushController {

    private static final String USUARIO_ID_ATTRIBUTE = "usuarioId";

    private final PushService pushService;

    public PushController(PushService pushService) {
        this.pushService = pushService;
    }

    /** {"disponivel": true, "chave": "...", "aparelhos": 1}. Sem chaves configuradas, disponivel=false. */
    public void estado(Context ctx) {
        Long usuarioId = ctx.attribute(USUARIO_ID_ATTRIBUTE);

        ctx.header("Cache-Control", "no-store");
        ctx.json(Map.of(
                "disponivel", pushService.disponivel(),
                "chave", pushService.disponivel() ? pushService.chavePublica() : "",
                "aparelhos", pushService.quantidadeDeAparelhos(usuarioId)
        ));
    }

    public void inscrever(Context ctx) {
        if (!exigirDisponivel(ctx)) {
            return;
        }

        AssinaturaPushRequest pedido = ctx.bodyAsClass(AssinaturaPushRequest.class);
        AssinaturaPushRequest.Chaves chaves = pedido.getKeys();

        pushService.inscrever(
                ctx.attribute(USUARIO_ID_ATTRIBUTE),
                pedido.getEndpoint(),
                chaves == null ? null : chaves.getP256dh(),
                chaves == null ? null : chaves.getAuth()
        );

        ctx.status(201).json(Map.of("ok", true));
    }

    public void cancelar(Context ctx) {
        AssinaturaPushRequest pedido = ctx.bodyAsClass(AssinaturaPushRequest.class);

        boolean apagou = pushService.cancelar(ctx.attribute(USUARIO_ID_ATTRIBUTE), pedido.getEndpoint());

        ctx.json(Map.of("removido", apagou));
    }

    /** Manda uma notificação de teste para os aparelhos da própria conta. */
    public void teste(Context ctx) {
        if (!exigirDisponivel(ctx)) {
            return;
        }

        int entregues = pushService.enviarTeste(ctx.attribute(USUARIO_ID_ATTRIBUTE));

        ctx.json(Map.of("entregues", entregues));
    }

    private boolean exigirDisponivel(Context ctx) {
        if (pushService.disponivel()) {
            return true;
        }

        ctx.status(503).json(Map.of(
                "erro", "As notificações no aparelho não estão configuradas neste servidor."
        ));
        return false;
    }
}
