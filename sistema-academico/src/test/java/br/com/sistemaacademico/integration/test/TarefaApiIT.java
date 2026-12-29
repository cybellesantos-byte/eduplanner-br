package br.com.sistemaacademico.integration.test;

import br.com.sistemaacademico.integration.client.DisciplinaApiClient;
import br.com.sistemaacademico.integration.client.TarefaApiClient;
import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import br.com.sistemaacademico.integration.support.AuthenticatedUserFactory;
import br.com.sistemaacademico.integration.support.ResponseUtils;
import br.com.sistemaacademico.integration.support.UsuarioAutenticadoTestData;
import okhttp3.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Testes de integração da API - Tarefa")
class TarefaApiIT extends ApiIntegrationTestSupport {

    private final AuthenticatedUserFactory authenticatedUserFactory =
            new AuthenticatedUserFactory(client, BASE_URL);

    private final DisciplinaApiClient disciplinaApiClient =
            new DisciplinaApiClient(client, BASE_URL);

    private final TarefaApiClient tarefaApiClient =
            new TarefaApiClient(client, BASE_URL);

    @Test
    @DisplayName("Deve cadastrar e listar tarefa vinculada a uma disciplina")
    void deveCadastrarEListarTarefaVinculadaADisciplina() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        Long disciplinaId = criarDisciplina(usuario.getToken());

        try (Response response = tarefaApiClient.cadastrar(
                usuario.getToken(),
                "Estudar SQL",
                "Resolver exercicios de consultas SQL",
                LocalDate.now().plusDays(7),
                "ALTA",
                "PENDENTE",
                disciplinaId
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(201, response.code(), body);
            assertTrue(body.contains("Estudar SQL"));
        }

        try (Response response = tarefaApiClient.listar(usuario.getToken())) {
            String body = ResponseUtils.body(response);

            assertEquals(200, response.code(), body);
            assertTrue(body.contains("Estudar SQL"));
        }
    }

    @Test
    @DisplayName("Não deve cadastrar tarefa sem autenticação")
    void naoDeveCadastrarTarefaSemAutenticacao() throws Exception {
        try (Response response = tarefaApiClient.cadastrar(
                "",
                "Tarefa Sem Token",
                "Descricao teste",
                LocalDate.now().plusDays(7),
                "ALTA",
                "PENDENTE",
                1L
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(401, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar tarefa com título inválido")
    void naoDeveCadastrarTarefaComTituloInvalido() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        Long disciplinaId = criarDisciplina(usuario.getToken());

        try (Response response = tarefaApiClient.cadastrar(
                usuario.getToken(),
                "",
                "Descricao teste",
                LocalDate.now().plusDays(7),
                "ALTA",
                "PENDENTE",
                disciplinaId
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar tarefa com disciplina inexistente")
    void naoDeveCadastrarTarefaComDisciplinaInexistente() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response = tarefaApiClient.cadastrar(
                usuario.getToken(),
                "Tarefa Disciplina Inexistente",
                "Descricao teste",
                LocalDate.now().plusDays(7),
                "ALTA",
                "PENDENTE",
                999999L
        )) {
            String body = ResponseUtils.body(response);

            assertTrue(
                    response.code() == 400 || response.code() == 404,
                    "Esperava 400 ou 404, mas veio "
                            + response.code()
                            + ". Resposta: "
                            + body
            );
        }
    }

    private Long criarDisciplina(String token) throws Exception {
        try (Response response = disciplinaApiClient.cadastrar(
                token,
                "Banco de Dados",
                "Rodrigo",
                60,
                30
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(201, response.code(), body);

            return ResponseUtils.extrairLong(body, "id");
        }
    }
}