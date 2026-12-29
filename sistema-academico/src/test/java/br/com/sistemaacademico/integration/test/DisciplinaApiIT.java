package br.com.sistemaacademico.integration.test;

import br.com.sistemaacademico.integration.client.DisciplinaApiClient;
import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import br.com.sistemaacademico.integration.support.AuthenticatedUserFactory;
import br.com.sistemaacademico.integration.support.ResponseUtils;
import br.com.sistemaacademico.integration.support.UsuarioAutenticadoTestData;
import okhttp3.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Testes de integração da API - Disciplina")
class DisciplinaApiIT extends ApiIntegrationTestSupport {

    private final AuthenticatedUserFactory authenticatedUserFactory =
            new AuthenticatedUserFactory(client, BASE_URL);

    private final DisciplinaApiClient disciplinaApiClient =
            new DisciplinaApiClient(client, BASE_URL);

    @Test
    @DisplayName("Deve cadastrar e listar disciplina")
    void deveCadastrarEListarDisciplina() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response =
                     disciplinaApiClient.cadastrar(
                             usuario.getToken(),
                             "Programacao Orientada a Objetos",
                             "Rodrigo",
                             60,
                             30
                     )) {

            String body = ResponseUtils.body(response);

            assertEquals(201, response.code(), body);
            assertTrue(body.contains("Programacao Orientada a Objetos"));
        }

        try (Response response =
                     disciplinaApiClient.listar(usuario.getToken())) {

            String body = ResponseUtils.body(response);

            assertEquals(200, response.code(), body);
            assertTrue(body.contains("Programacao Orientada a Objetos"));
        }
    }

    @Test
    @DisplayName("Não deve cadastrar disciplina sem autenticação")
    void naoDeveCadastrarDisciplinaSemAutenticacao() throws Exception {
        try (Response response =
                     disciplinaApiClient.cadastrar(
                             "",
                             "Disciplina Sem Token",
                             "Professor Teste",
                             60,
                             30
                     )) {

            String body = ResponseUtils.body(response);

            assertEquals(401, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar disciplina com nome inválido")
    void naoDeveCadastrarDisciplinaComNomeInvalido() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response =
                     disciplinaApiClient.cadastrar(
                             usuario.getToken(),
                             "",
                             "Professor Teste",
                             60,
                             30
                     )) {

            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar disciplina com carga horária inválida")
    void naoDeveCadastrarDisciplinaComCargaHorariaInvalida() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response =
                     disciplinaApiClient.cadastrar(
                             usuario.getToken(),
                             "Disciplina Teste",
                             "Professor Teste",
                             0,
                             30
                     )) {

            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }

    @Test
    @DisplayName("Deve devolver 404 (e não 400) ao buscar disciplina que não existe")
    void deveDevolver404AoBuscarDisciplinaInexistente() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response =
                     disciplinaApiClient.buscarPorId(usuario.getToken(), 999_999_999L)) {

            String body = ResponseUtils.body(response);

            assertEquals(404, response.code(), body);
            assertTrue(body.contains("Disciplina não encontrada."), body);
        }
    }
}
