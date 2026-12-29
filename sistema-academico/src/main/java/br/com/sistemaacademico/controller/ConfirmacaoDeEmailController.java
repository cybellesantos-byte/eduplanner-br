package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.security.SessaoDeLogin;
import br.com.sistemaacademico.service.ConfirmacaoDeEmailService;
import io.javalin.http.Context;

import java.util.HashMap;
import java.util.Map;

/**
 * GET mostra o botão e POST confirma. Confirmar só com o clique no botão impede que o antivírus do e-mail, que abre
 * os links sozinho, ative a conta.
 */
public class ConfirmacaoDeEmailController {

    private final ConfirmacaoDeEmailService servico;

    public ConfirmacaoDeEmailController(ConfirmacaoDeEmailService servico) {
        this.servico = servico;
    }

    private record Tela(String acao, String subtitulo, String botao, String linkInvalido) {
    }

    private static final Tela CADASTRO = new Tela("/confirmar-email",
            "Falta um passo para ativar a sua conta.", "Confirmar meu e-mail",
            "Este link é inválido ou expirou. Entre com o seu e-mail e senha para receber um novo.");

    private static final Tela TROCA = new Tela("/confirmar-troca-email",
            "Confirme para passar a usar este e-mail na sua conta.", "Usar este e-mail",
            "Este link é inválido ou expirou. Peça a troca de novo na tela do seu perfil.");

    public void exibir(Context ctx) {
        String token = ctx.queryParam("token");
        renderizar(ctx, CADASTRO, token, servico.linkValido(token));
    }

    public void confirmar(Context ctx) {
        String token = ctx.formParam("token");
        concluir(ctx, CADASTRO, token, servico.confirmar(token), "E-mail confirmado. Agora é só entrar.");
    }

    public void exibirTroca(Context ctx) {
        String token = ctx.queryParam("token");
        renderizar(ctx, TROCA, token, servico.trocaValida(token));
    }

    public void confirmarTroca(Context ctx) {
        String token = ctx.formParam("token");
        concluir(ctx, TROCA, token, servico.trocar(token), "E-mail trocado. Entre com o e-mail novo.");
    }

    private void concluir(Context ctx, Tela tela, String token, boolean deuCerto, String mensagem) {
        if (!deuCerto) {
            ctx.status(400);
            renderizar(ctx, tela, token, false);
            return;
        }

        // quem estava logado neste aparelho entra de novo, já com o e-mail certo na tela
        SessaoDeLogin.encerrar(ctx);
        ctx.sessionAttribute("mensagemLogin", mensagem);
        ctx.redirect("/login");
    }

    private void renderizar(Context ctx, Tela tela, String token, boolean valido) {
        ctx.header("Referrer-Policy", "no-referrer");
        Map<String, Object> model = new HashMap<>();
        model.put("tela", tela);
        model.put("token", token);
        model.put("linkValido", valido);
        ctx.render("templates/confirmar-email.html", model);
    }
}
