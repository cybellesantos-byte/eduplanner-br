package br.com.sistemaacademico.integration.client;

import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;
import java.time.LocalDate;

public class TarefaApiClient {

    private final OkHttpClient client;
    private final String baseUrl;

    public TarefaApiClient(OkHttpClient client, String baseUrl) {
        this.client = client;
        this.baseUrl = baseUrl;
    }

    public Response cadastrar(
            String token,
            String titulo,
            String descricao,
            LocalDate dataEntrega,
            String prioridade,
            String status,
            Long disciplinaId
    ) throws IOException {

        String json = """
                {
                  "titulo": "%s",
                  "descricao": "%s",
                  "dataEntrega": "%s",
                  "prioridade": "%s",
                  "status": "%s",
                  "disciplinaId": %d
                }
                """.formatted(
                titulo,
                descricao,
                dataEntrega,
                prioridade,
                status,
                disciplinaId
        );

        Request request = new Request.Builder()
                .url(baseUrl + "/api/tarefas")
                .addHeader("Authorization", "Bearer " + token)
                .post(RequestBody.create(json, ApiIntegrationTestSupport.JSON))
                .build();

        return client.newCall(request).execute();
    }

    public Response listar(String token) throws IOException {
        Request request = new Request.Builder()
                .url(baseUrl + "/api/tarefas")
                .addHeader("Authorization", "Bearer " + token)
                .get()
                .build();

        return client.newCall(request).execute();
    }
}