package br.com.sistemaacademico.integration.client;

import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;

public class DisciplinaApiClient {

    private final OkHttpClient client;
    private final String baseUrl;

    public DisciplinaApiClient(OkHttpClient client, String baseUrl) {
        this.client = client;
        this.baseUrl = baseUrl;
    }

    public Response cadastrar(
            String token,
            String nome,
            String professor,
            Integer cargaHoraria,
            Integer totalAulas
    ) throws IOException {

        String json = """
                {
                  "nome": "%s",
                  "professor": "%s",
                  "cargaHoraria": %d,
                  "totalAulas": %d
                }
                """.formatted(
                nome,
                professor,
                cargaHoraria,
                totalAulas
        );

        Request request = new Request.Builder()
                .url(baseUrl + "/api/disciplinas")
                .addHeader("Authorization", "Bearer " + token)
                .post(RequestBody.create(json, ApiIntegrationTestSupport.JSON))
                .build();

        return client.newCall(request).execute();
    }

    public Response listar(String token) throws IOException {

        Request request = new Request.Builder()
                .url(baseUrl + "/api/disciplinas")
                .addHeader("Authorization", "Bearer " + token)
                .get()
                .build();

        return client.newCall(request).execute();
    }

    public String body(Response response) throws IOException {

        if (response.body() == null) {
            return "";
        }

        return response.body().string();
    }

    public Response buscarPorId(String token, Long id) throws IOException {

        Request request = new Request.Builder()
                .url(baseUrl + "/api/disciplinas/" + id)
                .addHeader("Authorization", "Bearer " + token)
                .get()
                .build();

        return client.newCall(request).execute();
    }
}
