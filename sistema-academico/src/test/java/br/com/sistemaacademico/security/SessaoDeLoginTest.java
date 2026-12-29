package br.com.sistemaacademico.security;

import br.com.sistemaacademico.config.ConfiguracaoDeSessao;
import br.com.sistemaacademico.controller.AutenticacaoController;
import br.com.sistemaacademico.dto.LoginResponse;
import br.com.sistemaacademico.exception.ForbiddenException;
import br.com.sistemaacademico.service.AutenticacaoService;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Servidor Javalin real, com o AutenticacaoController de verdade (só o serviço de login é de mentira)
 * e a mesma configuração de sessão do sistema. Reproduz o que foi provado com curl:
 *
 *  - "Sair" só abria a tela de login e a sessão continuava valendo;
 *  - o identificador da sessão era o mesmo antes e depois do login (fixação de sessão).
 */
@DisplayName("Entrar e sair: a sessão muda no login e acaba no logout (servidor real)")
class SessaoDeLoginTest {

    private static final Long ANA = 1L;

    private static Javalin app;
    private static String base;

    /** Sem seguir redirecionamentos e sem guardar cookies sozinho: o teste manda o cookie que quiser. */
    private static final HttpClient cliente = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @BeforeAll
    static void subir() {
        AutenticacaoService servico = mock(AutenticacaoService.class);
        when(servico.autenticar(any())).thenReturn(new LoginResponse("token-da-ana", ANA, "Ana"));

        AutenticacaoController controller =
                new AutenticacaoController(servico, new LimiteDeTentativasDeLogin());

        app = Javalin.create(config -> {
            config.jetty.modifyServletContextHandler(ConfiguracaoDeSessao::aplicar);

            config.routes.before(new ProtecaoContraRequisicaoDeOutroSite());
            config.routes.exception(ForbiddenException.class, (e, ctx) -> ctx.status(403).result(e.getMessage()));

            // a tela de login: abre uma sessão (guarda a mensagem), como o sistema faz
            config.routes.get("/login", ctx -> {
                ctx.sessionAttribute("visitou", true);
                ctx.result("tela de login");
            });
            config.routes.post("/login", controller::loginFormulario);
            config.routes.post("/logout", controller::logout);

            // "o que a sessão sabe": é o que as rotas protegidas leem
            config.routes.get("/quem", ctx -> {
                Object usuarioId = ctx.sessionAttribute("usuarioId");
                ctx.result(String.valueOf(usuarioId));
            });
        });

        app.start(0);
        base = "http://localhost:" + app.port();
    }

    @AfterAll
    static void parar() {
        app.stop();
    }

    // ------------------------------------------------------------------ apoio

    private static HttpResponse<String> enviar(String metodo, String caminho, String cookie, String... cabecalhos)
            throws Exception {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(base + caminho))
                .method(metodo, metodo.equals("GET")
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString("email=ana%40exemplo.com&senha=Senha%40123"))
                .header("Content-Type", "application/x-www-form-urlencoded");

        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }

        for (int i = 0; i < cabecalhos.length; i += 2) {
            pedido.header(cabecalhos[i], cabecalhos[i + 1]);
        }

        return cliente.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** O "JSESSIONID=..." que o servidor mandou, pronto para voltar no cabeçalho Cookie. */
    private static String cookieDe(HttpResponse<?> resposta) {
        return resposta.headers().allValues("Set-Cookie").stream()
                .filter(c -> c.startsWith("JSESSIONID="))
                .map(c -> c.substring(0, c.indexOf(';')))
                .findFirst()
                .orElse(null);
    }

    /** Abre uma sessão como visitante (antes de entrar) e devolve o cookie dela. */
    private static String visitar() throws Exception {
        String cookie = cookieDe(enviar("GET", "/login", null));
        assertNotNull(cookie, "a tela de login deveria abrir uma sessão");
        return cookie;
    }

    private static String entrar(String cookieAntes) throws Exception {
        HttpResponse<String> resposta = enviar("POST", "/login", cookieAntes);

        assertEquals(302, resposta.statusCode());
        assertEquals("/dashboard", resposta.headers().firstValue("Location").orElse(null));

        return cookieDe(resposta);
    }

    private static String quemEstaLogado(String cookie) throws Exception {
        return enviar("GET", "/quem", cookie).body();
    }

    // ------------------------------------------------------------------ entrar

    @Test
    @DisplayName("Entrar troca o identificador da sessão (fixação de sessão)")
    void loginTrocaOIdentificador() throws Exception {
        String antes = visitar();

        String depois = entrar(antes);

        assertNotNull(depois, "o login deveria entregar um cookie de sessão novo");
        assertNotEquals(antes, depois);
    }

    @Test
    @DisplayName("O identificador de ANTES do login não vale como sessão da pessoa logada")
    void identificadorAntigoNaoVira_a_sessaoLogada() throws Exception {
        String plantado = visitar(); // é o que um atacante conseguiria plantar no navegador da vítima

        String logada = entrar(plantado);

        assertEquals(String.valueOf(ANA), quemEstaLogado(logada), "a sessão nova tem a pessoa logada");
        assertEquals("null", quemEstaLogado(plantado), "o identificador plantado não pode enxergar a conta");
    }

    // ------------------------------------------------------------------ sair

    @Test
    @DisplayName("Sair encerra a sessão: o mesmo cookie deixa de enxergar a conta")
    void logoutEncerraASessao() throws Exception {
        String logada = entrar(visitar());
        assertEquals(String.valueOf(ANA), quemEstaLogado(logada));

        HttpResponse<String> saida = enviar("POST", "/logout", logada);

        assertEquals(302, saida.statusCode());
        assertEquals("/login", saida.headers().firstValue("Location").orElse(null));
        assertEquals("null", quemEstaLogado(logada), "depois de sair, o cookie antigo não pode abrir a conta");
    }

    @Test
    @DisplayName("Abrir a tela de login (o que o link Sair fazia) NÃO encerra a sessão: só o POST /logout encerra")
    void soAbrirOLoginNaoDeslogaMasOLogoutSim() throws Exception {
        String logada = entrar(visitar());

        enviar("GET", "/login", logada);
        assertEquals(String.valueOf(ANA), quemEstaLogado(logada),
                "a tela de login não é logout: por isso o menu agora usa POST /logout");

        enviar("POST", "/logout", logada);
        assertEquals("null", quemEstaLogado(logada));
    }

    @Test
    @DisplayName("Sair sem estar logado, ou duas vezes, é inofensivo e volta para o login")
    void sairSemSessaoEDuasVezes() throws Exception {
        HttpResponse<String> semSessao = enviar("POST", "/logout", null);
        assertEquals(302, semSessao.statusCode());
        assertEquals("/login", semSessao.headers().firstValue("Location").orElse(null));

        String logada = entrar(visitar());
        enviar("POST", "/logout", logada);

        HttpResponse<String> denovo = enviar("POST", "/logout", logada);
        assertEquals(302, denovo.statusCode());
    }

    @Test
    @DisplayName("Um POST /logout vindo de outro site é recusado (403) e não derruba a sessão")
    void logoutDeOutroSiteEBarrado() throws Exception {
        String logada = entrar(visitar());

        HttpResponse<String> r = enviar("POST", "/logout", logada, "Origin", "https://malvado.com");

        assertEquals(403, r.statusCode());
        assertEquals(String.valueOf(ANA), quemEstaLogado(logada));
    }

    // ------------------------------------------------------------------ o menu da tela do painel

    @Test
    @DisplayName("O menu próprio do dashboard também sai por POST /logout")
    void dashboardSaiPorPost() throws Exception {
        String html = lerTemplate("/templates/dashboard.html");

        assertTrue(html.contains("<form action=\"/logout\" method=\"post\""), "dashboard sem o formulário de sair");
        assertFalse(html.contains("href=\"/login\""), "o Sair do dashboard não pode ser só um link para /login");
    }

    private static String lerTemplate(String caminho) throws Exception {
        try (InputStream in = SessaoDeLoginTest.class.getResourceAsStream(caminho)) {
            assertNotNull(in, "não achei " + caminho);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
