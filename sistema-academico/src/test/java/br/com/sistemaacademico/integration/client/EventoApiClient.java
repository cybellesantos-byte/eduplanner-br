package br.com.sistemaacademico.integration.client;

import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;
import java.time.LocalDateTime;

public class EventoApiClient {

    private final OkHttpClient client;
    private final String baseUrl;

    public EventoApiClient(OkHttpClient client, String baseUrl) {
        this.client = client;
        this.baseUrl = baseUrl;
    }

    public Response cadastrar(
            String token,
            String titulo,
            String descricao,
            String categoria,
            LocalDateTime dataEvento
    ) throws IOException {

        String json = """
                {
                  "titulo": "%s",
                  "descricao": "%s",
                  "categoria": "%s",
                  "dataEvento": "%s"
                }
                """.formatted(
                titulo,
                descricao,
                categoria,
                dataEvento
        );

        Request request = new Request.Builder()
                .url(baseUrl + "/api/eventos")
                .addHeader("Authorization", "Bearer " + token)
                .post(RequestBody.create(json, ApiIntegrationTestSupport.JSON))
                .build();

        return client.newCall(request).execute();
    }

    public Response listar(String token) throws IOException {
        Request request = new Request.Builder()
                .url(baseUrl + "/api/eventos")
                .addHeader("Authorization", "Bearer " + token)
                .get()
                .build();

        return client.newCall(request).execute();
    }

    public Response buscarPorId(String token, Long id) throws IOException {
        Request request = new Request.Builder()
                .url(baseUrl + "/api/eventos/" + id)
                .addHeader("Authorization", "Bearer " + token)
                .get()
                .build();

        return client.newCall(request).execute();
    }

    public Response atualizar(
            String token,
            Long id,
            String titulo,
            String descricao,
            String categoria,
            LocalDateTime dataEvento
    ) throws IOException {

        String json = """
                {
                  "titulo": "%s",
                  "descricao": "%s",
                  "categoria": "%s",
                  "dataEvento": "%s"
                }
                """.formatted(
                titulo,
                descricao,
                categoria,
                dataEvento
        );

        Request request = new Request.Builder()
                .url(baseUrl + "/api/eventos/" + id)
                .addHeader("Authorization", "Bearer " + token)
                .put(RequestBody.create(json, ApiIntegrationTestSupport.JSON))
                .build();

        return client.newCall(request).execute();
    }

    public Response excluir(String token, Long id) throws IOException {
        Request request = new Request.Builder()
                .url(baseUrl + "/api/eventos/" + id)
                .addHeader("Authorization", "Bearer " + token)
                .delete()
                .build();

        return client.newCall(request).execute();
    }
}