package br.com.sistemaacademico.integration.test;

import br.com.sistemaacademico.integration.client.AnotacaoApiClient;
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

@DisplayName("Testes de integração da API - Anotação")
class AnotacaoApiIT extends ApiIntegrationTestSupport {

    private final AuthenticatedUserFactory authenticatedUserFactory =
            new AuthenticatedUserFactory(client, BASE_URL);

    private final DisciplinaApiClient disciplinaApiClient =
            new DisciplinaApiClient(client, BASE_URL);

    private final AnotacaoApiClient anotacaoApiClient =
            new AnotacaoApiClient(client, BASE_URL);

    @Test
    @DisplayName("Deve cadastrar, buscar, listar, atualizar e excluir anotação")
    void deveExecutarFluxoCompletoDeAnotacao() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        Long disciplinaId;

        try (Response response = disciplinaApiClient.cadastrar(
                usuario.getToken(),
                "Arquitetura de Software",
                "Professor Teste",
                60,
                30
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(201, response.code(), body);
            disciplinaId = ResponseUtils.extrairLong(body, "id");
        }

        Long anotacaoId;

        try (Response response = anotacaoApiClient.cadastrar(
                usuario.getToken(),
                "Resumo MVC",
                "Controller chama service e service concentra regra de negócio.",
                disciplinaId
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(201, response.code(), body);
            assertTrue(body.contains("Resumo MVC"));
            anotacaoId = ResponseUtils.extrairLong(body, "id");
        }

        try (Response response = anotacaoApiClient.buscarPorId(
                usuario.getToken(),
                anotacaoId
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(200, response.code(), body);
            assertTrue(body.contains("Resumo MVC"));
        }

        try (Response response = anotacaoApiClient.listar(usuario.getToken())) {
            String body = ResponseUtils.body(response);

            assertEquals(200, response.code(), body);
            assertTrue(body.contains("Resumo MVC"));
        }

        try (Response response = anotacaoApiClient.listarPorDisciplina(
                usuario.getToken(),
                disciplinaId
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(200, response.code(), body);
            assertTrue(body.contains("Resumo MVC"));
        }

        try (Response response = anotacaoApiClient.atualizar(
                usuario.getToken(),
                anotacaoId,
                "Resumo Service",
                "Service valida dados, aplica regras e chama repository.",
                disciplinaId
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(200, response.code(), body);
            assertTrue(body.contains("Resumo Service"));
        }

        try (Response response = anotacaoApiClient.excluir(
                usuario.getToken(),
                anotacaoId
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(204, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar anotação sem autenticação")
    void naoDeveCadastrarAnotacaoSemAutenticacao() throws Exception {
        try (Response response = anotacaoApiClient.cadastrar(
                "",
                "Anotação sem token",
                "Conteúdo válido para teste.",
                1L
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(401, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar anotação com título inválido")
    void naoDeveCadastrarAnotacaoComTituloInvalido() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response = anotacaoApiClient.cadastrar(
                usuario.getToken(),
                "",
                "Conteúdo válido para teste.",
                null
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar anotação com conteúdo inválido")
    void naoDeveCadastrarAnotacaoComConteudoInvalido() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response = anotacaoApiClient.cadastrar(
                usuario.getToken(),
                "Título válido",
                "abc",
                null
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar anotação com disciplina inexistente")
    void naoDeveCadastrarAnotacaoComDisciplinaInexistente() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response = anotacaoApiClient.cadastrar(
                usuario.getToken(),
                "Título válido",
                "Conteúdo válido para teste.",
                999999L
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }
}