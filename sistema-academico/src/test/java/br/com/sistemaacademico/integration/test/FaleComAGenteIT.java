package br.com.sistemaacademico.integration.test;

import br.com.sistemaacademico.integration.support.AmbienteDeApi;
import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Fale com a gente")
class FaleComAGenteIT extends ApiIntegrationTestSupport {

    private static String url;

    private final OkHttpClient semRedirecionar = client.newBuilder().followRedirects(false).build();

    @BeforeAll
    static void ligar() throws Exception {
        url = AmbienteDeApi.subirComVariaveis(Map.of("ADMIN_EMAIL", " Dona@Exemplo.com "));
    }

    @Test
    @DisplayName("Quem envia não vê os relatos; a administração vê, resolve e reabre; há limite por dia")
    void fluxoCompleto() throws Exception {
        String pessoa = conta("pessoa@exemplo.com");
        String dona = conta("dona@exemplo.com");

        try (Response r = enviar(pessoa, "PROBLEMA", "O botão <script>x()</script> sumiu")) {
            assertEquals(302, r.code());
        }

        // para quem não é da administração a tela não existe, nem para ler nem para mexer
        assertEquals(404, abrir(pessoa, "/relatos").code());
        assertEquals(404, acao(pessoa, "/relatos/1/resolver"));
        assertFalse(corpo(pessoa, "/fale-conosco").contains("Ver relatos recebidos"));

        String lista = corpo(dona, "/relatos");
        assertTrue(lista.contains("&lt;script&gt;"), "a mensagem precisa aparecer como texto");
        assertFalse(lista.contains("<script>x()"));
        assertTrue(lista.contains("pessoa@exemplo.com"));
        assertTrue(lista.contains("veio da tela /tarefas"));
        assertTrue(corpo(dona, "/fale-conosco").contains("Ver relatos recebidos"));

        Matcher m = Pattern.compile("/relatos/(\\d+)/resolver").matcher(lista);
        assertTrue(m.find());
        assertEquals(302, acao(dona, "/relatos/" + m.group(1) + "/resolver"));
        assertTrue(corpo(dona, "/relatos").contains("(resolvido)"));
        assertEquals(302, acao(dona, "/relatos/" + m.group(1) + "/reabrir"));
        assertFalse(corpo(dona, "/relatos").contains("(resolvido)"));

        // o que a pessoa enviou vai no arquivo dos dados dela
        assertTrue(corpo(pessoa, "/perfil/meus-dados").contains("sumiu"));

        for (String[] invalido : new String[][]{{"OUTRO", "x"}, {"SUGESTAO", "   "}, {"SUGESTAO", "a".repeat(2001)}}) {
            try (Response r = enviar(pessoa, invalido[0], invalido[1])) {
                assertEquals(400, r.code());
            }
        }
        for (int i = 2; i <= 5; i++) {
            try (Response r = enviar(pessoa, "SUGESTAO", "ideia " + i)) {
                assertEquals(302, r.code());
            }
        }
        try (Response r = enviar(pessoa, "SUGESTAO", "a sexta")) {
            assertEquals(400, r.code());
        }
        assertFalse(corpo(dona, "/relatos").contains("a sexta"));

        try (Response r = semRedirecionar.newCall(new Request.Builder().url(url + "/relatos").build()).execute()) {
            assertEquals(401, r.code());
        }
    }

    private String conta(String email) throws IOException {
        String json = "{\"nome\":\"Pessoa\",\"email\":\"" + email + "\",\"senha\":\"Senha@123\"}";
        try (Response r = semRedirecionar.newCall(new Request.Builder().url(url + "/usuarios")
                .post(RequestBody.create(json, JSON)).build()).execute()) {
            assertEquals(201, r.code());
        }
        String login = "{\"email\":\"" + email + "\",\"senha\":\"Senha@123\"}";
        try (Response r = semRedirecionar.newCall(new Request.Builder().url(url + "/api/login")
                .post(RequestBody.create(login, JSON)).build()).execute()) {
            Matcher m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(r.body().string());
            assertTrue(m.find());
            return "Bearer " + m.group(1);
        }
    }

    private Response enviar(String quem, String tipo, String mensagem) throws IOException {
        // a tela de onde veio é a que o formulário guardou ao abrir
        String formulario;
        try (Response r = semRedirecionar.newCall(new Request.Builder().url(url + "/fale-conosco")
                .header("Authorization", quem).header("Referer", url + "/tarefas?filtro=1").build()).execute()) {
            formulario = r.body().string();
        }
        Matcher tela = Pattern.compile("name=\"tela\" value=\"([^\"]*)\"").matcher(formulario);
        assertTrue(tela.find(), "o formulário não guardou a tela");
        return semRedirecionar.newCall(new Request.Builder().url(url + "/fale-conosco")
                .header("Authorization", quem)
                .post(new FormBody.Builder().add("tipo", tipo).add("mensagem", mensagem)
                        .add("tela", tela.group(1)).build()).build()).execute();
    }

    private Response abrir(String quem, String rota) throws IOException {
        Response r = semRedirecionar.newCall(new Request.Builder().url(url + rota)
                .header("Authorization", quem).build()).execute();
        r.close();
        return r;
    }

    private String corpo(String quem, String rota) throws IOException {
        try (Response r = semRedirecionar.newCall(new Request.Builder().url(url + rota)
                .header("Authorization", quem).build()).execute()) {
            assertEquals(200, r.code(), rota);
            return r.body().string();
        }
    }

    private int acao(String quem, String rota) throws IOException {
        try (Response r = semRedirecionar.newCall(new Request.Builder().url(url + rota)
                .header("Authorization", quem).post(new FormBody.Builder().build()).build()).execute()) {
            return r.code();
        }
    }
}
