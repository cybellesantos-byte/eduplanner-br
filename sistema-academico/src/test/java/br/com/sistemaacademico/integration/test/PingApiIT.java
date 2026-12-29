package br.com.sistemaacademico.integration.test;

import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import okhttp3.Request;
import okhttp3.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes de integração da API - Ping")
class PingApiIT extends ApiIntegrationTestSupport {

    @Test
    @DisplayName("Deve verificar se a API publicada está respondendo")
    void deveVerificarSeApiEstaRespondendo() throws Exception {
        Request request = new Request.Builder()
                .url(BASE_URL + "/ping")
                .get()
                .build();

        try (Response response = client.newCall(request).execute()) {
            assertEquals(200, response.code());
            assertNotNull(response.body());

            String body = response.body().string();

            assertTrue(body.contains("\"status\":\"ok\""));
            assertTrue(body.contains("\"service\":\"eduplanner\""));
            assertTrue(body.contains("\"timestamp\""));
        }
    }
}