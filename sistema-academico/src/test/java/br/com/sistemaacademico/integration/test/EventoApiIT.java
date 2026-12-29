package br.com.sistemaacademico.integration.test;

import br.com.sistemaacademico.integration.client.EventoApiClient;
import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import br.com.sistemaacademico.integration.support.AuthenticatedUserFactory;
import br.com.sistemaacademico.integration.support.ResponseUtils;
import br.com.sistemaacademico.integration.support.UsuarioAutenticadoTestData;
import okhttp3.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Testes de integração da API - Evento")
class EventoApiIT extends ApiIntegrationTestSupport {

    private final AuthenticatedUserFactory authenticatedUserFactory =
            new AuthenticatedUserFactory(client, BASE_URL);

    private final EventoApiClient eventoApiClient =
            new EventoApiClient(client, BASE_URL);

    @Test
    @DisplayName("Deve cadastrar, buscar, listar, atualizar e excluir evento")
    void deveExecutarFluxoCompletoDeEvento() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        Long eventoId;

        try (Response response = eventoApiClient.cadastrar(
                usuario.getToken(),
                "Prova de Banco de Dados",
                "Revisar SQL e normalização",
                "PROVA",
                LocalDateTime.now().plusDays(7)
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(201, response.code(), body);
            assertTrue(body.contains("Prova de Banco de Dados"));
            assertTrue(body.contains("PROVA"));

            eventoId = ResponseUtils.extrairLong(body, "id");
        }

        try (Response response = eventoApiClient.buscarPorId(
                usuario.getToken(),
                eventoId
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(200, response.code(), body);
            assertTrue(body.contains("Prova de Banco de Dados"));
        }

        try (Response response = eventoApiClient.listar(usuario.getToken())) {
            String body = ResponseUtils.body(response);

            assertEquals(200, response.code(), body);
            assertTrue(body.contains("Prova de Banco de Dados"));
        }

        try (Response response = eventoApiClient.atualizar(
                usuario.getToken(),
                eventoId,
                "Seminário de APS",
                "Preparar apresentação",
                "SEMINARIO",
                LocalDateTime.now().plusDays(10)
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(200, response.code(), body);
            assertTrue(body.contains("Seminário de APS"));
            assertTrue(body.contains("SEMINARIO"));
        }

        try (Response response = eventoApiClient.excluir(
                usuario.getToken(),
                eventoId
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(204, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar evento sem autenticação")
    void naoDeveCadastrarEventoSemAutenticacao() throws Exception {
        try (Response response = eventoApiClient.cadastrar(
                "",
                "Evento Sem Token",
                "Descrição teste",
                "LEMBRETE",
                LocalDateTime.now().plusDays(5)
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(401, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar evento com título inválido")
    void naoDeveCadastrarEventoComTituloInvalido() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response = eventoApiClient.cadastrar(
                usuario.getToken(),
                "",
                "Descrição teste",
                "LEMBRETE",
                LocalDateTime.now().plusDays(5)
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar evento com categoria inválida")
    void naoDeveCadastrarEventoComCategoriaInvalida() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response = eventoApiClient.cadastrar(
                usuario.getToken(),
                "Evento Categoria Inválida",
                "Descrição teste",
                "INVALIDA",
                LocalDateTime.now().plusDays(5)
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }

    @Test
    @DisplayName("Não deve cadastrar evento com data no passado")
    void naoDeveCadastrarEventoComDataNoPassado() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response = eventoApiClient.cadastrar(
                usuario.getToken(),
                "Evento no Passado",
                "Descrição teste",
                "OUTRO",
                LocalDateTime.now().minusDays(1)
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(400, response.code(), body);
        }
    }

    @Test
    @DisplayName("Deve devolver 404 (e não 400) ao buscar evento que não existe")
    void deveDevolver404AoBuscarEventoInexistente() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response = eventoApiClient.buscarPorId(
                usuario.getToken(),
                999_999_999L
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(404, response.code(), body);
            assertTrue(body.contains("Evento não encontrado."), body);
        }
    }

    @Test
    @DisplayName("Deve devolver a data do evento como texto ISO, e não como lista de números")
    void deveDevolverADataEmTextoIso() throws Exception {
        UsuarioAutenticadoTestData usuario =
                authenticatedUserFactory.criarUsuarioAutenticado();

        try (Response response = eventoApiClient.cadastrar(
                usuario.getToken(),
                "Seminário de Redes",
                "Apresentação em grupo",
                "SEMINARIO",
                LocalDateTime.now().plusDays(7)
        )) {
            String body = ResponseUtils.body(response);

            assertEquals(201, response.code(), body);
            assertTrue(
                    body.matches("(?s).*\"dataEvento\":\"\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}.*"),
                    "a data deveria ser texto ISO, mas veio: " + body
            );
            assertTrue(!body.contains("\"dataEvento\":["), body);
        }
    }
}
