package br.com.sistemaacademico.integration.support;

import br.com.sistemaacademico.integration.client.UsuarioApiClient;
import okhttp3.OkHttpClient;
import okhttp3.Response;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class AuthenticatedUserFactory {

    private final UsuarioApiClient usuarioApiClient;

    public AuthenticatedUserFactory(OkHttpClient client, String baseUrl) {
        this.usuarioApiClient = new UsuarioApiClient(client, baseUrl);
    }

    public UsuarioAutenticadoTestData criarUsuarioAutenticado() throws Exception {
        String identificador = UUID.randomUUID().toString().substring(0, 8);

        String nome = "Usuario Teste Integracao";
        String email = "teste.integracao." + identificador + "@eduplanner.com";
        String senha = "Senha@123";

        try (Response response = usuarioApiClient.cadastrar(nome, email, senha)) {
            String body = ResponseUtils.body(response);

            assertEquals(
                    201,
                    response.code(),
                    "Erro ao cadastrar usuário de teste: " + body
            );
        }

        String token = usuarioApiClient.obterToken(email, senha);

        return new UsuarioAutenticadoTestData(
                nome,
                email,
                senha,
                token
        );
    }
}