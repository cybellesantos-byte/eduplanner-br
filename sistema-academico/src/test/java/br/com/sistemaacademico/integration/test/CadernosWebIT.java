package br.com.sistemaacademico.integration.test;

import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import br.com.sistemaacademico.integration.support.AuthenticatedUserFactory;
import br.com.sistemaacademico.integration.support.UsuarioAutenticadoTestData;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Cadernos de anotações, com o sistema inteiro de pé")
class CadernosWebIT extends ApiIntegrationTestSupport {

    private final AuthenticatedUserFactory fabrica = new AuthenticatedUserFactory(client, BASE_URL);

    private final OkHttpClient semRedirecionar = client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build();

    private String cookie;

    private String entrar(UsuarioAutenticadoTestData usuario) throws Exception {
        FormBody formulario = new FormBody.Builder()
                .add("email", usuario.getEmail())
                .add("senha", usuario.getSenha())
                .build();

        try (Response r = enviar("/login", formulario)) {
            String recebido = r.header("Set-Cookie");
            return recebido.substring(0, recebido.indexOf(';'));
        }
    }

    private Response enviar(String caminho, FormBody formulario) throws Exception {
        Request.Builder pedido = new Request.Builder()
                .url(BASE_URL + caminho)
                .header("Origin", BASE_URL)
                .post(formulario);
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }
        return semRedirecionar.newCall(pedido.build()).execute();
    }

    private String abrir(String caminho) throws Exception {
        Request pedido = new Request.Builder().url(BASE_URL + caminho).header("Cookie", cookie).build();

        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(200, r.code(), caminho);
            return r.body().string();
        }
    }

    private String salvar(String titulo, String voltarCaderno) throws Exception {
        FormBody formulario = new FormBody.Builder()
                .add("titulo", titulo).add("conteudo", "texto").add("disciplinaId", "")
                .add("voltarCaderno", voltarCaderno)
                .build();

        try (Response r = enviar("/anotacoes", formulario)) {
            assertEquals(302, r.code());
            return r.header("Location");
        }
    }

    @Test
    @DisplayName("Na tela da matéria dá para ler, editar e excluir a anotação, e voltar para ela")
    void naTelaDaMateria() throws Exception {
        cookie = entrar(fabrica.criarUsuarioAutenticado());

        FormBody nova = new FormBody.Builder()
                .add("nome", "Cálculo").add("professor", "Ana").add("cargaHoraria", "60")
                .add("totalAulas", "30").add("faltas", "0").add("status", "EM_ANDAMENTO").add("cor", "4").build();
        try (Response r = enviar("/disciplinas", nova)) {
            assertEquals(302, r.code());
        }
        String disciplina = achar(abrir("/disciplinas"), "href=\"(/disciplinas/\\d+)\"");
        String numero = disciplina.substring(disciplina.lastIndexOf('/') + 1);
        // A cor escolhida no cadastro vale no caderno.
        assertTrue(abrir("/anotacoes").contains("caderno cor-4"));

        String longo = "palavra ".repeat(40) + "fim-do-texto";
        FormBody anotacao = new FormBody.Builder()
                .add("titulo", "Resumo").add("conteudo", longo).add("disciplinaId", numero)
                .add("voltarDisciplina", numero).build();
        try (Response r = enviar("/anotacoes", anotacao)) {
            assertTrue(r.header("Location").endsWith(disciplina));
        }

        String tela = abrir(disciplina);
        assertTrue(tela.contains("fim-do-texto"), "o texto inteiro precisa estar na tela da matéria");
        String editar = achar(tela, "data-acao=\"(/anotacoes/\\d+/editar)\"");

        FormBody mudanca = new FormBody.Builder()
                .add("titulo", "Resumo revisto").add("conteudo", "curto").add("disciplinaId", numero)
                .add("voltarDisciplina", numero).build();
        try (Response r = enviar(editar, mudanca)) {
            assertTrue(r.header("Location").endsWith(disciplina), r.header("Location"));
        }
        assertTrue(abrir(disciplina).contains("Resumo revisto"));

        FormBody apagar = new FormBody.Builder().add("voltarDisciplina", numero).build();
        try (Response r = enviar(editar.replace("/editar", "/excluir"), apagar)) {
            assertTrue(r.header("Location").endsWith(disciplina), r.header("Location"));
        }
        assertFalse(abrir(disciplina).contains("Resumo revisto"));
    }

    private static String achar(String html, String regex) {
        var m = java.util.regex.Pattern.compile(regex).matcher(html);
        assertTrue(m.find(), "não achei: " + regex);
        return m.group(1);
    }

    @Test
    @DisplayName("Salvar volta ao caderno certo, e a busca filtra a tela")
    void salvaEBusca() throws Exception {
        cookie = entrar(fabrica.criarUsuarioAutenticado());

        assertTrue(salvar("Ideia solta", "soltas").endsWith("/anotacoes?caderno=soltas"));
        assertTrue(salvar("Outra coisa", "todas").endsWith("/anotacoes"));
        // Endereço de fora não é aceito como destino.
        assertTrue(salvar("Terceira", "http://exemplo.com").endsWith("/anotacoes"));

        String soltas = abrir("/anotacoes?caderno=soltas");
        assertTrue(soltas.contains("Ideia solta") && soltas.contains("Outra coisa"));

        String busca = abrir("/anotacoes?caderno=soltas&busca=ideia");
        assertTrue(busca.contains("Ideia solta"));
        assertFalse(busca.contains("Outra coisa"));
    }
}
