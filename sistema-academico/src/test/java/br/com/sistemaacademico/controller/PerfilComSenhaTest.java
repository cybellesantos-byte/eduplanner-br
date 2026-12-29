package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.config.ConfiguracaoDeSessao;
import br.com.sistemaacademico.dto.UsuarioRequest;
import br.com.sistemaacademico.dto.UsuarioResponse;
import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.service.UsuarioService;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Servidor Javalin real com o UsuarioController de verdade (só o serviço é de mentira).
 * Confere o que a PESSOA vê quando erra a senha ao trocar o e-mail ou desativar a conta:
 * nada é alterado, ela continua logada e volta ao perfil com a mensagem (não é jogada para o login).
 */
@DisplayName("Perfil: trocar e-mail e desativar conta pedem a senha (servidor real)")
class PerfilComSenhaTest {

    private static final Long ANA = 1L;

    private static Javalin app;
    private static String base;
    private static UsuarioService servico;

    private static final HttpClient cliente = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @BeforeAll
    static void subir() {
        servico = mock(UsuarioService.class);
        UsuarioController controller = new UsuarioController(servico);

        app = Javalin.create(config -> {
            config.jetty.modifyServletContextHandler(ConfiguracaoDeSessao::aplicar);

            // faz de conta que o filtro de autenticação já passou: é ele que põe o id da conta no pedido
            config.routes.before(ctx -> ctx.attribute("usuarioId", ANA));

            config.routes.get("/abrir", ctx -> {
                ctx.sessionAttribute("marca", "logada");
                ctx.result("ok");
            });
            config.routes.get("/marca", ctx -> {
                Object marca = ctx.sessionAttribute("marca");
                Object erroPerfil = ctx.sessionAttribute("erroPerfil");
                Object erroDesativar = ctx.sessionAttribute("erroDesativar");
                ctx.result(marca + "|" + erroPerfil + "|" + erroDesativar);
            });
            config.routes.get("/aviso-login", ctx -> ctx.result(String.valueOf((Object) ctx.sessionAttribute("mensagemLogin"))));
            config.routes.post("/perfil/atualizar", controller::atualizarFormulario);
            config.routes.post("/perfil/senha", controller::atualizarSenhaFormulario);
            config.routes.post("/perfil/desativar", controller::desativarFormulario);
            config.routes.delete("/usuarios/perfil", controller::desativar);
            config.routes.put("/usuarios/perfil", controller::atualizar);
        });

        app.start(0);
        base = "http://localhost:" + app.port();
    }

    @AfterAll
    static void parar() {
        app.stop();
    }

    @BeforeEach
    void limpar() {
        reset(servico);
    }

    // ------------------------------------------------------------------ apoio

    private static HttpResponse<String> enviar(String metodo, String caminho, String cookie, String corpo, String tipo)
            throws Exception {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(base + caminho))
                .method(metodo, corpo == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(corpo));

        if (tipo != null) {
            pedido.header("Content-Type", tipo);
        }
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }

        return cliente.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static HttpResponse<String> formulario(String caminho, String cookie, String corpo) throws Exception {
        return enviar("POST", caminho, cookie, corpo, "application/x-www-form-urlencoded");
    }

    private static String logada() throws Exception {
        HttpResponse<String> r = enviar("GET", "/abrir", null, null, null);
        String setCookie = r.headers().firstValue("Set-Cookie").orElseThrow();
        return setCookie.substring(0, setCookie.indexOf(';'));
    }

    private static String sessao(String cookie) throws Exception {
        return enviar("GET", "/marca", cookie, null, null).body();
    }

    private static String local(HttpResponse<?> r) {
        return r.headers().firstValue("Location").orElse(null);
    }

    // ------------------------------------------------------------------ trocar e-mail (formulário)

    @Test
    @DisplayName("A senha digitada no formulário chega ao serviço junto com o novo e-mail")
    void senhaChegaAoServico() throws Exception {
        when(servico.atualizar(anyLong(), any())).thenReturn(new UsuarioResponse(ANA, "Ana", "novo@exemplo.com", true, "azul", "automatico"));

        HttpResponse<String> r = formulario("/perfil/atualizar", logada(),
                "nome=Ana&email=novo%40exemplo.com&senhaAtual=Senha%40123");

        assertEquals(302, r.statusCode());
        assertEquals("/perfil", local(r));

        ArgumentCaptor<UsuarioRequest> pedido = ArgumentCaptor.forClass(UsuarioRequest.class);
        verify(servico).atualizar(eq(ANA), pedido.capture());
        assertEquals("novo@exemplo.com", pedido.getValue().getEmail());
        assertEquals("Senha@123", pedido.getValue().getSenhaAtual());
    }

    @Test
    @DisplayName("Senha errada ao trocar o e-mail: volta ao perfil com a mensagem, SEM deslogar a pessoa")
    void senhaErradaNaTrocaDeEmailNaoDeslogaNemQuebra() throws Exception {
        doThrow(new UnauthorizedException("Senha atual inválida.")).when(servico).atualizar(anyLong(), any());
        String cookie = logada();

        HttpResponse<String> r = formulario("/perfil/atualizar", cookie,
                "nome=Ana&email=novo%40exemplo.com&senhaAtual=errada");

        assertEquals(302, r.statusCode(), "um 401 aqui mandaria a pessoa para o login");
        assertEquals("/perfil", local(r));
        assertEquals("logada|Senha atual inválida.|null", sessao(cookie));
    }

    @Test
    @DisplayName("Senha em branco ao trocar o e-mail: volta ao perfil com a mensagem")
    void senhaEmBrancoNaTrocaDeEmail() throws Exception {
        doThrow(new ValidationException("Informe a sua senha atual para trocar o e-mail."))
                .when(servico).atualizar(anyLong(), any());
        String cookie = logada();

        HttpResponse<String> r = formulario("/perfil/atualizar", cookie, "nome=Ana&email=novo%40exemplo.com&senhaAtual=");

        assertEquals("/perfil", local(r));
        assertEquals("logada|Informe a sua senha atual para trocar o e-mail.|null", sessao(cookie));
    }

    // ------------------------------------------------------------------ trocar a senha e avisos

    @Test
    @DisplayName("Confirmação diferente (ou ausente): a senha não é trocada e a pessoa volta direto no cartão Senha")
    void confirmacaoDiferenteNaoTroca() throws Exception {
        for (String confirmacao : new String[]{"&confirmarSenha=Outra%40123", ""}) {
            String cookie = logada();

            HttpResponse<String> r = formulario("/perfil/senha", cookie,
                    "senhaAtual=Senha%40123&novaSenha=Nova%40123" + confirmacao);

            assertEquals("/perfil#senha", local(r));
        }

        verify(servico, never()).atualizarSenha(anyLong(), any());
    }

    @Test
    @DisplayName("Confirmação igual: a senha é trocada e a pessoa vai para o login")
    void confirmacaoIgualTroca() throws Exception {
        HttpResponse<String> r = formulario("/perfil/senha", logada(),
                "senhaAtual=Senha%40123&novaSenha=Nova%40123&confirmarSenha=Nova%40123");

        assertEquals("/login", local(r));
        verify(servico).atualizarSenha(eq(ANA), any());
    }

    @Test
    @DisplayName("Depois de desativar, o login recebe a mensagem de que a conta foi desativada")
    void desativarAvisaNoLogin() throws Exception {
        HttpResponse<String> r = formulario("/perfil/desativar", logada(), "senhaAtual=Senha%40123");

        String novoCookie = r.headers().firstValue("Set-Cookie").orElseThrow();
        String aviso = enviar("GET", "/aviso-login", novoCookie.substring(0, novoCookie.indexOf(';')), null, null).body();

        assertEquals("Conta desativada. Para voltar, use \"Esqueceu sua senha?\".", aviso);
    }

    @Test
    @DisplayName("A tela do perfil tem os alvos para onde o erro volta, com o aviso dentro do cartão, e pede a confirmação")
    void telaTemAlvosEConfirmacao() throws Exception {
        String html = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/templates/perfil.html"));
        int senha = html.indexOf("id=\"senha\"");
        int desativar = html.indexOf("id=\"desativar-conta\"");

        assertTrue(senha > 0 && desativar > senha);
        assertTrue(html.indexOf("${erroSenha != null}") > senha && html.indexOf("${erroSenha != null}") < desativar);
        assertTrue(html.indexOf("${erroDesativar != null}") > desativar);
        assertTrue(html.contains("name=\"confirmarSenha\""));
    }

    // ------------------------------------------------------------------ desativar (formulário)

    @Test
    @DisplayName("Senha ERRADA ao desativar: a conta NÃO é desativada, a pessoa continua logada e vê o motivo")
    void desativarComSenhaErradaNaoFazNada() throws Exception {
        doThrow(new UnauthorizedException("Senha atual inválida.")).when(servico).desativar(anyLong(), anyString());
        String cookie = logada();

        HttpResponse<String> r = formulario("/perfil/desativar", cookie, "senhaAtual=errada");

        assertEquals(302, r.statusCode());
        assertEquals("/perfil#desativar-conta", local(r));
        assertEquals("logada|null|Senha atual inválida.", sessao(cookie),
                "a sessão tem de continuar valendo: a conta não foi desativada");
    }

    @Test
    @DisplayName("Desativar sem digitar a senha: nada acontece e a pessoa continua logada")
    void desativarSemSenhaNaoFazNada() throws Exception {
        doThrow(new ValidationException("Informe a sua senha para desativar a conta."))
                .when(servico).desativar(anyLong(), any());
        String cookie = logada();

        HttpResponse<String> r = formulario("/perfil/desativar", cookie, "");

        assertEquals("/perfil#desativar-conta", local(r));
        assertEquals("logada|null|Informe a sua senha para desativar a conta.", sessao(cookie));
    }

    @Test
    @DisplayName("Senha CERTA ao desativar: a conta é desativada, a sessão encerrada e a pessoa vai para o login")
    void desativarComSenhaCertaEncerraASessao() throws Exception {
        String cookie = logada();

        HttpResponse<String> r = formulario("/perfil/desativar", cookie, "senhaAtual=Senha%40123");

        assertEquals(302, r.statusCode());
        assertEquals("/login", local(r));
        verify(servico).desativar(ANA, "Senha@123");
        assertTrue(sessao(cookie).startsWith("null|"), "a sessão tinha de ser encerrada: " + sessao(cookie));
    }

    // ------------------------------------------------------------------ API

    @Test
    @DisplayName("API: DELETE /usuarios/perfil leva a senha no corpo JSON e responde 204")
    void apiDesativaComSenhaNoCorpo() throws Exception {
        HttpResponse<String> r = enviar("DELETE", "/usuarios/perfil", null,
                "{\"senhaAtual\":\"Senha@123\"}", "application/json");

        assertEquals(204, r.statusCode());
        verify(servico).desativar(ANA, "Senha@123");
    }

    @Test
    @DisplayName("API: DELETE /usuarios/perfil SEM corpo (como era antes) é recusado e nada é desativado")
    void apiSemCorpoNaoDesativa() throws Exception {
        HttpResponse<String> r = enviar("DELETE", "/usuarios/perfil", null, null, null);

        // Este servidor de teste não tem o tratador de erros do sistema (que responde 400 "corpo ausente").
        // O que importa aqui é que o pedido falha e a conta NÃO é desativada.
        assertTrue(r.statusCode() >= 400, "status: " + r.statusCode());
        verify(servico, never()).desativar(anyLong(), any());
    }

    @Test
    @DisplayName("API: PUT /usuarios/perfil aceita senhaAtual no JSON e a repassa ao serviço")
    void apiAtualizaComSenhaAtual() throws Exception {
        when(servico.atualizar(anyLong(), any())).thenReturn(new UsuarioResponse(ANA, "Ana", "novo@exemplo.com", true, "azul", "automatico"));

        HttpResponse<String> r = enviar("PUT", "/usuarios/perfil", null,
                "{\"nome\":\"Ana\",\"email\":\"novo@exemplo.com\",\"senhaAtual\":\"Senha@123\"}", "application/json");

        assertEquals(200, r.statusCode());

        ArgumentCaptor<UsuarioRequest> pedido = ArgumentCaptor.forClass(UsuarioRequest.class);
        verify(servico).atualizar(eq(ANA), pedido.capture());
        assertEquals("Senha@123", pedido.getValue().getSenhaAtual());
    }
}
