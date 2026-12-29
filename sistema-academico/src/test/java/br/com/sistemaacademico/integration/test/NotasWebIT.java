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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Notas na tela da disciplina, com o sistema inteiro de pé")
class NotasWebIT extends ApiIntegrationTestSupport {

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

        try (Response r = enviar("/login", formulario, null)) {
            String recebido = r.header("Set-Cookie");
            return recebido.substring(0, recebido.indexOf(';'));
        }
    }

    private Response enviar(String caminho, FormBody formulario, String comCookie) throws Exception {
        Request.Builder pedido = new Request.Builder()
                .url(BASE_URL + caminho)
                .header("Origin", BASE_URL)
                .post(formulario);
        if (comCookie != null) {
            pedido.header("Cookie", comCookie);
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

    private static String achar(String html, String regex) {
        Matcher m = Pattern.compile(regex, Pattern.DOTALL).matcher(html);
        assertTrue(m.find(), "não achei: " + regex);
        return m.group(1).trim();
    }

    private static String media(String html) {
        return achar(html, "Média(?: parcial)?</span>\\s*<strong>(.*?)</strong>");
    }

    private void lancar(String disciplina, String descricao, String valor) throws Exception {
        lancar(disciplina, descricao, valor, "");
    }

    private void lancar(String disciplina, String descricao, String valor, String peso) throws Exception {
        FormBody formulario = new FormBody.Builder().add("descricao", descricao).add("valor", valor).add("peso", peso).build();

        try (Response r = enviar(disciplina + "/notas", formulario, cookie)) {
            assertEquals(302, r.code());
        }
    }

    @Test
    @DisplayName("A média acompanha as notas lançadas e apagadas")
    void mediaAcompanhaAsNotas() throws Exception {
        cookie = entrar(fabrica.criarUsuarioAutenticado());

        FormBody nova = new FormBody.Builder()
                .add("nome", "Cálculo").add("professor", "Ana").add("cargaHoraria", "60").add("totalAulas", "30")
                .add("faltas", "0").add("status", "EM_ANDAMENTO")
                .build();
        try (Response r = enviar("/disciplinas", nova, cookie)) {
            assertEquals(302, r.code());
        }
        String disciplina = achar(abrir("/disciplinas"), "href=\"(/disciplinas/\\d+)\"");

        assertEquals("—", media(abrir(disciplina)));
        // Segue o tema das telas de dentro, e não o das telas de fora (sempre claras).
        assertTrue(abrir(disciplina).contains("data-modo=\"automatico\""));

        lancar(disciplina, "Prova 1", "8");
        lancar(disciplina, "Trabalho", "5,5");
        String comDuas = abrir(disciplina);
        assertEquals("6,75", media(comDuas));
        assertTrue(comDuas.contains("Média parcial"));
        assertTrue(comDuas.contains("Quanto preciso tirar") && comDuas.contains("data-soma=\"13.5\"")
                && comDuas.contains("data-pesos=\"2\""), "faltou a calculadora de quanto preciso tirar");

        // Com peso: média ponderada (8*1 + 5,5*1 + 10*2) / 4 = 8,375 -> 8,38
        lancar(disciplina, "Final", "10", "2");
        String comPeso = abrir(disciplina);
        assertEquals("8,38", media(comPeso));
        assertTrue(comPeso.contains("peso 2") && comPeso.contains("data-soma=\"33.5\"")
                && comPeso.contains("data-pesos=\"4\""), "faltou o peso na tela");
        Matcher acoes = Pattern.compile("action=\"(" + disciplina + "/notas/\\d+/excluir)\"").matcher(comPeso);
        String excluirFinal = null;
        while (acoes.find()) {
            excluirFinal = acoes.group(1);
        }
        try (Response r = enviar(excluirFinal, new FormBody.Builder().build(), cookie)) {
            assertEquals(302, r.code());
        }
        assertEquals("6,75", media(abrir(disciplina)));

        String excluirPrimeira = achar(comDuas, "action=\"(" + disciplina + "/notas/\\d+/excluir)\"");
        try (Response r = enviar(excluirPrimeira, new FormBody.Builder().build(), cookie)) {
            assertEquals(302, r.code());
        }
        assertEquals("5,5", media(abrir(disciplina)));

        // Outra pessoa não consegue lançar nota na disciplina alheia.
        String outra = entrar(fabrica.criarUsuarioAutenticado());
        FormBody invasao = new FormBody.Builder().add("descricao", "x").add("valor", "10").build();
        try (Response r = enviar(disciplina + "/notas", invasao, outra)) {
            assertEquals(404, r.code());
        }
        assertEquals("5,5", media(abrir(disciplina)));
    }
}
