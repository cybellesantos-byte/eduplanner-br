package br.com.sistemaacademico.integration.test;

import br.com.sistemaacademico.integration.client.UsuarioApiClient;
import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import br.com.sistemaacademico.integration.support.AuthenticatedUserFactory;
import br.com.sistemaacademico.integration.support.ResponseUtils;
import br.com.sistemaacademico.integration.support.UsuarioAutenticadoTestData;
import okhttp3.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Testes de integração da API - Autenticação")
class AutenticacaoApiIT extends ApiIntegrationTestSupport {

    private final UsuarioApiClient usuarioApiClient =
            new UsuarioApiClient(client, BASE_URL);

    private final AuthenticatedUserFactory authenticatedUserFactory =
            new AuthenticatedUserFactory(client, BASE_URL);

    @Test
    @DisplayName("Deve realizar login com usuário cadastrado")
    void deveRealizarLoginComUsuarioCadastrado() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response =
                     usuarioApiClient.login(usuario.getEmail(), usuario.getSenha())) {

            String body = ResponseUtils.body(response);

            assertEquals(200, response.code(), body);
            assertTrue(body.contains("token"));
            assertTrue(body.contains(usuario.getNome()));
        }
    }

    @Test
    @DisplayName("Não deve realizar login com senha incorreta")
    void naoDeveRealizarLoginComSenhaIncorreta() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response =
                     usuarioApiClient.login(usuario.getEmail(), "SenhaErrada@123")) {

            String body = ResponseUtils.body(response);

            assertEquals(401, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve realizar login com e-mail inexistente")
    void naoDeveRealizarLoginComEmailInexistente() throws Exception {
        String identificador = UUID.randomUUID().toString().substring(0, 8);

        try (Response response =
                     usuarioApiClient.login(
                             "usuario.inexistente." + identificador + "@eduplanner.com",
                             "Senha@123"
                     )) {

            String body = ResponseUtils.body(response);

            assertEquals(401, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve realizar login com e-mail inválido")
    void naoDeveRealizarLoginComEmailInvalido() throws Exception {
        try (Response response =
                     usuarioApiClient.login("email-invalido", "Senha@123")) {

            String body = ResponseUtils.body(response);

            assertEquals(401, response.code(), body);
        }
    }

}