package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.config.TemaDeCor;
import br.com.sistemaacademico.dto.LoginRequest;
import br.com.sistemaacademico.dto.LoginResponse;
import br.com.sistemaacademico.exception.MuitasTentativasException;
import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.security.LimiteDeTentativasDeLogin;
import br.com.sistemaacademico.security.OrigemDoVisitante;
import br.com.sistemaacademico.security.SessaoDeLogin;
import br.com.sistemaacademico.service.AutenticacaoService;
import br.com.sistemaacademico.service.ConfirmacaoDeEmailService;
import io.javalin.http.Context;

import java.util.Map;

public class AutenticacaoController {

    private final AutenticacaoService autenticacaoService;
    private final LimiteDeTentativasDeLogin limiteDeTentativas;

    private ConfirmacaoDeEmailService confirmacao;

    /** Sem isto (testes), ninguém fica pendente de confirmação. */
    public void usarConfirmacao(ConfirmacaoDeEmailService confirmacao) {
        this.confirmacao = confirmacao;
    }

    public AutenticacaoController(
            AutenticacaoService autenticacaoService,
            LimiteDeTentativasDeLogin limiteDeTentativas
    ) {
        this.autenticacaoService = autenticacaoService;
        this.limiteDeTentativas = limiteDeTentativas;
    }

    // Login original da API, usando JSON
    public void login(Context ctx) {
        LoginRequest request = ctx.bodyAsClass(LoginRequest.class);

        LoginResponse response = autenticarComLimite(ctx, request);

        ctx.status(200).json(response);
    }

    // Login da tela HTML, usando formulário
    public void loginFormulario(Context ctx) {
        String email = ctx.formParam("email");
        String senha = ctx.formParam("senha");

        LoginRequest request = new LoginRequest(email, senha);

        try {
            LoginResponse response = autenticarComLimite(ctx, request);

            // A sessão de antes do login não pode virar a sessão da pessoa logada (fixação de sessão).
            SessaoDeLogin.descartarSessaoAnterior(ctx);

            ctx.sessionAttribute("usuarioId", response.getUsuarioId());
            ctx.sessionAttribute("usuarioNome", response.getNome());
            ctx.sessionAttribute("token", response.getToken());
            ctx.sessionAttribute(TemaDeCor.CHAVE_NA_SESSAO, response.getTemaCor());
            ctx.sessionAttribute(TemaDeCor.CHAVE_MODO_NA_SESSAO, response.getTemaModo());

            ctx.redirect("/dashboard");

        } catch (EmailNaoConfirmado exception) {
            ctx.status(401).render("templates/login.html", Map.of(
                    "titulo", "Login - EduPlanner",
                    "erro", exception.getMessage()
            ));

        } catch (UnauthorizedException exception) {
            ctx.status(401).render("templates/login.html", Map.of(
                    "titulo", "Login - EduPlanner",
                    "erro", "E-mail ou senha inválidos."
            ));

        } catch (MuitasTentativasException exception) {
            ctx.status(429)
                    .header("Retry-After", String.valueOf(exception.getSegundosParaTentarDeNovo()))
                    .render("templates/login.html", Map.of(
                            "titulo", "Login - EduPlanner",
                            "erro", exception.getMessage()
                    ));
        }
    }

    /** Botão "Sair" do menu: encerra a sessão no servidor e volta para o login. */
    /** POST /api/logout: encerra o token enviado no cabeçalho. */
    public void logoutApi(Context ctx) {
        String cabecalho = ctx.header("Authorization");
        if (cabecalho != null && cabecalho.startsWith("Bearer ")) {
            autenticacaoService.encerrarAcesso(cabecalho.substring(7).trim());
        }
        ctx.status(204);
    }

    public void logout(Context ctx) {
        autenticacaoService.encerrarAcesso(ctx.sessionAttribute("token"));
        SessaoDeLogin.encerrar(ctx);

        // A mensagem vai numa sessão nova, só para ser mostrada uma vez na tela de login.
        ctx.sessionAttribute("mensagemLogin", "Você saiu da sua conta.");
        ctx.redirect("/login");
    }

    /**
     * Confere o freio ANTES de olhar a senha, e conta só as falhas de senha.
     */
    private LoginResponse autenticarComLimite(Context ctx, LoginRequest request) {
        String origem = OrigemDoVisitante.de(ctx);
        String email = request == null ? null : request.getEmail();

        limiteDeTentativas.verificar(origem, email);

        try {
            LoginResponse resposta = autenticacaoService.autenticar(request);

            limiteDeTentativas.registrarSucesso(origem, email);
            // só depois de a senha conferir: quem não sabe a senha não descobre que a conta está pendente
            if (confirmacao != null && confirmacao.pendente(resposta.getUsuarioId())) {
                confirmacao.enviarLink(resposta.getUsuarioId(), resposta.getNome(), email.trim().toLowerCase());
                throw new EmailNaoConfirmado();
            }

            return resposta;

        } catch (EmailNaoConfirmado e) {
            throw e;
        } catch (UnauthorizedException e) {
            limiteDeTentativas.registrarFalha(origem, email);

            throw e;
        }
    }

    /** A senha está certa, mas a pessoa ainda não abriu o link do e-mail. */
    private static final class EmailNaoConfirmado extends UnauthorizedException {
        EmailNaoConfirmado() {
            super("Confirme o seu e-mail antes de entrar. Enviamos o link para a sua caixa de entrada.");
        }
    }
}
