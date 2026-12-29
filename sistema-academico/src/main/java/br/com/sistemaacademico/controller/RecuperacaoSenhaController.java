package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.exception.MuitasTentativasException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.security.LimiteDeTentativasDeLogin;
import br.com.sistemaacademico.security.OrigemDoVisitante;
import br.com.sistemaacademico.service.RecuperacaoSenhaService;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.Map;

public class RecuperacaoSenhaController {

    static final String MENSAGEM_PEDIDO_RECEBIDO =
            "Se esse e-mail estiver cadastrado, enviamos um link para você criar "
                    + "uma nova senha. Ele vale por 30 minutos. "
                    + "Confira também a caixa de spam.";

    static final String MENSAGEM_INDISPONIVEL =
            "A recuperação de senha está temporariamente indisponível. "
                    + "Tente novamente mais tarde.";

    private final RecuperacaoSenhaService recuperacaoSenhaService;
    private final LimiteDeTentativasDeLogin limiteDePedidos;

    public RecuperacaoSenhaController(
            RecuperacaoSenhaService recuperacaoSenhaService
    ) {
        this(recuperacaoSenhaService, new LimiteDeTentativasDeLogin());
    }

    /** Cada pedido pode virar um e-mail: este teto protege a cota do dia. */
    private final br.com.sistemaacademico.security.LimiteDiario pedidosPorDia =
            new br.com.sistemaacademico.security.LimiteDiario(40);

    /** @param limiteDePedidos freio por origem para os pedidos de link (conta cada pedido, a conta existindo ou nao) */
    public RecuperacaoSenhaController(
            RecuperacaoSenhaService recuperacaoSenhaService,
            LimiteDeTentativasDeLogin limiteDePedidos
    ) {
        this.recuperacaoSenhaService = recuperacaoSenhaService;
        this.limiteDePedidos = limiteDePedidos;
    }

    public void exibirEsqueciSenha(Context ctx) {
        renderizarEsqueciSenha(ctx, null, null);
    }

    public void solicitarLink(Context ctx) {

        if (!recuperacaoSenhaService.disponivel()) {
            ctx.status(503);
            renderizarEsqueciSenha(ctx, MENSAGEM_INDISPONIVEL, null);
            return;
        }

        try {
            // Cada pedido conta, exista a conta ou nao: o freio nao pode revelar quais e-mails existem.
            limiteDePedidos.verificar(OrigemDoVisitante.de(ctx), ctx.formParam("email"));
            limiteDePedidos.registrarFalha(OrigemDoVisitante.de(ctx), ctx.formParam("email"));
            pedidosPorDia.exigir(OrigemDoVisitante.de(ctx));

            recuperacaoSenhaService.solicitar(
                    ctx.formParam("email")
            );

            // A mesma mensagem, exista a conta ou não.
            renderizarEsqueciSenha(ctx, null, MENSAGEM_PEDIDO_RECEBIDO);

        } catch (ValidationException exception) {
            ctx.status(400);
            renderizarEsqueciSenha(ctx, exception.getMessage(), null);
        } catch (MuitasTentativasException exception) {
            ctx.status(429)
                    .header("Retry-After", String.valueOf(exception.getSegundosParaTentarDeNovo()));
            renderizarEsqueciSenha(ctx, exception.getMessage(), null);
        }
    }

    public void exibirRedefinirSenha(Context ctx) {
        String token = ctx.queryParam("token");

        protegerPaginaDoToken(ctx);

        renderizarRedefinirSenha(
                ctx,
                token,
                recuperacaoSenhaService.linkValido(token),
                null
        );
    }

    public void redefinirSenha(Context ctx) {
        String token = ctx.formParam("token");

        protegerPaginaDoToken(ctx);

        try {
            recuperacaoSenhaService.redefinirSenha(
                    token,
                    ctx.formParam("novaSenha"),
                    ctx.formParam("confirmarSenha")
            );

            ctx.sessionAttribute(
                    "mensagemLogin",
                    "Senha redefinida com sucesso. Faça login com a nova senha."
            );

            ctx.redirect("/login");

        } catch (ValidationException exception) {
            ctx.status(400);

            renderizarRedefinirSenha(
                    ctx,
                    token,
                    recuperacaoSenhaService.linkValido(token),
                    exception.getMessage()
            );
        }
    }

    /**
     * A URL desta página carrega o token. Como a página usa recursos de CDNs
     * externas (Bootstrap), sem estes cuidados o navegador poderia entregar a
     * URL completa, com o token, a terceiros pelo cabeçalho Referer, ou
     * guardá-la em cache.
     */
    private void protegerPaginaDoToken(Context ctx) {
        ctx.header("Referrer-Policy", "no-referrer");
        ctx.header("Cache-Control", "no-store");
    }

    private void renderizarEsqueciSenha(
            Context ctx,
            String erro,
            String mensagem
    ) {
        boolean indisponivel = !recuperacaoSenhaService.disponivel();

        Map<String, Object> model = new HashMap<>();

        model.put("titulo", "Recuperar senha - EduPlanner");
        model.put(
                "erro",
                erro == null && indisponivel ? MENSAGEM_INDISPONIVEL : erro
        );
        model.put("mensagem", mensagem);
        model.put("indisponivel", indisponivel);

        ctx.render("templates/esqueci-senha.html", model);
    }

    private void renderizarRedefinirSenha(
            Context ctx,
            String token,
            boolean linkValido,
            String erro
    ) {
        Map<String, Object> model = new HashMap<>();

        model.put("titulo", "Redefinir senha - EduPlanner");
        model.put("token", token);
        model.put("linkValido", linkValido);
        model.put("erro", erro);

        ctx.render("templates/redefinir-senha.html", model);
    }
}
