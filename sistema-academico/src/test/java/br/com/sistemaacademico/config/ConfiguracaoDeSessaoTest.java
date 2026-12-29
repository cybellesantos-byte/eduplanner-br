package br.com.sistemaacademico.config;

import io.javalin.Javalin;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Servidor Javalin real (porta aleatória) com a mesma configuração de sessão do
 * sistema.
 *
 * Bug real: na primeira visita (sem cookie), o endereço do CSS e das imagens saía
 * com ";jsessionid=..." grudado, o servidor respondia 404 e a tela de login
 * aparecia sem estilo e sem imagem.
 */
@DisplayName("Sessão: só por cookie, HttpOnly e SameSite")
class ConfiguracaoDeSessaoTest {

    private static Javalin app;
    private static String base;
    private static final HttpClient cliente = HttpClient.newHttpClient();

    @BeforeAll
    static void subir() {
        app = Javalin.create(config -> {
            config.jetty.modifyServletContextHandler(ConfiguracaoDeSessao::aplicar);

            // Abre a sessão (como o login faz) e devolve o endereço que o Thymeleaf geraria
            // para um arquivo estático.
            config.routes.get("/pagina", ctx -> {
                ctx.sessionAttribute("usuarioId", 1L);
                ctx.result(ctx.res().encodeURL("/css/login.css"));
            });
        });

        app.start(0);
        base = "http://localhost:" + app.port();
    }

    @AfterAll
    static void parar() {
        app.stop();
    }

    private HttpResponse<String> primeiraVisita() throws Exception {
        return cliente.send(
                HttpRequest.newBuilder(URI.create(base + "/pagina")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    @Test
    @DisplayName("Na primeira visita, o endereço dos arquivos NÃO ganha ';jsessionid=' (o bug da tela quebrada)")
    void enderecoNaoRecebeIdDaSessao() throws Exception {
        HttpResponse<String> r = primeiraVisita();

        assertEquals("/css/login.css", r.body());
        assertFalse(r.body().contains("jsessionid"), r.body());
    }

    @Test
    @DisplayName("O cookie de sessão é HttpOnly e SameSite=Lax")
    void cookieSeguro() throws Exception {
        String cookie = primeiraVisita().headers().firstValue("Set-Cookie").orElse("");

        assertTrue(cookie.startsWith("JSESSIONID="), cookie);
        assertTrue(cookie.contains("HttpOnly"), cookie);
        assertTrue(cookie.contains("SameSite=Lax"), cookie);
    }

    @Test
    @DisplayName("Um id de sessão enviado no endereço nunca é adotado")
    void idNoEnderecoEIgnorado() throws Exception {
        HttpResponse<String> r = cliente.send(
                HttpRequest.newBuilder(URI.create(base + "/pagina;jsessionid=ABC123")).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );

        // O id do endereço nunca é adotado: ou o servidor nem reconhece o endereço
        // (404), ou cria uma sessão NOVA. Em nenhum caso devolve o id que veio na URL.
        String cookie = r.headers().firstValue("Set-Cookie").orElse("");
        assertFalse(cookie.contains("ABC123"), cookie);
    }
}