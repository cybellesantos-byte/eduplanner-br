package br.com.sistemaacademico.integration.test;

import br.com.sistemaacademico.integration.client.UsuarioApiClient;
import br.com.sistemaacademico.integration.support.*;
import okhttp3.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Testes de integração da API - Usuário")
class UsuarioApiIT extends ApiIntegrationTestSupport {

    private final UsuarioApiClient usuarioApiClient =
            new UsuarioApiClient(client, BASE_URL);

    private final AuthenticatedUserFactory authenticatedUserFactory =
            new AuthenticatedUserFactory(client, BASE_URL);

    @Test
    @DisplayName("Deve cadastrar usuário e realizar login pela API publicada")
    void deveCadastrarUsuarioERealizarLoginPelaApiPublicada() throws Exception {
        String identificador = UUID.randomUUID().toString().substring(0, 8);

        String nome = "Usuario Teste Integracao";
        String email = "teste.integracao." + identificador + "@eduplanner.com";
        String senha = "Senha@123";

        try (Response cadastroResponse =
                     usuarioApiClient.cadastrar(nome, email, senha)) {

            String body = ResponseUtils.body(cadastroResponse);

            assertEquals(201, cadastroResponse.code(), "Resposta do cadastro: " + body);
            assertTrue(body.contains(email));
            assertTrue(body.contains(nome));
        }

        try (Response loginResponse = usuarioApiClient.login(email, senha)) {
            String body = ResponseUtils.body(loginResponse);

            assertEquals(200, loginResponse.code(), "Resposta do login: " + body);
            assertTrue(body.contains("token"));
            assertTrue(body.contains(nome));
        }
    }

    @Test
    @DisplayName("Não deve cadastrar usuário com e-mail já cadastrado")
    void naoDeveCadastrarUsuarioComEmailJaCadastrado() throws Exception {
        String identificador = UUID.randomUUID().toString().substring(0, 8);

        String nome = "Usuario Teste";
        String email = "duplicado." + identificador + "@eduplanner.com";
        String senha = "Senha@123";

        try (Response response =
                     usuarioApiClient.cadastrar(
                             nome,
                             email,
                             senha
                     )) {

            assertEquals(201, response.code());
        }

        try (Response response =
                     usuarioApiClient.cadastrar(
                             nome,
                             email,
                             senha
                     )) {

            String body = ResponseUtils.body(response);

            assertEquals(409, response.code(), body);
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
                             "nao.existe." + identificador + "@eduplanner.com",
                             "Senha@123"
                     )) {

            String body = ResponseUtils.body(response);

            assertEquals(401, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar usuário com e-mail inválido")
    void naoDeveCadastrarUsuarioComEmailInvalido() throws Exception {
        try (Response response =
                     usuarioApiClient.cadastrar(
                             "Usuario Teste",
                             "email-invalido",
                             "Senha@123"
                     )) {

            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar usuário com senha inválida")
    void naoDeveCadastrarUsuarioComSenhaInvalida() throws Exception {
        String identificador = UUID.randomUUID().toString().substring(0, 8);

        try (Response response =
                     usuarioApiClient.cadastrar(
                             "Usuario Teste",
                             "senha.invalida." + identificador + "@eduplanner.com",
                             "123"
                     )) {

            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }
}