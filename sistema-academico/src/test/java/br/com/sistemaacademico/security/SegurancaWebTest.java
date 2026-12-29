package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.ForbiddenException;
import io.javalin.Javalin;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Sobe um servidor Javalin de verdade (porta aleatória) só com os dois filtros
 * de segurança e testa o que o navegador realmente recebe.
 */
@DisplayName("Cabeçalhos de segurança e proteção CSRF, com servidor real")
class SegurancaWebTest {

    private static Javalin app;
    private static String base;
    private static final HttpClient cliente = HttpClient.newHttpClient();

    @BeforeAll
    static void subir() {
        app = Javalin.create(config -> {
            config.routes.before(new CabecalhosDeSeguranca());
            config.routes.before(new ProtecaoContraRequisicaoDeOutroSite());
            config.routes.get("/pagina", ctx -> ctx.result("oi"));
            config.routes.post("/alterar", ctx -> ctx.result("alterado"));
            config.routes.exception(ForbiddenException.class, (e, ctx) ->
                    ctx.status(403).json(Map.of("mensagem", e.getMessage())));
        });

        app.start(0);
        base = "http://localhost:" + app.port();
    }

    @AfterAll
    static void parar() {
        app.stop();
    }

    private HttpResponse<String> enviar(String metodo, String caminho, String... cabecalhos)
            throws Exception {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(base + caminho))
                .method(metodo, HttpRequest.BodyPublishers.ofString(
                        metodo.equals("GET") ? "" : "x=1"));
        for (int i = 0; i < cabecalhos.length; i += 2) {
            pedido.header(cabecalhos[i], cabecalhos[i + 1]);
        }
        return cliente.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
    }

    private void conferirCabecalhos(HttpResponse<String> r) {
        var h = r.headers();
        assertEquals("DENY", h.firstValue("X-Frame-Options").orElse(null));
        assertEquals("nosniff", h.firstValue("X-Content-Type-Options").orElse(null));
        assertEquals("same-origin", h.firstValue("Referrer-Policy").orElse(null));
        assertEquals("no-store", h.firstValue("Cache-Control").orElse(null));
        assertTrue(h.firstValue("Permissions-Policy").isPresent());

        String csp = h.firstValue("Content-Security-Policy").orElse("");
        assertTrue(csp.contains("script-src 'self'"), csp);
        assertTrue(csp.contains("frame-ancestors 'none'"), csp);
        assertTrue(csp.contains("object-src 'none'"), csp);
        assertTrue(csp.contains("form-action 'self'"), csp);
        // Scripts inline NÃO podem ser permitidos.
        assertFalse(csp.matches(".*script-src[^;]*'unsafe-inline'.*"), csp);
    }

    @Test
    @DisplayName("Uma página comum recebe todos os cabeçalhos de segurança")
    void paginaRecebeCabecalhos() throws Exception {
        conferirCabecalhos(enviar("GET", "/pagina"));
    }

    @Test
    @DisplayName("Páginas que não existem (404) também recebem os cabeçalhos")
    void erro404RecebeCabecalhos() throws Exception {
        HttpResponse<String> r = enviar("GET", "/nao-existe");

        assertEquals(404, r.statusCode());
        conferirCabecalhos(r);
    }

    @Test
    @DisplayName("Resposta recusada por CSRF também recebe os cabeçalhos")
    void erro403RecebeCabecalhos() throws Exception {
        HttpResponse<String> r =
                enviar("POST", "/alterar", "Origin", "https://malvado.com");

        assertEquals(403, r.statusCode());
        conferirCabecalhos(r);
    }

    @Test
    @DisplayName("Atrás do intermediário, com o visitante em HTTPS, o HSTS é enviado")
    void comHstsQuandoOIntermediarioAvisaHttps() throws Exception {
        assertTrue(enviar("GET", "/pagina", "X-Forwarded-Proto", "https").headers()
                .firstValue("Strict-Transport-Security").isPresent());
    }

    @Test
    @DisplayName("HSTS não é enviado em conexão sem HTTPS (não adianta e confunde o localhost)")
    void semHstsEmHttp() throws Exception {
        assertTrue(enviar("GET", "/pagina").headers()
                .firstValue("Strict-Transport-Security").isEmpty());
    }

    @Test
    @DisplayName("POST de outro site é recusado com 403 e NÃO executa a ação")
    void postDeOutroSiteEBarrado() throws Exception {
        HttpResponse<String> r =
                enviar("POST", "/alterar", "Origin", "https://malvado.com");

        assertEquals(403, r.statusCode());
        assertFalse(r.body().contains("alterado"));
        assertTrue(r.body().contains("não veio deste site"));
    }

    @Test
    @DisplayName("POST do próprio site passa")
    void postDoMesmoSitePassa() throws Exception {
        HttpResponse<String> r = enviar(
                "POST", "/alterar", "Origin", "http://localhost:" + app.port());

        assertEquals(200, r.statusCode());
        assertEquals("alterado", r.body());
    }

    @Test
    @DisplayName("POST de programa, sem Origin, passa (a API continua utilizável)")
    void postSemOriginPassa() throws Exception {
        assertEquals(200, enviar("POST", "/alterar").statusCode());
    }

    @Test
    @DisplayName("POST com token Bearer passa mesmo com Origin de fora (não usa cookie)")
    void postComBearerPassa() throws Exception {
        HttpResponse<String> r = enviar(
                "POST", "/alterar",
                "Origin", "https://outro.com", "Authorization", "Bearer abc");

        assertEquals(200, r.statusCode());
    }

    @Test
    @DisplayName("GET de outro site não é bloqueado (leitura não altera nada)")
    void getDeOutroSitePassa() throws Exception {
        assertEquals(200, enviar("GET", "/pagina", "Origin", "https://outro.com").statusCode());
    }
}