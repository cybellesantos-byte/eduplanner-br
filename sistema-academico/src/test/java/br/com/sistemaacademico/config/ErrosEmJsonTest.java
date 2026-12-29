package br.com.sistemaacademico.config;

import br.com.sistemaacademico.controller.SaudeController;
import br.com.sistemaacademico.exception.NotFoundException;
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
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Servidor Javalin real (porta aleatória) para provar o formato das respostas de
 * erro e o endereço /saude.
 */
@DisplayName("Erros em JSON e /saude, com servidor real")
class ErrosEmJsonTest {

    private static Javalin app;
    private static String base;
    private static final HttpClient cliente = HttpClient.newHttpClient();
    private static final AtomicReference<SaudeController.VerificadorDeBanco> banco =
            new AtomicReference<>(() -> true);

    @BeforeAll
    static void subir() {
        app = Javalin.create(config -> {
            config.routes.get("/existe", ctx -> { throw new NotFoundException("Tarefa não encontrada."); });
            config.routes.exception(NotFoundException.class, (e, ctx) ->
                    ctx.status(404).json(Map.of("mensagem", e.getMessage())));
            config.routes.error(404, ctx -> AppConfig.responderErroSeNaoForJson(
                    ctx, 404, "Não encontrado", "Endereço não encontrado."));
            config.routes.error(413, ctx -> AppConfig.responderErroSeNaoForJson(
                    ctx, 413, "Corpo grande demais", "O corpo da requisição excede o tamanho permitido."));
            config.routes.get("/saude", ctx -> new SaudeController(() -> banco.get().bancoResponde()).verificar(ctx));
        });

        app.start(0);
        base = "http://localhost:" + app.port();
    }

    @AfterAll
    static void parar() {
        app.stop();
    }

    private HttpResponse<String> get(String caminho) throws Exception {
        return cliente.send(
                HttpRequest.newBuilder(URI.create(base + caminho)).GET().build(),
                HttpResponse.BodyHandlers.ofString()
        );
    }

    @Test
    @DisplayName("Rota que não existe: 404 em JSON, sem repetir o endereço digitado")
    void rotaInexistenteEmJson() throws Exception {
        HttpResponse<String> r = get("/api/%3Cscript%3Ealert(1)%3C/script%3E");

        assertEquals(404, r.statusCode());
        assertTrue(r.headers().firstValue("Content-Type").orElse("").contains("json"));
        assertTrue(r.body().contains("Endereço não encontrado."), r.body());
        assertFalse(r.body().contains("script"), "o endereço digitado foi repetido: " + r.body());
    }

    @Test
    @DisplayName("Um 404 que o sistema já respondeu (ex.: 'Tarefa não encontrada.') é mantido")
    void jsonJaRespondidoNaoEhSubstituido() throws Exception {
        HttpResponse<String> r = get("/existe");

        assertEquals(404, r.statusCode());
        assertTrue(r.body().contains("Tarefa não encontrada."), r.body());
    }

    @Test
    @DisplayName("/saude responde 200 quando o banco responde")
    void saudeOk() throws Exception {
        banco.set(() -> true);

        HttpResponse<String> r = get("/saude");

        assertEquals(200, r.statusCode());
        assertTrue(r.body().contains("\"banco\":\"ok\""), r.body());
    }

    @Test
    @DisplayName("/saude responde 503 quando o banco não responde")
    void saudeComBancoForaDoAr() throws Exception {
        banco.set(() -> false);

        HttpResponse<String> r = get("/saude");

        assertEquals(503, r.statusCode());
        assertTrue(r.body().contains("\"banco\":\"falha\""), r.body());
    }

    @Test
    @DisplayName("/saude responde 503 (e não 500) quando a verificação lança exceção, sem vazar o motivo")
    void saudeComExcecao() throws Exception {
        banco.set(() -> { throw new IllegalStateException("senha=segredo host=interno"); });

        HttpResponse<String> r = get("/saude");

        assertEquals(503, r.statusCode());
        assertFalse(r.body().contains("segredo"), r.body());
    }
}