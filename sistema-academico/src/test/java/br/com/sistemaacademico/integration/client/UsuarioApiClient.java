package br.com.sistemaacademico.integration.client;

import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertNotNull;

public class UsuarioApiClient {

    private static final Pattern TOKEN_PATTERN =
            Pattern.compile("\"token\"\\s*:\\s*\"([^\"]+)\"");

    private final OkHttpClient client;
    private final String baseUrl;

    public UsuarioApiClient(OkHttpClient client, String baseUrl) {
        this.client = client;
        this.baseUrl = baseUrl;
    }

    public Response cadastrar(
            String nome,
            String email,
            String senha
    ) throws IOException {
        String json = """
                {
                  "nome": "%s",
                  "email": "%s",
                  "senha": "%s"
                }
                """.formatted(nome, email, senha);

        Request request = new Request.Builder()
                .url(baseUrl + "/usuarios")
                .post(RequestBody.create(json, ApiIntegrationTestSupport.JSON))
                .build();

        return client.newCall(request).execute();
    }

    public Response login(String email, String senha) throws IOException {
        String json = """
                {
                  "email": "%s",
                  "senha": "%s"
                }
                """.formatted(email, senha);

        Request request = new Request.Builder()
                .url(baseUrl + "/api/login")
                .post(RequestBody.create(json, ApiIntegrationTestSupport.JSON))
                .build();

        return client.newCall(request).execute();
    }

    public String obterToken(String email, String senha) throws IOException {
        try (Response response = login(email, senha)) {
            String body = body(response);

            if (response.code() != 200) {
                throw new IllegalStateException(
                        "Erro ao realizar login. Status: "
                                + response.code()
                                + ". Resposta: "
                                + body
                );
            }

            return extrairToken(body);
        }
    }

    public Response buscarPerfil(String token) throws IOException {
        Request request = new Request.Builder()
                .url(baseUrl + "/usuarios/perfil")
                .get()
                .addHeader("Authorization", "Bearer " + token)
                .build();

        return client.newCall(request).execute();
    }

    public String body(Response response) throws IOException {
        assertNotNull(response.body());
        return response.body().string();
    }

    private String extrairToken(String body) {
        Matcher matcher = TOKEN_PATTERN.matcher(body);

        if (!matcher.find()) {
            throw new IllegalStateException(
                    "Token não encontrado na resposta do login: " + body
            );
        }

        return matcher.group(1);
    }
}