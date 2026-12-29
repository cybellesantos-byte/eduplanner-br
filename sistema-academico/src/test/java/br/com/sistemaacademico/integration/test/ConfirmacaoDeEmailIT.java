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

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** O cadastro com envio de e-mail ligado, contra um servidor de e-mail de mentira. */
@DisplayName("Confirmação de e-mail no cadastro")
class ConfirmacaoDeEmailIT extends ApiIntegrationTestSupport {

    private static final LinkedBlockingQueue<String> CAIXA = new LinkedBlockingQueue<>();
    private static String url;

    private final OkHttpClient semRedirecionar = client.newBuilder().followRedirects(false).build();

    @BeforeAll
    static void ligar() throws Exception {
        ServerSocket correio = new ServerSocket(0);
        Thread leitor = new Thread(() -> receber(correio));
        leitor.setDaemon(true);
        leitor.start();

        url = AmbienteDeApi.subirComVariaveis(Map.of(
                "MAIL_HOST", "localhost",
                "MAIL_PORT", String.valueOf(correio.getLocalPort()),
                "MAIL_STARTTLS", "false",
                "MAIL_USER", "",
                "MAIL_PASSWORD", "",
                "APP_BASE_URL", "http://localhost"));
    }

    @Test
    @DisplayName("Só entra depois de confirmar; e-mail repetido responde igual a um novo")
    void fluxoCompleto() throws Exception {
        String conta = "{\"nome\":\"Pessoa Nova\",\"email\":\"nova@exemplo.com\",\"senha\":\"Senha@123\"}";

        String primeira;
        try (Response r = postarJson("/usuarios", conta)) {
            assertEquals(202, r.code());
            primeira = r.body().string();
        }
        String token = token(proximoEmail());

        try (Response r = entrar()) {
            assertEquals(401, r.code());
            assertTrue(r.body().string().contains("Confirme o seu e-mail"));
        }
        proximoEmail(); // o login reenvia o link

        try (Response r = postarJson("/usuarios", conta)) {
            assertEquals(202, r.code());
            assertEquals(primeira, r.body().string(), "a resposta revelou que o e-mail já existe");
        }
        assertTrue(proximoEmail().contains("/esqueci-senha"));

        Request confirmar = new Request.Builder().url(url + "/confirmar-email").header("Origin", url)
                .post(new FormBody.Builder().add("token", token).build()).build();
        try (Response r = semRedirecionar.newCall(confirmar).execute()) {
            assertEquals(302, r.code());
        }
        try (Response r = semRedirecionar.newCall(confirmar).execute()) {
            assertEquals(400, r.code(), "o link não pode valer duas vezes");
        }
        try (Response r = entrar()) {
            assertEquals(302, r.code());
        }
    }

    @Test
    @DisplayName("Trocar o e-mail: só vale pelo link; trocar a senha cancela; endereço usado responde igual")
    void trocaDeEmail() throws Exception {
        String dono = criarContaConfirmada("dono@exemplo.com");
        criarContaConfirmada("outra@exemplo.com");

        // endereço livre: nada muda até o link
        String livre;
        try (Response r = trocar(dono, "Senha@123", "novo@exemplo.com")) {
            assertEquals(200, r.code());
            livre = r.body().string();
        }
        assertTrue(livre.contains("dono@exemplo.com"), "o e-mail mudou sem confirmação: " + livre);
        String primeiro = token(emailPara("novo@exemplo.com", "dono@exemplo.com"));
        assertEquals(401, entrarNaApi("novo@exemplo.com", "Senha@123"));

        // endereço de outra pessoa: mesma resposta, sem link, e o pedido anterior deixa de valer
        try (Response r = trocar(dono, "Senha@123", "outra@exemplo.com")) {
            assertEquals(200, r.code());
            assertEquals(livre, r.body().string(), "a resposta revelou que o e-mail já existe");
        }
        assertTrue(!emailPara("outra@exemplo.com", "dono@exemplo.com").contains("token="));
        assertEquals(400, confirmarTroca(primeiro));

        // trocar a senha cancela o pedido
        try (Response r = trocar(dono, "Senha@123", "novo@exemplo.com")) {
            assertEquals(200, r.code());
        }
        String cancelado = token(emailPara("novo@exemplo.com", "dono@exemplo.com"));
        Request senha = new Request.Builder().url(url + "/usuarios/perfil/senha").header("Authorization", dono)
                .patch(RequestBody.create("{\"senhaAtual\":\"Senha@123\",\"novaSenha\":\"Outra@456\"}", JSON)).build();
        try (Response r = semRedirecionar.newCall(senha).execute()) {
            assertEquals(204, r.code());
        }
        assertEquals(400, confirmarTroca(cancelado));

        // o limite de pedidos por dia vale para endereço livre ou usado
        dono = bearer("dono@exemplo.com", "Outra@456");
        try (Response r = trocar(dono, "Outra@456", "outra@exemplo.com")) {
            assertEquals(429, r.code());
        }
    }

    @Test
    @DisplayName("Depois de abrir o link, entra com o e-mail novo e o link não vale de novo")
    void trocaConfirmada() throws Exception {
        String conta = criarContaConfirmada("antes@exemplo.com");
        try (Response r = trocar(conta, "Senha@123", "depois@exemplo.com")) {
            assertEquals(200, r.code());
        }
        String token = token(emailPara("depois@exemplo.com", "antes@exemplo.com"));

        assertEquals(302, confirmarTroca(token));
        assertEquals(400, confirmarTroca(token));
        assertEquals(200, entrarNaApi("depois@exemplo.com", "Senha@123"));
        assertEquals(401, entrarNaApi("antes@exemplo.com", "Senha@123"));
    }

    private String criarContaConfirmada(String email) throws Exception {
        try (Response r = postarJson("/usuarios",
                "{\"nome\":\"Pessoa\",\"email\":\"" + email + "\",\"senha\":\"Senha@123\"}")) {
            assertEquals(202, r.code());
        }
        assertEquals(302, postarToken("/confirmar-email", token(proximoEmail())));
        return bearer(email, "Senha@123");
    }

    private String bearer(String email, String senha) throws IOException {
        try (Response r = postarJson("/api/login", "{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}")) {
            Matcher m = Pattern.compile("\"token\":\"([^\"]+)\"").matcher(r.body().string());
            assertTrue(m.find());
            return "Bearer " + m.group(1);
        }
    }

    private int entrarNaApi(String email, String senha) throws IOException {
        try (Response r = postarJson("/api/login", "{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}")) {
            return r.code();
        }
    }

    private Response trocar(String autorizacao, String senha, String novo) throws IOException {
        return semRedirecionar.newCall(new Request.Builder().url(url + "/usuarios/perfil")
                .header("Authorization", autorizacao)
                .put(RequestBody.create("{\"nome\":\"Pessoa\",\"email\":\"" + novo
                        + "\",\"senhaAtual\":\"" + senha + "\"}", JSON)).build()).execute();
    }

    private int confirmarTroca(String token) throws IOException {
        return postarToken("/confirmar-troca-email", token);
    }

    private int postarToken(String rota, String token) throws IOException {
        try (Response r = semRedirecionar.newCall(new Request.Builder().url(url + rota).header("Origin", url)
                .post(new FormBody.Builder().add("token", token).build()).build()).execute()) {
            return r.code();
        }
    }

    /** Os dois e-mails de um pedido: devolve o do endereço novo e confere que o antigo foi avisado. */
    private static String emailPara(String novo, String antigo) throws InterruptedException {
        String um = proximoEmail();
        String dois = proximoEmail();
        boolean umEhDoNovo = um.contains("To: " + novo);
        assertTrue((umEhDoNovo ? dois : um).contains("To: " + antigo), "o endereço antigo não foi avisado");
        return umEhDoNovo ? um : dois;
    }

    private Response entrar() throws IOException {
        return semRedirecionar.newCall(new Request.Builder().url(url + "/login").header("Origin", url)
                .post(new FormBody.Builder().add("email", "nova@exemplo.com").add("senha", "Senha@123").build())
                .build()).execute();
    }

    private Response postarJson(String rota, String corpo) throws IOException {
        return semRedirecionar.newCall(new Request.Builder().url(url + rota)
                .post(RequestBody.create(corpo, JSON)).build()).execute();
    }

    private static String proximoEmail() throws InterruptedException {
        String email = CAIXA.poll(20, TimeUnit.SECONDS);
        assertNotNull(email, "o e-mail não chegou");
        return email;
    }

    /** Desfaz a codificação do e-mail (quoted-printable) e pega o token do link. */
    private static String token(String email) {
        String texto = email.replace("=\n", "").replace("=3D", "=");
        Matcher m = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(texto);
        assertTrue(m.find(), "o e-mail veio sem link: " + texto);
        return m.group(1);
    }

    private static void receber(ServerSocket correio) {
        while (true) {
            try (Socket conexao = correio.accept();
                 BufferedReader entrada = new BufferedReader(
                         new InputStreamReader(conexao.getInputStream(), StandardCharsets.US_ASCII));
                 PrintWriter saida = new PrintWriter(conexao.getOutputStream(), true, StandardCharsets.US_ASCII)) {
                saida.print("220 teste\r\n");
                saida.flush();
                String linha;
                while ((linha = entrada.readLine()) != null) {
                    if (linha.equalsIgnoreCase("DATA")) {
                        saida.print("354 envie\r\n");
                        saida.flush();
                        StringBuilder corpo = new StringBuilder();
                        while ((linha = entrada.readLine()) != null && !linha.equals(".")) {
                            corpo.append(linha).append('\n');
                        }
                        CAIXA.add(corpo.toString());
                    }
                    saida.print(linha != null && linha.startsWith("QUIT") ? "221 tchau\r\n" : "250 ok\r\n");
                    saida.flush();
                }
            } catch (IOException fim) {
                return;
            }
        }
    }
}
