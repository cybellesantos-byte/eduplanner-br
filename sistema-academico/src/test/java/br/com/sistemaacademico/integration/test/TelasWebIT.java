package br.com.sistemaacademico.integration.test;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.integration.support.AmbienteDeApi;
import br.com.sistemaacademico.integration.support.ApiIntegrationTestSupport;
import br.com.sistemaacademico.integration.support.AuthenticatedUserFactory;
import br.com.sistemaacademico.integration.support.UsuarioAutenticadoTestData;
import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.MediaType;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Entra pelo formulário de login, como uma pessoa, e abre cada tela com o cookie de
 * sessão. Confere o que só aparece com o sistema inteiro de pé: o menu e o topo
 * compartilhados, com o item certo destacado e o nome de quem está logada.
 */
@DisplayName("Telas do sistema com login real (menu e topo compartilhados)")
class TelasWebIT extends ApiIntegrationTestSupport {

    private static final List<String> TELAS = List.of(
            "disciplinas", "tarefas", "planejamento", "anotacoes", "cronometro", "metas",
            "progresso", "perfil", "configuracoes"
    );

    private final AuthenticatedUserFactory fabrica =
            new AuthenticatedUserFactory(client, BASE_URL);

    // Sem seguir redirecionamentos: queremos ver o 302 do login.
    private final OkHttpClient semRedirecionar = client.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build();

    private String entrar(UsuarioAutenticadoTestData usuario) throws Exception {
        FormBody formulario = new FormBody.Builder()
                .add("email", usuario.getEmail())
                .add("senha", usuario.getSenha())
                .build();

        Request pedido = new Request.Builder()
                .url(BASE_URL + "/login")
                .header("Origin", BASE_URL)
                .post(formulario)
                .build();

        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(302, r.code(), "o login pelo formulário deveria redirecionar");
            assertTrue(r.header("Location").contains("/dashboard"));

            String cookie = r.header("Set-Cookie");
            assertTrue(cookie != null && cookie.startsWith("JSESSIONID="), "sem cookie de sessão");

            return cookie.substring(0, cookie.indexOf(';'));
        }
    }

    private String abrir(String tela, String cookie) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/" + tela)
                .header("Cookie", cookie)
                .build();

        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(200, r.code(), "a tela /" + tela + " não abriu logada");
            return r.body().string();
        }
    }

    private static String primeiro(String html, String regex) {
        Matcher m = Pattern.compile(regex, Pattern.DOTALL).matcher(html);
        assertTrue(m.find(), "não achei: " + regex);
        return m.group(1).trim().replaceAll("\\s+", " ");
    }

    @Test
    @DisplayName("Em cada tela, o item certo do menu fica destacado e o topo mostra o nome e a inicial de quem logou")
    void menuETopoEmTodasAsTelas() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String cookie = entrar(usuario);

        for (String tela : TELAS) {
            String html = abrir(tela, cookie);

            String ativo = primeiro(html,
                    "<a href=\"(/[a-z]+)\"[^>]*class=\"[^\"]*\\bactive\\b[^\"]*\"");
            assertEquals("/" + tela, ativo, "item destacado errado em /" + tela);

            assertEquals(
                    usuario.getNome(),
                    primeiro(html, "class=\"profile-mini\".*?<b[^>]*>(.*?)</b>"),
                    "nome no topo errado em /" + tela
            );
            assertEquals(
                    usuario.getNome().substring(0, 1).toUpperCase(),
                    primeiro(html, "class=\"avatar\"[^>]*>(.*?)</span>"),
                    "inicial no topo errada em /" + tela
            );
        }
    }

    @Test
    @DisplayName("Sem login, as telas mandam para o login (e não mostram menu nenhum)")
    void semLoginVaiParaOLogin() throws Exception {
        for (String tela : TELAS) {
            Request pedido = new Request.Builder()
                    .url(BASE_URL + "/" + tela)
                    .header("Accept", "text/html")
                    .build();

            try (Response r = semRedirecionar.newCall(pedido).execute()) {
                assertEquals(302, r.code(), "/" + tela + " deveria redirecionar para o login");
                assertTrue(r.header("Location").contains("/login"), r.header("Location"));
            }
        }
    }

    private String dataCorDe(String tela, String cookie) throws Exception {
        Request.Builder pedido = new Request.Builder().url(BASE_URL + "/" + tela);
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }

        try (Response r = semRedirecionar.newCall(pedido.build()).execute()) {
            assertEquals(200, r.code());
            return primeiro(r.body().string(), "<html[^>]*data-cor=\"([^\"]*)\"");
        }
    }

    /** Cadastra pelo formulário, como uma pessoa, escolhendo (ou não) a cor. */
    private void cadastrarPeloFormulario(String email, String cor) throws Exception {
        FormBody.Builder formulario = new FormBody.Builder()
                .add("nome", "Pessoa Colorida")
                .add("email", email)
                .add("senha", "Senha@123");
        if (cor != null) {
            formulario.add("temaCor", cor);
        }

        Request pedido = new Request.Builder()
                .url(BASE_URL + "/cadastro")
                .header("Origin", BASE_URL)
                .post(formulario.build())
                .build();

        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(302, r.code(), "o cadastro deveria redirecionar para o login");
        }
    }

    private int trocarCorPeloFormulario(String cookie, String cor) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/configuracoes/tema")
                .header("Origin", BASE_URL)
                .header("Cookie", cookie)
                .post(new FormBody.Builder().add("temaCor", cor).build())
                .build();

        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            return r.code();
        }
    }

    private UsuarioAutenticadoTestData novaPessoaComCor(String cor) throws Exception {
        String id = UUID.randomUUID().toString().substring(0, 8);
        String email = "cor." + id + "@eduplanner.com";
        cadastrarPeloFormulario(email, cor);
        return new UsuarioAutenticadoTestData("Pessoa Colorida", email, "Senha@123", null);
    }

    @Test
    @DisplayName("Telas de FORA (login, cadastro, recuperação): sempre azul, mesmo para quem escolheu outra cor")
    void telasDeForaSaoSempreAzuis() throws Exception {
        UsuarioAutenticadoTestData pessoa = novaPessoaComCor("terracota");
        String sessao = entrar(pessoa);

        // Dentro é terracota; fora, com a MESMA sessão, continua azul.
        assertEquals("terracota", dataCorDe("configuracoes", sessao));

        for (String tela : List.of("login", "cadastro", "esqueci-senha", "")) {
            assertEquals("azul", dataCorDe(tela, null), "sem sessão em /" + tela);
            assertEquals("azul", dataCorDe(tela, sessao), "com sessão de terracota em /" + tela);
        }
    }

    @Test
    @DisplayName("Quem ainda não escolheu entra em azul nas telas de dentro")
    void telasDeDentroComecamEmAzul() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        for (String tela : TELAS) {
            assertEquals("azul", dataCorDe(tela, sessao), "padrão em /" + tela);
        }
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"ameixa", "azul", "verde-azulado", "terracota", "verde-musgo", "rosa"})
    @DisplayName("Cor escolhida no cadastro vale em todas as telas de dentro depois do login")
    void corDoCadastroValeDentro(String cor) throws Exception {
        String sessao = entrar(novaPessoaComCor(cor));

        for (String tela : TELAS) {
            assertEquals(cor, dataCorDe(tela, sessao), "cor do cadastro em /" + tela);
        }
    }

    @Test
    @DisplayName("Cadastro sem escolher cor fica azul; cor inventada é recusada")
    void cadastroSemCorOuComCorInventada() throws Exception {
        String sessao = entrar(novaPessoaComCor(null));
        assertEquals("azul", dataCorDe("dashboard", sessao));

        FormBody formulario = new FormBody.Builder()
                .add("nome", "Pessoa Colorida")
                .add("email", "invalida." + UUID.randomUUID().toString().substring(0, 8) + "@eduplanner.com")
                .add("senha", "Senha@123")
                .add("temaCor", "roxo")
                .build();

        Request pedido = new Request.Builder()
                .url(BASE_URL + "/cadastro")
                .header("Origin", BASE_URL)
                .post(formulario)
                .build();

        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(400, r.code());
            assertTrue(r.body().string().contains("Cor do tema inválida"));
        }
    }

    @Test
    @DisplayName("Trocar a cor em Configurações vale já na tela seguinte, fica na conta e vale num novo login")
    void trocarCorEmConfiguracoes() throws Exception {
        UsuarioAutenticadoTestData pessoa = novaPessoaComCor("rosa");
        String sessao = entrar(pessoa);

        assertEquals(302, trocarCorPeloFormulario(sessao, "verde-musgo"));

        for (String tela : TELAS) {
            assertEquals("verde-musgo", dataCorDe(tela, sessao), "depois da troca em /" + tela);
        }

        // Outra sessão (outro computador) da mesma conta: a cor veio do banco.
        String outraSessao = entrar(pessoa);
        assertEquals("verde-musgo", dataCorDe("dashboard", outraSessao));
    }

    @Test
    @DisplayName("Trocar a cor de uma conta não muda a de outra")
    void trocaNaoAfetaOutraConta() throws Exception {
        UsuarioAutenticadoTestData ana = novaPessoaComCor("rosa");
        UsuarioAutenticadoTestData bia = novaPessoaComCor("terracota");

        String sessaoAna = entrar(ana);
        String sessaoBia = entrar(bia);

        trocarCorPeloFormulario(sessaoAna, "azul");

        assertEquals("azul", dataCorDe("dashboard", sessaoAna));
        assertEquals("terracota", dataCorDe("dashboard", sessaoBia));
        assertEquals("terracota", dataCorDe("dashboard", entrar(bia)));
    }

    @Test
    @DisplayName("Cor inventada ou vazia na troca é recusada e a cor atual continua")
    void trocaInvalidaMantemACorAtual() throws Exception {
        String sessao = entrar(novaPessoaComCor("terracota"));

        for (String ruim : List.of("roxo", "", "AZUL", "<script>")) {
            assertEquals(302, trocarCorPeloFormulario(sessao, ruim));
            assertEquals("terracota", dataCorDe("configuracoes", sessao), "depois de tentar [" + ruim + "]");
        }
    }

    @Test
    @DisplayName("A troca de cor pede login e não aceita pedido de outro site")
    void trocaExigeLoginEOrigemDoSite() throws Exception {
        Request semLogin = new Request.Builder()
                .url(BASE_URL + "/configuracoes/tema")
                .header("Origin", BASE_URL)
                .header("Accept", "text/html")
                .post(new FormBody.Builder().add("temaCor", "rosa").build())
                .build();
        try (Response r = semRedirecionar.newCall(semLogin).execute()) {
            assertTrue(r.code() == 302 || r.code() == 401, "sem login: " + r.code());
        }

        String sessao = entrar(novaPessoaComCor("terracota"));
        Request deFora = new Request.Builder()
                .url(BASE_URL + "/configuracoes/tema")
                .header("Origin", "https://site-malicioso.example")
                .header("Cookie", sessao)
                .post(new FormBody.Builder().add("temaCor", "rosa").build())
                .build();
        try (Response r = semRedirecionar.newCall(deFora).execute()) {
            assertTrue(r.code() >= 400, "de outro site: " + r.code());
        }
        assertEquals("terracota", dataCorDe("configuracoes", sessao));
    }

    @Test
    @DisplayName("Configurações mostra as seis cores, com a atual marcada")
    void configuracoesMostraSeletor() throws Exception {
        String sessao = entrar(novaPessoaComCor("verde-azulado"));

        Request pedido = new Request.Builder()
                .url(BASE_URL + "/configuracoes")
                .header("Cookie", sessao)
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            String html = r.body().string();
            for (String cor : List.of("ameixa", "azul", "verde-azulado", "terracota", "verde-musgo", "rosa")) {
                assertTrue(html.contains("value=\"" + cor + "\""), "falta a opção " + cor);
            }
            assertTrue(Pattern.compile("value=\"verde-azulado\"[^>]*checked", Pattern.DOTALL).matcher(html).find(),
                    "a cor atual deveria vir marcada");
        }
    }

    @Test
    @DisplayName("Cadastro mostra as seis cores com azul marcada")
    void cadastroMostraSeletor() throws Exception {
        Request pedido = new Request.Builder().url(BASE_URL + "/cadastro").build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            String html = r.body().string();
            assertEquals(6, Pattern.compile("name=\"temaCor\"").matcher(html).results().count());
            assertTrue(Pattern.compile("value=\"azul\"[^>]*checked", Pattern.DOTALL).matcher(html).find());
        }
    }

    @Test
    @DisplayName("API: PUT /usuarios/perfil/tema troca a cor, e cor inventada dá 400")
    void apiTrocaCor() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        MediaType json = MediaType.get("application/json");

        Request ok = new Request.Builder()
                .url(BASE_URL + "/usuarios/perfil/tema")
                .header("Authorization", "Bearer " + usuario.getToken())
                .put(RequestBody.create("{\"temaCor\":\"rosa\"}", json))
                .build();
        try (Response r = semRedirecionar.newCall(ok).execute()) {
            assertEquals(200, r.code());
            assertTrue(r.body().string().contains("rosa"));
        }

        Request ruim = new Request.Builder()
                .url(BASE_URL + "/usuarios/perfil/tema")
                .header("Authorization", "Bearer " + usuario.getToken())
                .put(RequestBody.create("{\"temaCor\":\"roxo\"}", json))
                .build();
        try (Response r = semRedirecionar.newCall(ruim).execute()) {
            assertEquals(400, r.code());
        }

        Request perfil = new Request.Builder()
                .url(BASE_URL + "/usuarios/perfil")
                .header("Authorization", "Bearer " + usuario.getToken())
                .build();
        try (Response r = semRedirecionar.newCall(perfil).execute()) {
            assertTrue(r.body().string().contains("\"temaCor\":\"rosa\""));
        }
    }

    // ------------------------------------------------------ modo claro/escuro

    private String dataModoDe(String tela, String cookie) throws Exception {
        Request.Builder pedido = new Request.Builder().url(BASE_URL + "/" + tela);
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }

        try (Response r = semRedirecionar.newCall(pedido.build()).execute()) {
            assertEquals(200, r.code());
            return primeiro(r.body().string(), "<html[^>]*data-modo=\"([^\"]*)\"");
        }
    }

    private int trocarModoPeloFormulario(String cookie, String modo) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/configuracoes/modo")
                .header("Origin", BASE_URL)
                .header("Cookie", cookie)
                .post(new FormBody.Builder().add("temaModo", modo).build())
                .build();

        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            return r.code();
        }
    }

    @Test
    @DisplayName("Quem ainda não escolheu o modo entra em automático (segue o computador)")
    void modoComecaAutomatico() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        for (String tela : TELAS) {
            assertEquals("automatico", dataModoDe(tela, sessao), "padrão em /" + tela);
        }
    }

    @Test
    @DisplayName("Telas de FORA são sempre claras, mesmo para quem escolheu o modo escuro")
    void telasDeForaSaoSempreClaras() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        assertEquals(302, trocarModoPeloFormulario(sessao, "escuro"));
        assertEquals("escuro", dataModoDe("configuracoes", sessao));

        for (String tela : List.of("login", "cadastro", "esqueci-senha", "")) {
            assertEquals("claro", dataModoDe(tela, null), "sem sessão em /" + tela);
            assertEquals("claro", dataModoDe(tela, sessao), "com sessão escura em /" + tela);
        }
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"automatico", "claro", "escuro"})
    @DisplayName("Trocar o modo vale em todas as telas de dentro, fica na conta e vale num novo login")
    void trocarModoEmConfiguracoes(String modo) throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(pessoa);

        assertEquals(302, trocarModoPeloFormulario(sessao, modo));

        for (String tela : TELAS) {
            assertEquals(modo, dataModoDe(tela, sessao), "depois da troca em /" + tela);
        }

        String outraSessao = entrar(pessoa);
        assertEquals(modo, dataModoDe("dashboard", outraSessao));
    }

    @Test
    @DisplayName("O modo é independente da cor: trocar um não muda o outro")
    void modoECorSaoIndependentes() throws Exception {
        String sessao = entrar(novaPessoaComCor("terracota"));

        trocarModoPeloFormulario(sessao, "escuro");
        assertEquals("terracota", dataCorDe("dashboard", sessao));
        assertEquals("escuro", dataModoDe("dashboard", sessao));

        trocarCorPeloFormulario(sessao, "rosa");
        assertEquals("rosa", dataCorDe("dashboard", sessao));
        assertEquals("escuro", dataModoDe("dashboard", sessao));
    }

    @Test
    @DisplayName("Trocar o modo de uma conta não muda o de outra")
    void trocaDeModoNaoAfetaOutraConta() throws Exception {
        UsuarioAutenticadoTestData ana = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData bia = fabrica.criarUsuarioAutenticado();

        String sessaoAna = entrar(ana);
        String sessaoBia = entrar(bia);

        trocarModoPeloFormulario(sessaoAna, "escuro");

        assertEquals("escuro", dataModoDe("dashboard", sessaoAna));
        assertEquals("automatico", dataModoDe("dashboard", sessaoBia));
        assertEquals("automatico", dataModoDe("dashboard", entrar(bia)));
    }

    @Test
    @DisplayName("Modo inventado ou vazio na troca é recusado e o modo atual continua")
    void trocaDeModoInvalidaMantemOModoAtual() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        trocarModoPeloFormulario(sessao, "escuro");

        for (String ruim : List.of("noturno", "", "ESCURO", "<script>")) {
            assertEquals(302, trocarModoPeloFormulario(sessao, ruim));
            assertEquals("escuro", dataModoDe("configuracoes", sessao), "depois de tentar [" + ruim + "]");
        }
    }

    @Test
    @DisplayName("A troca de modo pede login e não aceita pedido de outro site")
    void trocaDeModoExigeLoginEOrigemDoSite() throws Exception {
        Request semLogin = new Request.Builder()
                .url(BASE_URL + "/configuracoes/modo")
                .header("Origin", BASE_URL)
                .header("Accept", "text/html")
                .post(new FormBody.Builder().add("temaModo", "escuro").build())
                .build();
        try (Response r = semRedirecionar.newCall(semLogin).execute()) {
            assertTrue(r.code() == 302 || r.code() == 401, "sem login: " + r.code());
        }

        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        Request deFora = new Request.Builder()
                .url(BASE_URL + "/configuracoes/modo")
                .header("Origin", "https://site-malicioso.example")
                .header("Cookie", sessao)
                .post(new FormBody.Builder().add("temaModo", "escuro").build())
                .build();
        try (Response r = semRedirecionar.newCall(deFora).execute()) {
            assertTrue(r.code() >= 400, "de outro site: " + r.code());
        }
        assertEquals("automatico", dataModoDe("configuracoes", sessao));
    }

    @Test
    @DisplayName("Configurações mostra os três modos, com o atual marcado")
    void configuracoesMostraSeletorDeModo() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        trocarModoPeloFormulario(sessao, "claro");

        Request pedido = new Request.Builder()
                .url(BASE_URL + "/configuracoes")
                .header("Cookie", sessao)
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            String html = r.body().string();
            assertEquals(3, Pattern.compile("name=\"temaModo\"").matcher(html).results().count());
            for (String modo : List.of("automatico", "claro", "escuro")) {
                assertTrue(html.contains("value=\"" + modo + "\""), "falta a opção " + modo);
            }
            assertTrue(Pattern.compile("value=\"claro\"[^>]*checked", Pattern.DOTALL).matcher(html).find(),
                    "o modo atual deveria vir marcado");
        }
    }

    @Test
    @DisplayName("API: PUT /usuarios/perfil/modo troca o modo, e modo inventado dá 400")
    void apiTrocaModo() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        MediaType json = MediaType.get("application/json");

        Request ok = new Request.Builder()
                .url(BASE_URL + "/usuarios/perfil/modo")
                .header("Authorization", "Bearer " + usuario.getToken())
                .put(RequestBody.create("{\"temaModo\":\"escuro\"}", json))
                .build();
        try (Response r = semRedirecionar.newCall(ok).execute()) {
            assertEquals(200, r.code());
            assertTrue(r.body().string().contains("escuro"));
        }

        Request ruim = new Request.Builder()
                .url(BASE_URL + "/usuarios/perfil/modo")
                .header("Authorization", "Bearer " + usuario.getToken())
                .put(RequestBody.create("{\"temaModo\":\"noturno\"}", json))
                .build();
        try (Response r = semRedirecionar.newCall(ruim).execute()) {
            assertEquals(400, r.code());
        }

        Request perfil = new Request.Builder()
                .url(BASE_URL + "/usuarios/perfil")
                .header("Authorization", "Bearer " + usuario.getToken())
                .build();
        try (Response r = semRedirecionar.newCall(perfil).execute()) {
            assertTrue(r.body().string().contains("\"temaModo\":\"escuro\""));
        }
    }

    @Test
    @DisplayName("Todas as telas de dentro trazem o botão do menu e o script que o liga (celular)")
    void telasTrazemOBotaoDoMenu() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        for (String tela : TELAS) {
            String html = abrir(tela, sessao);

            assertTrue(html.contains("id=\"mobileToggle\""), "sem botão do menu em /" + tela);
            assertTrue(html.contains("id=\"appSidebar\""), "sem menu lateral em /" + tela);
            assertTrue(html.contains("/js/appPages.js"), "sem appPages.js em /" + tela);
        }

        String painel = abrir("dashboard", sessao);
        assertTrue(painel.contains("id=\"mobileMenu\""), "painel sem botão do menu");
        assertTrue(painel.contains("id=\"sidebar\""), "painel sem menu lateral");
        assertTrue(painel.contains("id=\"sidebarOverlay\""), "painel sem sobreposição");
        assertTrue(painel.contains("/js/dashboard.js"), "painel sem dashboard.js");
    }

    @Test
    @DisplayName("Os scripts do menu são servidos (a política de segurança só aceita scripts do próprio sistema)")
    void scriptsDoMenuSaoServidos() throws Exception {
        for (String js : List.of("/js/appPages.js", "/js/dashboard.js")) {
            Request pedido = new Request.Builder().url(BASE_URL + js).build();
            try (Response r = semRedirecionar.newCall(pedido).execute()) {
                assertEquals(200, r.code(), js);
                assertTrue(r.body().string().contains("DOMContentLoaded"), js);
            }
        }
    }

    // ------------------------------------------------------ excluir com confirmação

    private long criarDisciplinaPelaApi(String token, String nome) throws Exception {
        String json = "{\"nome\":\"" + nome + "\",\"professor\":\"Prof. Teste\",\"cargaHoraria\":60,"
                + "\"totalAulas\":30,\"status\":\"EM_ANDAMENTO\",\"media\":7.5}";
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/api/disciplinas")
                .header("Authorization", "Bearer " + token)
                .post(RequestBody.create(json, MediaType.get("application/json")))
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(201, r.code());
            return Long.parseLong(primeiro(r.body().string(), "\"id\":(\\d+)"));
        }
    }

    private void criarTarefaPelaApi(String token, long disciplinaId, String titulo) throws Exception {
        String json = "{\"titulo\":\"" + titulo + "\",\"descricao\":\"d\",\"dataEntrega\":\"2030-01-10\","
                + "\"prioridade\":\"ALTA\",\"status\":\"PENDENTE\",\"disciplinaId\":" + disciplinaId + "}";
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/api/tarefas")
                .header("Authorization", "Bearer " + token)
                .post(RequestBody.create(json, MediaType.get("application/json")))
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(201, r.code());
        }
    }

    private int excluirDisciplinaPeloFormulario(String cookie, long id, String origem) throws Exception {
        Request.Builder pedido = new Request.Builder()
                .url(BASE_URL + "/disciplinas/" + id + "/excluir")
                .header("Origin", origem)
                .post(new FormBody.Builder().build());
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }
        try (Response r = semRedirecionar.newCall(pedido.build()).execute()) {
            return r.code();
        }
    }

    @Test
    @DisplayName("A tela de disciplinas mostra o botão de excluir, que pede confirmação com o nome da disciplina")
    void disciplinasTemBotaoDeExcluirComConfirmacao() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        long id = criarDisciplinaPelaApi(usuario.getToken(), "Redes de Computadores");
        String html = abrir("disciplinas", entrar(usuario));

        assertTrue(html.contains("/disciplinas/" + id + "/excluir"), "sem formulário de excluir");
        assertTrue(html.contains("data-confirmar=\"Excluir a disciplina “Redes de Computadores”?"),
                "sem a pergunta de confirmação com o nome");
        assertTrue(html.contains("/js/janelas.js"));
    }

    @Test
    @DisplayName("O nome da disciplina com aspas e tags não escapa do atributo (sem injeção de HTML)")
    void nomeComTagsNaoQuebraOAtributo() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        criarDisciplinaPelaApi(usuario.getToken(), "A\\\" onmouseover=\\\"alert(1)<b>x</b>");
        String html = abrir("disciplinas", entrar(usuario));

        assertTrue(!html.contains("onmouseover=\"alert(1)"), "o nome escapou do atributo");
        assertTrue(!html.contains("<b>x</b>"), "a tag do nome foi escrita como HTML");
    }

    @Test
    @DisplayName("Excluir a disciplina pelo formulário apaga só ela: as tarefas continuam, sem disciplina")
    void excluirDisciplinaMantemTarefas() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long id = criarDisciplinaPelaApi(usuario.getToken(), "Para excluir");
        criarTarefaPelaApi(usuario.getToken(), id, "Tarefa que fica");

        assertEquals(302, excluirDisciplinaPeloFormulario(sessao, id, BASE_URL));

        assertTrue(!abrir("disciplinas", sessao).contains("Para excluir"), "a disciplina deveria ter sumido");
        assertTrue(abrir("tarefas", sessao).contains("Tarefa que fica"), "a tarefa deveria continuar");
    }

    @Test
    @DisplayName("Ninguém exclui a disciplina de outra pessoa (404) nem sem login, nem de outro site")
    void excluirDisciplinaProtegido() throws Exception {
        UsuarioAutenticadoTestData ana = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData bia = fabrica.criarUsuarioAutenticado();
        long idDaAna = criarDisciplinaPelaApi(ana.getToken(), "Da Ana");

        assertEquals(404, excluirDisciplinaPeloFormulario(entrar(bia), idDaAna, BASE_URL));

        int semLogin = excluirDisciplinaPeloFormulario(null, idDaAna, BASE_URL);
        assertTrue(semLogin == 302 || semLogin == 401, "sem login: " + semLogin);

        String sessaoAna = entrar(ana);
        assertTrue(excluirDisciplinaPeloFormulario(sessaoAna, idDaAna, "https://site-malicioso.example") >= 400);

        assertTrue(abrir("disciplinas", sessaoAna).contains("Da Ana"), "a disciplina da Ana deveria continuar");
    }

    @Test
    @DisplayName("Tarefas, eventos, anotações e metas: o formulário de excluir também pede confirmação")
    void demaisTelasPedemConfirmacao() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String token = usuario.getToken();
        MediaType json = MediaType.get("application/json");

        String[][] itens = {
                {"/api/tarefas", "{\"titulo\":\"Item T\",\"descricao\":\"d\",\"dataEntrega\":\"2030-01-10\",\"prioridade\":\"ALTA\",\"status\":\"PENDENTE\"}"},
                {"/api/eventos", "{\"titulo\":\"Item E\",\"descricao\":\"d\",\"categoria\":\"PROVA\",\"dataEvento\":\"2030-01-10T10:00:00\"}"},
                {"/api/anotacoes", "{\"titulo\":\"Item A\",\"conteudo\":\"texto\"}"}
        };
        for (String[] item : itens) {
            Request pedido = new Request.Builder()
                    .url(BASE_URL + item[0])
                    .header("Authorization", "Bearer " + token)
                    .post(RequestBody.create(item[1], json))
                    .build();
            try (Response r = semRedirecionar.newCall(pedido).execute()) {
                assertEquals(201, r.code(), item[0]);
            }
        }

        String sessao = entrar(usuario);
        assertEquals(302, enviarEdicao("/metas/quantidade", sessao, BASE_URL,
                "titulo", "Item M", "unidade", "páginas", "alvo", "100", "prazo", "", "disciplinaId", ""));
        String[][] esperado = {
                {"tarefas", "Excluir a tarefa “Item T”?"},
                {"planejamento?semana=2030-01-07&dia=2030-01-10", "Excluir o evento “Item E”?"},
                {"anotacoes", "Excluir a anotação “Item A”?"},
                {"metas", "Excluir a meta “Item M”?"}
        };
        for (String[] e : esperado) {
            String html = abrir(e[0], sessao);
            assertTrue(html.contains("data-confirmar=\"" + e[1]), "sem confirmação em /" + e[0]);
            assertTrue(html.contains("/js/janelas.js"), "sem janelas.js em /" + e[0]);
        }
    }

    // ------------------------------------------- concluir tarefa e lançar faltas

    private long criarTarefaSimples(String token, String titulo) throws Exception {
        String json = "{\"titulo\":\"" + titulo + "\",\"descricao\":\"d\",\"dataEntrega\":\"2030-01-10\","
                + "\"prioridade\":\"ALTA\",\"status\":\"PENDENTE\"}";
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/api/tarefas")
                .header("Authorization", "Bearer " + token)
                .post(RequestBody.create(json, MediaType.get("application/json")))
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(201, r.code());
            return Long.parseLong(primeiro(r.body().string(), "\"id\":(\\d+)"));
        }
    }

    private String statusDaTarefaNaApi(String token, long id) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/api/tarefas/" + id)
                .header("Authorization", "Bearer " + token)
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            return primeiro(r.body().string(), "\"status\":\"(\\w+)\"");
        }
    }

    private int postarFormulario(String caminho, String cookie, String origem, String campo, String valor) throws Exception {
        FormBody.Builder corpo = new FormBody.Builder();
        if (campo != null) {
            corpo.add(campo, valor);
        }
        Request.Builder pedido = new Request.Builder()
                .url(BASE_URL + caminho)
                .header("Origin", origem)
                .post(corpo.build());
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }
        try (Response r = semRedirecionar.newCall(pedido.build()).execute()) {
            return r.code();
        }
    }

    private int faltasDaDisciplinaNaApi(String token, long id) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/api/disciplinas/" + id)
                .header("Authorization", "Bearer " + token)
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            return Integer.parseInt(primeiro(r.body().string(), "\"faltas\":(\\d+)"));
        }
    }

    @Test
    @DisplayName("Concluir e reabrir a tarefa pelo botão da tela: o status muda e volta")
    void concluirEReabrirTarefa() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long id = criarTarefaSimples(usuario.getToken(), "Para concluir");

        assertEquals(302, postarFormulario("/tarefas/" + id + "/status", sessao, BASE_URL, "status", "CONCLUIDA"));
        assertEquals("CONCLUIDA", statusDaTarefaNaApi(usuario.getToken(), id));

        assertEquals(302, postarFormulario("/tarefas/" + id + "/status", sessao, BASE_URL, "status", "PENDENTE"));
        assertEquals("PENDENTE", statusDaTarefaNaApi(usuario.getToken(), id));
    }

    @Test
    @DisplayName("A tela de tarefas oferece Concluir para a pendente e Reabrir para a concluída")
    void telaOfereceConcluirOuReabrir() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long id = criarTarefaSimples(usuario.getToken(), "Botao da tarefa");

        String pendente = abrir("tarefas", sessao);
        assertTrue(pendente.contains("/tarefas/" + id + "/status"));
        assertTrue(pendente.contains("title=\"Concluir tarefa\""));
        assertTrue(Pattern.compile("<input[^>]*name=\"status\"[^>]*value=\"CONCLUIDA\"", Pattern.DOTALL).matcher(pendente).find());

        postarFormulario("/tarefas/" + id + "/status", sessao, BASE_URL, "status", "CONCLUIDA");

        String concluida = abrir("tarefas", sessao);
        assertTrue(concluida.contains("title=\"Reabrir tarefa\""));
        assertTrue(Pattern.compile("<input[^>]*name=\"status\"[^>]*value=\"PENDENTE\"", Pattern.DOTALL).matcher(concluida).find());
    }

    @Test
    @DisplayName("Status inventado ou ATRASADA na troca é recusado (400) e o status continua")
    void alterarStatusRecusaValorRuim() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long id = criarTarefaSimples(usuario.getToken(), "Status protegido");

        for (String ruim : List.of("FEITA", "ATRASADA", "")) {
            assertEquals(400, postarFormulario("/tarefas/" + id + "/status", sessao, BASE_URL, "status", ruim), ruim);
        }

        assertEquals("PENDENTE", statusDaTarefaNaApi(usuario.getToken(), id));
    }

    @Test
    @DisplayName("Ninguém conclui a tarefa de outra pessoa (404), sem login nem por pedido de outro site")
    void alterarStatusProtegido() throws Exception {
        UsuarioAutenticadoTestData ana = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData bia = fabrica.criarUsuarioAutenticado();
        long idDaAna = criarTarefaSimples(ana.getToken(), "Tarefa da Ana");

        assertEquals(404, postarFormulario("/tarefas/" + idDaAna + "/status", entrar(bia), BASE_URL, "status", "CONCLUIDA"));

        int semLogin = postarFormulario("/tarefas/" + idDaAna + "/status", null, BASE_URL, "status", "CONCLUIDA");
        assertTrue(semLogin == 302 || semLogin == 401, "sem login: " + semLogin);

        assertTrue(postarFormulario("/tarefas/" + idDaAna + "/status", entrar(ana),
                "https://site-malicioso.example", "status", "CONCLUIDA") >= 400);

        assertEquals("PENDENTE", statusDaTarefaNaApi(ana.getToken(), idDaAna));
    }

    @Test
    @DisplayName("Lançar e tirar falta pelos botões soma e subtrai 1; sem limite informado, a tela mostra só as faltas")
    void lancarETirarFalta() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long id = criarDisciplinaPelaApi(usuario.getToken(), "Com faltas");

        assertEquals(302, postarFormulario("/disciplinas/" + id + "/faltas", sessao, BASE_URL, "acao", "mais"));
        assertEquals(302, postarFormulario("/disciplinas/" + id + "/faltas", sessao, BASE_URL, "acao", "mais"));
        assertEquals(2, faltasDaDisciplinaNaApi(usuario.getToken(), id));

        assertEquals(302, postarFormulario("/disciplinas/" + id + "/faltas", sessao, BASE_URL, "acao", "menos"));
        assertEquals(1, faltasDaDisciplinaNaApi(usuario.getToken(), id));

        String html = abrir("disciplinas", sessao);
        assertFalse(html.contains("de 30"), "sem limite informado, o total de aulas não deve aparecer como limite");
        assertTrue(html.contains("Informe as faltas permitidas em Editar"), "faltou o convite para informar o limite");
        assertTrue(html.contains("/disciplinas/" + id + "/faltas"));
    }

    @Test
    @DisplayName("Faltas permitidas: a pessoa informa o limite, a tela acompanha e passar do limite só avisa")
    void faltasPermitidasNaTela() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long id = criarDisciplinaPelaApi(usuario.getToken(), "Com limite");
        String rota = "/disciplinas/" + id + "/editar";

        String[] base = {"nome", "Com limite", "professor", "Prof. Teste", "cargaHoraria", "60", "totalAulas", "30",
                "status", "EM_ANDAMENTO", "media", "7.5"};

        // informa o limite de 3
        assertEquals(302, enviarEdicao(rota, sessao, BASE_URL, com(base, "faltasPermitidas", "3")));
        assertTrue(lerPelaApi(usuario.getToken(), "/api/disciplinas/" + id).contains("\"faltasPermitidas\":3"));

        String tela = abrir("disciplinas", sessao);
        assertTrue(tela.contains("de 3 permitidas") && tela.contains("restam 3"), "faltou o acompanhamento");
        assertTrue(tela.contains("data-campo-faltas-permitidas=\"3\""), "a janela de edição não traz o limite");

        // 2 faltas: resta 1; 3: no limite; 4: passou do limite (não bloqueia)
        for (String esperado : new String[]{"restam 1", "no limite", "passou do limite"}) {
            assertEquals(302, postarFormulario("/disciplinas/" + id + "/faltas", sessao, BASE_URL, "acao", "mais"));
            if (esperado.equals("restam 1")) {
                assertEquals(302, postarFormulario("/disciplinas/" + id + "/faltas", sessao, BASE_URL, "acao", "mais"));
                esperado = "resta 1";
            }
            assertTrue(abrir("disciplinas", sessao).contains(esperado), "faltou '" + esperado + "'");
        }
        assertEquals(4, faltasDaDisciplinaNaApi(usuario.getToken(), id), "passar do limite não pode ser bloqueado");
        assertTrue(lerPelaApi(usuario.getToken(), "/api/disciplinas/" + id).contains("\"faltasPermitidas\":3"),
                "lançar falta apagou o limite");

        // limite maior que o total de aulas é recusado com aviso, e o limite anterior continua
        assertEquals(302, enviarEdicao(rota, sessao, BASE_URL, com(base, "faltasPermitidas", "31")));
        assertTrue(abrir("disciplinas", sessao).contains("Faltas permitidas não pode ser maior que o total de aulas."));
        assertTrue(lerPelaApi(usuario.getToken(), "/api/disciplinas/" + id).contains("\"faltasPermitidas\":3"));

        // campo vazio remove o limite
        assertEquals(302, enviarEdicao(rota, sessao, BASE_URL, com(base, "faltasPermitidas", "")));
        assertFalse(lerPelaApi(usuario.getToken(), "/api/disciplinas/" + id).contains("\"faltasPermitidas\":3"));
        assertFalse(abrir("disciplinas", sessao).contains("permitidas</small>"), "ainda mostra o limite");
    }

    private static String[] com(String[] base, String campo, String valor) {
        String[] novo = java.util.Arrays.copyOf(base, base.length + 2);
        novo[base.length] = campo;
        novo[base.length + 1] = valor;
        return novo;
    }

    @Test
    @DisplayName("Tirar falta com zero faltas é recusado com aviso na tela, e as faltas continuam em zero")
    void naoTiraAbaixoDeZeroNaTela() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long id = criarDisciplinaPelaApi(usuario.getToken(), "Sem faltas");

        assertEquals(302, postarFormulario("/disciplinas/" + id + "/faltas", sessao, BASE_URL, "acao", "menos"));
        assertEquals(0, faltasDaDisciplinaNaApi(usuario.getToken(), id));

        String html = abrir("disciplinas", sessao);
        assertTrue(html.contains("As faltas não podem ficar abaixo de zero."), "faltou o aviso na tela");
        assertTrue(!abrir("disciplinas", sessao).contains("As faltas não podem ficar abaixo de zero."),
                "o aviso deve aparecer uma vez só");
    }

    @Test
    @DisplayName("Ação inválida nas faltas é 400; faltas de outra pessoa, sem login ou de outro site são protegidas")
    void faltasProtegidas() throws Exception {
        UsuarioAutenticadoTestData ana = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData bia = fabrica.criarUsuarioAutenticado();
        long idDaAna = criarDisciplinaPelaApi(ana.getToken(), "Faltas da Ana");
        String sessaoAna = entrar(ana);

        assertEquals(400, postarFormulario("/disciplinas/" + idDaAna + "/faltas", sessaoAna, BASE_URL, "acao", "muito"));
        assertEquals(400, postarFormulario("/disciplinas/" + idDaAna + "/faltas", sessaoAna, BASE_URL, null, null));

        assertEquals(404, postarFormulario("/disciplinas/" + idDaAna + "/faltas", entrar(bia), BASE_URL, "acao", "mais"));

        int semLogin = postarFormulario("/disciplinas/" + idDaAna + "/faltas", null, BASE_URL, "acao", "mais");
        assertTrue(semLogin == 302 || semLogin == 401, "sem login: " + semLogin);

        assertTrue(postarFormulario("/disciplinas/" + idDaAna + "/faltas", sessaoAna,
                "https://site-malicioso.example", "acao", "mais") >= 400);

        assertEquals(0, faltasDaDisciplinaNaApi(ana.getToken(), idDaAna));
    }

    // ------------------------------------------------------ editar tarefa (janela)

    private int editarTarefaPeloFormulario(String cookie, long id, String origem, String titulo) throws Exception {
        FormBody.Builder corpo = new FormBody.Builder()
                .add("titulo", titulo)
                .add("descricao", "Descrição nova")
                .add("dataEntrega", "2031-05-20")
                .add("prioridade", "BAIXA")
                .add("status", "EM_ANDAMENTO")
                .add("disciplinaId", "");
        Request.Builder pedido = new Request.Builder()
                .url(BASE_URL + "/tarefas/" + id + "/editar")
                .header("Origin", origem)
                .post(corpo.build());
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }
        try (Response r = semRedirecionar.newCall(pedido.build()).execute()) {
            return r.code();
        }
    }

    private String jsonDaTarefa(String token, long id) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/api/tarefas/" + id)
                .header("Authorization", "Bearer " + token)
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            return r.body().string();
        }
    }

    @Test
    @DisplayName("Editar tarefa pela janela troca todos os campos e mostra o aviso de sucesso uma vez")
    void editarTarefaTrocaOsCampos() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long id = criarTarefaSimples(usuario.getToken(), "Titulo antigo");

        assertEquals(302, editarTarefaPeloFormulario(sessao, id, BASE_URL, "Titulo novo"));

        String json = jsonDaTarefa(usuario.getToken(), id);
        assertTrue(json.contains("\"titulo\":\"Titulo novo\""), json);
        assertTrue(json.contains("Descrição nova"), json);
        assertTrue(json.contains("2031-05-20"), json);
        assertTrue(json.contains("\"prioridade\":\"BAIXA\""), json);
        assertTrue(json.contains("\"status\":\"EM_ANDAMENTO\""), json);

        assertTrue(abrir("tarefas", sessao).contains("Tarefa atualizada com sucesso."));
        assertTrue(!abrir("tarefas", sessao).contains("Tarefa atualizada com sucesso."), "o aviso aparece uma vez só");
    }

    @Test
    @DisplayName("Título vazio na edição é recusado com aviso de erro na tela, e a tarefa continua como estava")
    void editarComDadoInvalidoMantemATarefa() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long id = criarTarefaSimples(usuario.getToken(), "Titulo intacto");

        assertEquals(302, editarTarefaPeloFormulario(sessao, id, BASE_URL, ""));

        assertTrue(jsonDaTarefa(usuario.getToken(), id).contains("\"titulo\":\"Titulo intacto\""));
        assertTrue(abrir("tarefas", sessao).contains("mensagem-erro"), "faltou o aviso de erro na tela");
    }

    @Test
    @DisplayName("Ninguém edita a tarefa de outra pessoa (404), sem login nem por pedido de outro site")
    void editarTarefaProtegido() throws Exception {
        UsuarioAutenticadoTestData ana = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData bia = fabrica.criarUsuarioAutenticado();
        long idDaAna = criarTarefaSimples(ana.getToken(), "Da Ana");

        assertEquals(404, editarTarefaPeloFormulario(entrar(bia), idDaAna, BASE_URL, "Invadida"));

        int semLogin = editarTarefaPeloFormulario(null, idDaAna, BASE_URL, "Invadida");
        assertTrue(semLogin == 302 || semLogin == 401, "sem login: " + semLogin);

        assertTrue(editarTarefaPeloFormulario(entrar(ana), idDaAna, "https://site-malicioso.example", "Invadida") >= 400);

        assertTrue(jsonDaTarefa(ana.getToken(), idDaAna).contains("\"titulo\":\"Da Ana\""));
    }

    @Test
    @DisplayName("O botão Editar traz os dados da tarefa, e título com aspas e tags não escapa do atributo")
    void botaoEditarTrazOsDadosComEscape() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        long id = criarTarefaSimples(usuario.getToken(), "Ver\\\" onfocus=\\\"alert(1)<b>x</b>");
        String html = abrir("tarefas", entrar(usuario));

        assertTrue(html.contains("data-editar=\"janelaEditarTarefa\""));
        assertTrue(html.contains("/tarefas/" + id + "/editar"));
        assertTrue(html.contains("data-campo-data-entrega=\"2030-01-10\""));
        assertTrue(html.contains("data-campo-prioridade=\"ALTA\""));
        assertTrue(html.contains("id=\"janelaEditarTarefa\""));
        assertTrue(!html.contains("onfocus=\"alert(1)"), "o título escapou do atributo");
        assertTrue(!html.contains("<b>x</b>"), "a tag do título foi escrita como HTML");
    }

    // ------------------------------------- editar disciplina, meta, evento e anotação

    private long criarPelaApi(String token, String caminho, String json) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + caminho)
                .header("Authorization", "Bearer " + token)
                .post(RequestBody.create(json, MediaType.get("application/json")))
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(201, r.code(), caminho);
            return Long.parseLong(primeiro(r.body().string(), "\"id\":(\\d+)"));
        }
    }

    private String lerPelaApi(String token, String caminho) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + caminho)
                .header("Authorization", "Bearer " + token)
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            return r.body().string();
        }
    }

    private int enviarEdicao(String rota, String cookie, String origem, String... camposEValores) throws Exception {
        FormBody.Builder corpo = new FormBody.Builder();
        for (int i = 0; i < camposEValores.length; i += 2) {
            corpo.add(camposEValores[i], camposEValores[i + 1]);
        }
        Request.Builder pedido = new Request.Builder()
                .url(BASE_URL + rota)
                .header("Origin", origem)
                .post(corpo.build());
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }
        try (Response r = semRedirecionar.newCall(pedido.build()).execute()) {
            return r.code();
        }
    }

    /**
     * Roda o roteiro de uma edição: o dono edita e a API mostra os campos novos; um dado inválido
     * não altera nada e avisa na tela; outra pessoa recebe 404 e o item não muda.
     */
    private void roteiroDeEdicao(String telaDeFora, String apiBase, String jsonCriar, String[] camposNovos,
                                 String[] trechosEsperados, String[] camposInvalidos, String trechoOriginal) throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData outra = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(dono);
        long id = criarPelaApi(dono.getToken(), apiBase, jsonCriar);
        String rota = "/" + telaDeFora + "/" + id + "/editar";

        // 404 para quem não é dono, sem mudar nada
        assertEquals(404, enviarEdicao(rota, entrar(outra), BASE_URL, camposNovos));
        assertTrue(lerPelaApi(dono.getToken(), apiBase + "/" + id).contains(trechoOriginal), "mudou pela mão de outra pessoa");

        // dado inválido: avisa na tela e não altera
        assertEquals(302, enviarEdicao(rota, sessao, BASE_URL, camposInvalidos));
        assertTrue(lerPelaApi(dono.getToken(), apiBase + "/" + id).contains(trechoOriginal), "inválido alterou o item");
        assertTrue(abrir(telaDeFora, sessao).contains("mensagem-erro"), "faltou o aviso de erro");

        // edição válida
        assertEquals(302, enviarEdicao(rota, sessao, BASE_URL, camposNovos));
        String json = lerPelaApi(dono.getToken(), apiBase + "/" + id);
        for (String trecho : trechosEsperados) {
            assertTrue(json.contains(trecho), "faltou " + trecho + " em " + json);
        }
        assertTrue(abrir(telaDeFora, sessao).contains("atualizad") || abrir(telaDeFora, sessao).contains("salva"),
                "faltou o aviso de sucesso");
    }

    @Test
    @DisplayName("Editar disciplina pela janela")
    void editarDisciplina() throws Exception {
        roteiroDeEdicao("disciplinas", "/api/disciplinas",
                "{\"nome\":\"Original\",\"professor\":\"Prof. A\",\"cargaHoraria\":60,\"totalAulas\":30,\"status\":\"EM_ANDAMENTO\",\"media\":5.0}",
                new String[]{"nome", "Nome novo", "professor", "Prof. B", "cargaHoraria", "80", "totalAulas", "40", "status", "CONCLUIDA", "media", "9.5"},
                new String[]{"\"nome\":\"Nome novo\"", "Prof. B", "\"cargaHoraria\":80", "\"totalAulas\":40", "CONCLUIDA", "9.5"},
                new String[]{"nome", "", "professor", "x", "cargaHoraria", "80", "totalAulas", "40", "status", "CONCLUIDA", "media", "9.5"},
                "\"nome\":\"Original\"");
    }

    @Test
    @DisplayName("Metas de tempo pela janela: criar, repetir é recusado, editar, outra pessoa recebe 404, excluir")
    void metasDeTempo() throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData outra = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(dono);

        assertEquals(302, enviarEdicao("/metas/tempo", sessao, BASE_URL, "disciplinaId", "", "horas", "10"));
        String tela = abrir("metas", sessao);
        assertTrue(tela.contains("Geral (todo o estudo)") && tela.contains("0min") && tela.contains("10h"), "a meta não apareceu");
        assertTrue(tela.contains("faltam 10h"));

        // uma só meta geral
        enviarEdicao("/metas/tempo", sessao, BASE_URL, "disciplinaId", "", "horas", "5");
        assertTrue(abrir("metas", sessao).contains("Você já tem uma meta geral."));

        // horas fora do limite e texto no lugar de número viram aviso, não erro 500
        assertEquals(302, enviarEdicao("/metas/tempo", sessao, BASE_URL, "disciplinaId", "", "horas", "0.25"));
        assertTrue(abrir("metas", sessao).contains("30 minutos a 168 horas"));
        assertEquals(302, enviarEdicao("/metas/tempo", sessao, BASE_URL, "disciplinaId", "", "horas", "dez"));
        assertTrue(abrir("metas", sessao).contains("Horas por semana inválidas."));

        long id = idDaMetaDeTempo(abrir("metas", sessao));
        String rota = "/metas/tempo/" + id + "/editar";

        assertEquals(404, enviarEdicao(rota, entrar(outra), BASE_URL, "disciplinaId", "", "horas", "1"));
        assertEquals(302, enviarEdicao(rota, sessao, BASE_URL, "disciplinaId", "", "horas", "4,5"));
        tela = abrir("metas", sessao);
        assertTrue(tela.contains("4h 30min") && tela.contains("data-campo-horas=\"4.5\""), "não editou");

        assertEquals(404, enviarEdicao("/metas/tempo/" + id + "/excluir", entrar(outra), BASE_URL));
        assertEquals(302, enviarEdicao("/metas/tempo/" + id + "/excluir", sessao, BASE_URL));
        assertTrue(abrir("metas", sessao).contains("Nenhuma meta de tempo ainda."));
    }

    @Test
    @DisplayName("Metas de quantidade: criar sem prazo nem disciplina, somar com +/− e campo, editar, validar, outra pessoa recebe 404, excluir")
    void metasDeQuantidade() throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData outra = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(dono);

        assertEquals(302, enviarEdicao("/metas/quantidade", sessao, BASE_URL, "titulo", "Ler o livro",
                "unidade", "páginas", "alvo", "100", "prazo", "", "disciplinaId", ""));
        String tela = abrir("metas", sessao);
        assertTrue(tela.contains("Ler o livro") && tela.contains("0 de 100 páginas") && tela.contains("faltam 100"),
                "a meta não apareceu");

        long id = idDaMetaDeQuantidade(tela);
        String somar = "/metas/quantidade/" + id + "/somar";

        // a tela tem os três jeitos de somar: botão −, botão + e o campo, todos apontando para a rota certa
        assertEquals(3, tela.split(Pattern.quote("action=\"" + somar + "\""), -1).length - 1,
                "esperava −, + e o campo de somar na tela");
        assertTrue(tela.contains("name=\"valor\" value=\"-1\"") && tela.contains("name=\"valor\" value=\"1\""),
                "faltam os botões de tirar 1 e somar 1");

        postarFormulario(somar, sessao, BASE_URL, "valor", "+20");
        postarFormulario(somar, sessao, BASE_URL, "valor", "1");
        assertTrue(abrir("metas", sessao).contains("21 de 100 páginas"), "não somou +20 e +1");

        postarFormulario(somar, sessao, BASE_URL, "valor", "-5");
        tela = abrir("metas", sessao);
        assertTrue(tela.contains("16 de 100 páginas"), "não tirou 5");

        postarFormulario(somar, sessao, BASE_URL, "valor", "-999");
        assertTrue(abrir("metas", sessao).contains("0 de 100 páginas"), "o feito não pode ficar negativo");

        postarFormulario(somar, sessao, BASE_URL, "valor", "vinte");
        assertTrue(abrir("metas", sessao).contains("Informe um número inteiro"));
        postarFormulario(somar, sessao, BASE_URL, "valor", "0");
        assertTrue(abrir("metas", sessao).contains("Informe um número diferente de zero"));

        assertEquals(302, enviarEdicao("/metas/quantidade", sessao, BASE_URL, "titulo", "  ",
                "unidade", "páginas", "alvo", "10", "prazo", "", "disciplinaId", ""));
        assertTrue(abrir("metas", sessao).contains("Informe o que você quer fazer"));
        enviarEdicao("/metas/quantidade", sessao, BASE_URL, "titulo", "X", "unidade", "p", "alvo", "0",
                "prazo", "", "disciplinaId", "");
        assertTrue(abrir("metas", sessao).contains("A quantidade da meta deve ser de 1 a"));
        enviarEdicao("/metas/quantidade", sessao, BASE_URL, "titulo", "X", "unidade", "p", "alvo", "10",
                "prazo", "ontem", "disciplinaId", "");
        assertTrue(abrir("metas", sessao).contains("Prazo inválido."));

        String rota = "/metas/quantidade/" + id + "/editar";
        assertEquals(404, postarFormulario(somar, entrar(outra), BASE_URL, "valor", "1"));
        assertEquals(404, enviarEdicao(rota, entrar(outra), BASE_URL, "titulo", "Meta roubada",
                "unidade", "p", "alvo", "5", "prazo", "", "disciplinaId", ""));

        assertEquals(302, enviarEdicao(rota, sessao, BASE_URL, "titulo", "Ler o livro todo",
                "unidade", "páginas", "alvo", "50", "prazo", "2030-05-20", "disciplinaId", ""));
        tela = abrir("metas", sessao);
        assertTrue(tela.contains("Ler o livro todo") && tela.contains("20/05/2030")
                && tela.contains("data-campo-alvo=\"50\""), "não editou");

        postarFormulario(somar, sessao, BASE_URL, "valor", "50");
        tela = abrir("metas", sessao);
        assertTrue(tela.contains("meta cumprida") && tela.contains("50 de 50 páginas"), "não marcou como cumprida");

        assertEquals(404, enviarEdicao("/metas/quantidade/" + id + "/excluir", entrar(outra), BASE_URL));
        assertEquals(302, enviarEdicao("/metas/quantidade/" + id + "/excluir", sessao, BASE_URL));
        assertTrue(abrir("metas", sessao).contains("Nenhuma meta de quantidade ainda."));
    }

    @Test
    @DisplayName("Progresso: o desempenho por disciplina vem em barras com link para a tela da disciplina, sem repetir a tabela de Disciplinas")
    void progressoComDisciplinasEmBarras() throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(pessoa);

        long id = criarDisciplinaPelaApi(pessoa.getToken(), "Calculo Barrado");

        String tela = abrir("progresso", sessao);

        assertTrue(tela.contains("Calculo Barrado") && tela.contains("href=\"/disciplinas/" + id + "\""),
                "a disciplina não aparece com link para a tela dela");
        assertTrue(tela.contains("width:75%"), "a barra da média (7,5) deveria ter 75%");
        assertTrue(!tela.contains("<table"), "a tabela de disciplinas voltou para o Progresso");
        assertTrue(abrir("disciplinas", sessao).contains("<table"), "a tabela de Disciplinas sumiu");
    }

    /** Daqui a 10 minutos, sem passar para o dia seguinte quando o teste roda perto da meia-noite. */
    private static String daquiAPoucoAindaHoje() {
        var agora = Agora.agora().withSecond(0).withNano(0);
        var depois = agora.plusMinutes(10);
        var ultimoMinuto = agora.withHour(23).withMinute(59);
        return (depois.isAfter(ultimoMinuto) ? ultimoMinuto : depois).toString();
    }

    @Test
    @DisplayName("Painel e listas: categoria por extenso, nada de 'agenda', frase conforme as tarefas e nota com vírgula")
    void textosEFormatosDoPainel() throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(pessoa);

        String vazio = abrir("dashboard", sessao);
        assertTrue(vazio.contains("Nenhuma tarefa ainda.") && !vazio.contains("ritmo está começando"),
                "conta vazia não pode ouvir que está começando bem");
        assertTrue(!vazio.contains("agenda") && !vazio.contains("Agenda") && !vazio.contains("AGENDA"),
                "o painel ainda fala em agenda");

        long disciplina = criarDisciplinaPelaApi(pessoa.getToken(), "Calculo Virgula");
        criarTarefaPelaApi(pessoa.getToken(), disciplina, "Tarefa em aberto");
        enviarEdicao("/eventos", sessao, BASE_URL, "titulo", "Seminario de teste", "categoria", "SEMINARIO",
                "dataEvento", daquiAPoucoAindaHoje(),
                "descricao", "", "disciplinaId", "");

        String painel = abrir("dashboard", sessao);
        assertTrue(painel.contains("Nenhuma tarefa concluída ainda."), "frase errada com tarefa em aberto");
        assertTrue(painel.contains("Seminário") && !painel.contains("SEMINARIO"),
                "a categoria apareceu em código no painel");

        criarTarefaPelaApi(pessoa.getToken(), disciplina, "Outra tarefa");
        String id = primeiro(abrir("tarefas", sessao), "/tarefas/(\\d+)/status");
        postarFormulario("/tarefas/" + id + "/status", sessao, BASE_URL, "status", "CONCLUIDA");
        assertTrue(abrir("dashboard", sessao).contains("1 de 2 concluídas."),
                "a conta de concluídas do painel está errada");

        for (String tela : List.of("disciplinas", "progresso", "disciplinas/" + disciplina)) {
            String html = abrir(tela, sessao);
            assertTrue(html.contains("7,5"), "a nota não saiu com vírgula em " + tela);
        }
    }

    @Test
    @DisplayName("Tela da disciplina: criar tarefa e anotação ali e marcar falta voltam para ela; endereço estranho não desvia")
    void atalhosNaTelaDaDisciplina() throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(pessoa);
        long id = criarDisciplinaPelaApi(pessoa.getToken(), "Calculo Atalho");
        String tela = "disciplinas/" + id;
        String voltar = String.valueOf(id);

        String html = abrir(tela, sessao);
        assertTrue(html.contains("id=\"janelaNovaTarefa\"") && html.contains("data-editar=\"janelaNovaTarefa\"")
                && html.contains("id=\"janelaNovaAnotacao\"") && html.contains("data-editar=\"janelaNovaAnotacao\"")
                && html.contains("aria-label=\"Marcar uma falta\""), "faltam os atalhos na tela");

        assertEquals(5, html.split(Pattern.quote("name=\"voltarDisciplina\" value=\"" + id + "\""), -1).length - 1,
                "algum formulário da tela não volta para a disciplina");
        assertEquals(3, html.split(Pattern.quote("name=\"disciplinaId\" value=\"" + id + "\""), -1).length - 1,
                "alguma janela não manda a disciplina");

        assertVoltaPara("/disciplinas/" + id, "/tarefas", sessao, "titulo", "Tarefa do atalho", "descricao", "",
                "dataEntrega", "2030-05-20", "prioridade", "MEDIA", "status", "PENDENTE",
                "disciplinaId", voltar, "voltarDisciplina", voltar);
        html = abrir(tela, sessao);
        assertTrue(html.contains("Tarefa do atalho") && html.contains("Tarefa cadastrada com sucesso."),
                "a tarefa não apareceu na disciplina");

        assertVoltaPara("/disciplinas/" + id, "/anotacoes", sessao, "titulo", "Nota do atalho",
                "conteudo", "texto", "disciplinaId", voltar, "voltarDisciplina", voltar);
        html = abrir(tela, sessao);
        assertTrue(html.contains("Nota do atalho") && html.contains("Anotação salva com sucesso."),
                "a anotação não apareceu na disciplina");

        assertVoltaPara("/disciplinas/" + id, "/disciplinas/" + id + "/faltas", sessao,
                "acao", "mais", "voltarDisciplina", voltar);
        assertTrue(abrir(tela, sessao).contains("<span data-faltas>1</span>"), "a falta não foi marcada");

        // erro volta para a mesma tela, com o aviso
        assertVoltaPara("/disciplinas/" + id, "/tarefas", sessao, "titulo", "", "descricao", "",
                "dataEntrega", "2030-05-20", "prioridade", "MEDIA", "status", "PENDENTE",
                "disciplinaId", voltar, "voltarDisciplina", voltar);
        assertTrue(abrir(tela, sessao).contains("mensagem-erro"), "o erro não apareceu na tela da disciplina");

        // só número vale: um endereço de fora é ignorado e a pessoa vai para a tela de sempre
        assertVoltaPara("/anotacoes", "/anotacoes", sessao, "titulo", "Outra", "conteudo", "x",
                "disciplinaId", "", "voltarDisciplina", "//exemplo.com");
        assertVoltaPara("/disciplinas", "/disciplinas/" + id + "/faltas", sessao, "acao", "menos");
    }

    @Test
    @DisplayName("Cartões de estudo: cria, edita, exclui e não deixa mexer nos cartões de outra pessoa")
    void cartoesDeEstudo() throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(pessoa);
        long disciplina = criarDisciplinaPelaApi(pessoa.getToken(), "Cartoes Estudo");
        String base = "/disciplinas/" + disciplina + "/cartoes";

        assertTrue(abrir("disciplinas/" + disciplina, sessao).contains("Abrir os cartões"));
        assertTrue(abrir("disciplinas/" + disciplina + "/cartoes", sessao).contains("Nenhum cartão ainda"));

        assertVoltaPara(base, base, sessao, "pergunta", "O que é uma chave estrangeira?", "resposta", "Aponta para outra tabela.");
        String html = abrir("disciplinas/" + disciplina + "/cartoes", sessao);
        assertTrue(html.contains("O que é uma chave estrangeira?") && html.contains("Aponta para outra tabela.")
                && html.contains("Cartão criado."), "o cartão não apareceu");

        assertVoltaPara(base, base, sessao, "pergunta", "  ", "resposta", "x");
        assertTrue(abrir("disciplinas/" + disciplina + "/cartoes", sessao).contains("Escreva a pergunta."));

        String cartao = primeiro(html, "/cartoes/(\\d+)/editar");
        assertVoltaPara(base, base + "/" + cartao + "/editar", sessao, "pergunta", "Nova pergunta", "resposta", "Nova resposta");
        assertTrue(abrir("disciplinas/" + disciplina + "/cartoes", sessao).contains("Nova pergunta"));

        String outra = entrar(fabrica.criarUsuarioAutenticado());
        try (Response r = postar(base + "/" + cartao + "/excluir", outra, BASE_URL, null)) {
            assertEquals(404, r.code());
        }
        assertTrue(abrir("disciplinas/" + disciplina + "/cartoes", sessao).contains("Nova pergunta"));

        assertVoltaPara(base, base + "/" + cartao + "/excluir", sessao);
        assertFalse(abrir("disciplinas/" + disciplina + "/cartoes", sessao).contains("Nova pergunta"));
    }

    @Test
    @DisplayName("Dashboard: \"O que estudar hoje\" aparece e sugere a disciplina com tarefa atrasada")
    void oQueEstudarHoje() throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(pessoa);
        assertFalse(abrir("dashboard", sessao).contains("O que estudar hoje"), "sem disciplina não há o que sugerir");

        long disciplina = criarDisciplinaPelaApi(pessoa.getToken(), "Sugestao Hoje");
        assertTrue(abrir("dashboard", sessao).contains("Nada urgente por agora"));

        try (Response r = postar("/tarefas", sessao, BASE_URL, null, "titulo", "Lista 1", "disciplinaId",
                String.valueOf(disciplina), "dataEntrega", java.time.LocalDate.now().plusDays(2).toString(),
                "prioridade", "MEDIA", "status", "PENDENTE")) {
            assertEquals(302, r.code());
        }
        assertTrue(abrir("dashboard", sessao).contains("Tarefa para entregar"));

        try (Response r = postar("/planejamento/atividades", sessao, BASE_URL, null, "titulo", "Revisar capitulo do plano",
                "disciplinaId", String.valueOf(disciplina), "dia", br.com.sistemaacademico.config.Agora.hoje().toString())) {
            assertEquals(302, r.code());
        }
        String comPlano = abrir("dashboard", sessao);
        assertTrue(comPlano.contains("Seu plano de hoje") && comPlano.contains("Revisar capitulo do plano"),
                "o que foi planejado para hoje deveria aparecer no quadro");
        assertTrue(comPlano.matches("(?s).*/planejamento/atividades/\\d+/concluir.*"), "faltou a bolinha que marca como feita");
    }

    @Test
    @DisplayName("Materiais: guarda, edita, exclui, recusa link perigoso e não deixa mexer nos de outra pessoa")
    void materiaisDaDisciplina() throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(pessoa);
        long disciplina = criarDisciplinaPelaApi(pessoa.getToken(), "Materiais Teste");
        String tela = "/disciplinas/" + disciplina;
        String base = tela + "/materiais";

        assertTrue(abrir("disciplinas/" + disciplina, sessao).contains("Guarde aqui os materiais"));

        assertVoltaPara(tela, base, sessao, "titulo", "Videoaula 1", "url", "youtu.be/abc");
        String html = abrir("disciplinas/" + disciplina, sessao);
        assertTrue(html.contains("Videoaula 1") && html.contains("https://youtu.be/abc"), "o link não apareceu");

        assertVoltaPara(tela, base, sessao, "titulo", "Ruim", "url", "javascript:alert(1)");
        String depois = abrir("disciplinas/" + disciplina, sessao);
        assertTrue(depois.contains("Cole um link válido"));
        assertFalse(depois.contains("javascript:alert"));

        String material = primeiro(html, "/materiais/(\\d+)/editar");
        assertVoltaPara(tela, base + "/" + material + "/editar", sessao, "titulo", "Videoaula revista", "url", "youtu.be/xyz");
        assertTrue(abrir("disciplinas/" + disciplina, sessao).contains("Videoaula revista"));

        String outra = entrar(fabrica.criarUsuarioAutenticado());
        try (Response r = postar(base + "/" + material + "/excluir", outra, BASE_URL, null)) {
            assertEquals(404, r.code());
        }

        assertVoltaPara(tela, base + "/" + material + "/excluir", sessao);
        assertFalse(abrir("disciplinas/" + disciplina, sessao).contains("Videoaula revista"));
    }

    @Test
    @DisplayName("Materiais: envia um PDF, abre só para quem é dono, recusa o que não é PDF e exclui")
    void materiaisEmPdf() throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(pessoa);
        long disciplina = criarDisciplinaPelaApi(pessoa.getToken(), "Pdf Teste");
        String base = "/disciplinas/" + disciplina + "/materiais";

        enviarArquivo(base + "/pdf", sessao, "Resumo.pdf", "%PDF-1.4 conteudo de teste".getBytes());
        String html = abrir("disciplinas/" + disciplina, sessao);
        assertTrue(html.contains("Resumo") && html.contains("PDF · 1 KB"), "o PDF não apareceu");

        enviarArquivo(base + "/pdf", sessao, "falso.pdf", "<script>".getBytes());
        assertTrue(abrir("disciplinas/" + disciplina, sessao).contains("Esse arquivo não é um PDF."));

        String arquivo = primeiro(html, "/materiais/(\\d+)/arquivo");
        Request pedido = new Request.Builder().url(BASE_URL + base + "/" + arquivo + "/arquivo")
                .header("Cookie", sessao).build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(200, r.code());
            assertTrue(r.header("Content-Type").startsWith("application/pdf"));
            assertEquals("%PDF-1.4 conteudo de teste", r.body().string());
        }

        String outra = entrar(fabrica.criarUsuarioAutenticado());
        Request intruso = new Request.Builder().url(BASE_URL + base + "/" + arquivo + "/arquivo")
                .header("Cookie", outra).build();
        try (Response r = semRedirecionar.newCall(intruso).execute()) {
            assertEquals(404, r.code());
        }

        assertVoltaPara("/disciplinas/" + disciplina, base + "/" + arquivo + "/excluir", sessao);
        assertFalse(abrir("disciplinas/" + disciplina, sessao).contains("PDF · 1 KB"));
    }

    private void enviarArquivo(String rota, String sessao, String nome, byte[] conteudo) throws Exception {
        okhttp3.RequestBody corpo = new okhttp3.MultipartBody.Builder()
                .setType(okhttp3.MultipartBody.FORM)
                .addFormDataPart("titulo", "")
                .addFormDataPart("arquivo", nome,
                        okhttp3.RequestBody.create(conteudo, okhttp3.MediaType.get("application/pdf")))
                .build();
        Request pedido = new Request.Builder().url(BASE_URL + rota)
                .header("Cookie", sessao).header("Origin", BASE_URL).post(corpo).build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(302, r.code(), rota);
        }
    }

    @Test
    @DisplayName("Instalar como aplicativo: manifesto e ícones abrem sem entrar, e as telas apontam para eles")
    void instalarComoAplicativo() throws Exception {
        assertTrue(abrir("login", "").contains("rel=\"manifest\""), "a tela de entrada não aponta o manifesto");

        assertTrue(abrir("", "").contains("id=\"instalarBotao\""), "a página inicial não oferece a instalação");

        String manifesto = abrir("manifest.webmanifest", "");
        assertTrue(manifesto.contains("\"standalone\""));

        for (String icone : new String[]{"icone-180", "icone-192", "icone-512", "icone-mascara-512"}) {
            Request pedido = new Request.Builder().url(BASE_URL + "/icones/" + icone + ".png").build();
            try (Response r = semRedirecionar.newCall(pedido).execute()) {
                assertEquals(200, r.code(), icone);
            }
        }

        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        assertTrue(abrir("configuracoes", sessao).contains("Instalar como aplicativo"));
    }

    @Test
    @DisplayName("Sair encerra o token na hora, pela tela e pela API, sem derrubar os outros aparelhos")
    void sairEncerraOToken() throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        Request perfil = new Request.Builder().url(BASE_URL + "/usuarios/perfil")
                .header("Authorization", "Bearer " + pessoa.getToken()).build();
        String sessao = entrar(pessoa);

        try (Response r = postar("/logout", sessao, BASE_URL, null)) {
            assertEquals(302, r.code());
        }
        try (Response r = semRedirecionar.newCall(perfil).execute()) {
            assertEquals(200, r.code(), "sair num aparelho não pode derrubar o outro");
        }

        Request sair = new Request.Builder().url(BASE_URL + "/api/logout")
                .header("Authorization", "Bearer " + pessoa.getToken())
                .post(okhttp3.RequestBody.create(new byte[0])).build();
        try (Response r = semRedirecionar.newCall(sair).execute()) {
            assertEquals(204, r.code());
        }
        try (Response r = semRedirecionar.newCall(perfil).execute()) {
            assertEquals(401, r.code(), "o token continuou valendo depois de sair");
        }
    }

    @Test
    @DisplayName("Valor que o sistema não espera recebe uma explicação, nunca \"Erro interno\"")
    void valorInvalidoNaoViraErroInterno() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);

        assertTrue(enviar(sessao, "/disciplinas", "nome=Teste&cargaHoraria=60&totalAulas=30&status=XYZ") < 500);
        assertTrue(enviar(sessao, "/tarefas", "titulo=Tarefa&dataEntrega=abc&prioridade=ALTA") < 500);
        assertEquals(400, enviar(sessao, "/anotacoes", "titulo=ab%00cd&conteudo=conteudo+bom"));
    }

    private int enviar(String cookie, String caminho, String formulario) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + caminho)
                .header("Cookie", cookie)
                .header("Origin", BASE_URL)
                .post(RequestBody.create(formulario, MediaType.get("application/x-www-form-urlencoded")))
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            return r.code();
        }
    }

    @Test
    @DisplayName("PDF: o pequeno é guardado e o grande demais volta com aviso, sem derrubar a conexão")
    void pdfGrandeVoltaComAviso() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        long disciplina = criarDisciplinaPelaApi(usuario.getToken(), "Com PDF");
        String sessao = entrar(usuario);

        enviarPdf(sessao, disciplina, "pequeno", 1_000);
        assertTrue(abrir("disciplinas/" + disciplina, sessao).contains("PDF guardado."));

        enviarPdf(sessao, disciplina, "grande", 9_000_000);
        String tela = abrir("disciplinas/" + disciplina, sessao);
        assertTrue(!tela.contains("PDF guardado.") && tela.contains("5 MB"), "faltou o aviso de PDF grande");
    }

    private void enviarPdf(String cookie, long disciplina, String titulo, int tamanho) throws Exception {
        byte[] conteudo = new byte[tamanho];
        System.arraycopy("%PDF-".getBytes(), 0, conteudo, 0, 5);
        RequestBody envio = new okhttp3.MultipartBody.Builder()
                .setType(okhttp3.MultipartBody.FORM)
                .addFormDataPart("titulo", titulo)
                .addFormDataPart("arquivo", titulo + ".pdf",
                        RequestBody.create(conteudo, MediaType.get("application/pdf")))
                .build();
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/disciplinas/" + disciplina + "/materiais/pdf")
                .header("Cookie", cookie)
                .header("Origin", BASE_URL)
                .post(envio)
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(302, r.code());
        }
    }

    @Test
    @DisplayName("Limite por conta: a disciplina número 301 é recusada com explicação")
    void limiteDeDisciplinasPorConta() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();

        for (int i = 0; i < 300; i++) {
            criarDisciplinaPelaApi(usuario.getToken(), "Disciplina " + i);
        }

        String json = "{\"nome\":\"Uma a mais\",\"professor\":\"Prof. Teste\",\"cargaHoraria\":60,"
                + "\"totalAulas\":30,\"status\":\"EM_ANDAMENTO\"}";
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/api/disciplinas")
                .header("Authorization", "Bearer " + usuario.getToken())
                .post(RequestBody.create(json, MediaType.get("application/json")))
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(400, r.code());
            assertTrue(r.body().string().contains("limite de 300 disciplinas"));
        }
    }

    @Test
    @DisplayName("Tarefas: a lista mostra as 50 primeiras, avisa quantas faltam e 'mostrar mais' abre o resto")
    void tarefasComMostrarMais() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        long disciplina = criarDisciplinaPelaApi(usuario.getToken(), "Muitas tarefas");
        for (int i = 1; i <= 55; i++) {
            criarTarefaPelaApi(usuario.getToken(), disciplina, "Tarefa numero " + i);
        }
        String cookie = entrar(usuario);

        String primeira = abrir("tarefas", cookie);
        assertTrue(primeira.contains("Mostrando 50 de 55."), "faltou o aviso de quantas aparecem");
        assertTrue(primeira.contains("limite=100"), "faltou o link de mostrar mais");
        assertEquals(50, primeira.split("data-label=\"Tarefa\"", -1).length - 1);

        String tudo = abrir("tarefas?limite=100", cookie);
        assertFalse(tudo.contains("Mostrando"), "com tudo aberto não deveria sobrar aviso");
        assertEquals(55, tudo.split("data-label=\"Tarefa\"", -1).length - 1);
    }

    @Test
    @DisplayName("Endereço que não existe: página do sistema no navegador, JSON para quem pede JSON")
    void enderecoErradoTemPaginaAmigavel() throws Exception {
        Request navegador = new Request.Builder().url(BASE_URL + "/nao-existe-mesmo")
                .header("Accept", "text/html").build();
        try (Response r = semRedirecionar.newCall(navegador).execute()) {
            String corpo = r.body().string();
            assertEquals(404, r.code());
            assertTrue(r.header("Content-Type").contains("text/html"));
            assertTrue(corpo.contains("Página não encontrada"), corpo);
            assertFalse(corpo.contains("nao-existe-mesmo"), "o endereço digitado foi repetido");
        }

        Request programa = new Request.Builder().url(BASE_URL + "/nao-existe-mesmo").build();
        try (Response r = semRedirecionar.newCall(programa).execute()) {
            assertEquals(404, r.code());
            assertTrue(r.header("Content-Type").contains("json"));
        }
    }

    @Test
    @DisplayName("Privacidade: a página é pública e há link para ela no início e no cadastro")
    void avisoDePrivacidade() throws Exception {
        for (String[] tela : new String[][]{{"privacidade", "LGPD"}, {"", "href=\"/privacidade\""},
                {"cadastro", "aviso de privacidade"}}) {
            Request pedido = new Request.Builder().url(BASE_URL + "/" + tela[0]).build();
            try (Response r = semRedirecionar.newCall(pedido).execute()) {
                assertEquals(200, r.code(), tela[0]);
                assertTrue(r.body().string().contains(tela[1]), tela[0] + " sem " + tela[1]);
            }
        }
    }

    @Test
    @DisplayName("Baixar meus dados: traz só o que é meu, sem a senha, e cobre todas as tabelas de dados")
    void baixarMeusDados() throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData outra = fabrica.criarUsuarioAutenticado();
        criarDisciplinaPelaApi(dono.getToken(), "Minha materia exportada");
        criarDisciplinaPelaApi(outra.getToken(), "Materia de outra pessoa");

        String arquivo = abrir("perfil/meus-dados", entrar(dono));

        assertTrue(arquivo.contains("Minha materia exportada"));
        assertFalse(arquivo.contains("Materia de outra pessoa"), "vazou dado de outra conta");
        assertFalse(arquivo.contains(outra.getEmail()), "vazou o e-mail de outra conta");
        assertFalse(arquivo.contains("$2a$") || arquivo.contains("\"senha\""), "a senha não pode ir no arquivo");

        // Tabela nova com dados de pessoas tem de entrar no arquivo (ou nesta lista, de propósito).
        String tabelas = consultar(
                "SELECT string_agg(table_name, ',') FROM information_schema.tables WHERE table_schema = 'public'"
                        + " AND table_name NOT IN ('flyway_schema_history', 'usuarios', 'push_assinaturas',"
                        + " 'push_envios', 'tokens_confirmacao_email', 'tokens_recuperacao_senha', 'tokens_revogados', 'tokens_troca_email')");
        for (String tabela : tabelas.split(",")) {
            assertTrue(arquivo.contains("\"" + tabela + "\": "), "faltou a tabela " + tabela + " no arquivo");
        }

        Request semLogin = new Request.Builder().url(BASE_URL + "/perfil/meus-dados").build();
        try (Response r = semRedirecionar.newCall(semLogin).execute()) {
            assertEquals(401, r.code(), "sem login não baixa nada");
        }
    }

    @Test
    @DisplayName("Excluir conta: senha errada não apaga; a certa apaga a conta e os dados, e o token antigo morre")
    void excluirConta() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        long disciplina = criarDisciplinaPelaApi(usuario.getToken(), "Vai sumir");
        criarTarefaPelaApi(usuario.getToken(), disciplina, "Vai junto");
        String cookie = entrar(usuario);

        assertTrue(excluirContaPeloFormulario(cookie, "senha-errada").startsWith("/perfil"));
        assertEquals(1, contarDaDisciplina(disciplina), "senha errada não pode apagar");

        assertTrue(excluirContaPeloFormulario(cookie, usuario.getSenha()).contains("/login"));
        assertEquals(0, contarDaDisciplina(disciplina), "os dados tinham de ser apagados");

        Request comTokenAntigo = new Request.Builder().url(BASE_URL + "/api/disciplinas")
                .header("Authorization", "Bearer " + usuario.getToken()).build();
        try (Response r = semRedirecionar.newCall(comTokenAntigo).execute()) {
            assertEquals(401, r.code());
        }
    }

    private String excluirContaPeloFormulario(String cookie, String senha) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/perfil/excluir")
                .header("Origin", BASE_URL)
                .header("Cookie", cookie)
                .post(new FormBody.Builder().add("senhaAtual", senha).build())
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(302, r.code());
            return r.header("Location");
        }
    }

    private int contarDaDisciplina(long id) throws Exception {
        return Integer.parseInt(consultar("SELECT count(*) FROM disciplinas WHERE id = " + id));
    }

    private static String consultar(String sql) throws Exception {
        try (var conexao = br.com.sistemaacademico.integration.support.AmbienteDeApi.conectarAoBanco();
             var comando = conexao.createStatement();
             var resultado = comando.executeQuery(sql)) {
            resultado.next();
            return resultado.getString(1);
        }
    }

    @Test
    @DisplayName("Semestres: encerrar tira as matérias do dia a dia e guarda no Histórico; reabrir traz de volta; só vê o dono")
    void semestres() throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData outra = fabrica.criarUsuarioAutenticado();
        criarDisciplinaPelaApi(dono.getToken(), "Materia velha");
        String cookie = entrar(dono);
        String cookieOutra = entrar(outra);

        assertTrue(abrir("disciplinas", cookie).contains("Materia velha"));
        assertEquals("/disciplinas/historico", postarSemestre(cookie, "semestre/encerrar", "nome=2026.1"));

        assertFalse(abrir("disciplinas", cookie).contains("Materia velha"), "saiu do dia a dia");
        assertFalse(abrir("grade", cookie).contains("Materia velha"));
        String historico = abrir("disciplinas/historico", cookie);
        assertTrue(historico.contains("2026.1") && historico.contains("Materia velha"));
        assertFalse(abrir("disciplinas/historico", cookieOutra).contains("Materia velha"), "histórico é só do dono");

        String idDoSemestre = primeiro(historico, "/disciplinas/semestre/(\\d+)/reabrir");
        assertEquals("/disciplinas/historico", postarSemestre(cookieOutra, "semestre/" + idDoSemestre + "/reabrir", ""),
                "outra pessoa não reabre o semestre alheio");
        assertFalse(abrir("disciplinas", cookieOutra).contains("Materia velha"));

        // Uma disciplina nova abre um semestre novo; com ele aberto, o antigo não reabre.
        criarDisciplinaPelaApi(dono.getToken(), "Materia nova");
        String lista = abrir("disciplinas", cookie);
        assertTrue(lista.contains("Materia nova") && !lista.contains("Materia velha"));
        assertEquals("/disciplinas/historico", postarSemestre(cookie, "semestre/" + idDoSemestre + "/reabrir", ""));
        assertTrue(abrir("disciplinas/historico", cookie).contains("Não deu para reabrir"));

        // Encerrando o atual, o antigo reabre e a matéria velha volta.
        postarSemestre(cookie, "semestre/encerrar", "nome=2026.2");
        assertEquals("/disciplinas", postarSemestre(cookie, "semestre/" + idDoSemestre + "/reabrir", ""));
        lista = abrir("disciplinas", cookie);
        assertTrue(lista.contains("Materia velha") && !lista.contains("Materia nova"));

        // Nome vazio não encerra.
        assertEquals("/disciplinas", postarSemestre(cookie, "semestre/encerrar", "nome=+++"));
        assertTrue(abrir("disciplinas", cookie).contains("Materia velha"));
    }

    /** POST de formulário; devolve para onde a resposta redirecionou. */
    private String postarSemestre(String cookie, String caminho, String corpo) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/disciplinas/" + caminho)
                .header("Origin", BASE_URL)
                .header("Cookie", cookie)
                .post(RequestBody.create(corpo, MediaType.get("application/x-www-form-urlencoded")))
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(302, r.code());
            return r.header("Location");
        }
    }

    @Test
    @DisplayName("Grade de aulas: junta as disciplinas, avisa horário repetido e não deixa mexer na grade de outra pessoa")
    void gradeDeAulas() throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(pessoa);
        long banco = criarDisciplinaPelaApi(pessoa.getToken(), "Banco Grade");
        long redes = criarDisciplinaPelaApi(pessoa.getToken(), "Redes Grade");

        assertVoltaPara("/grade", "/grade/aulas", sessao, "disciplinaId", String.valueOf(banco),
                "dia", "1", "inicio", "19:00", "fim", "20:40", "sala", "Sala 12");
        // mesmo dia e horário que se sobrepõe: recusa e diz com qual aula bate
        assertVoltaPara("/grade", "/grade/aulas", sessao, "disciplinaId", String.valueOf(redes),
                "dia", "1", "inicio", "20:00", "fim", "21:00", "sala", "");
        assertTrue(abrir("grade", sessao).contains("Esse horário bate com a aula de Banco Grade"),
                "o horário repetido deveria ser recusado");
        // começar quando a outra termina é permitido
        assertVoltaPara("/grade", "/grade/aulas", sessao, "disciplinaId", String.valueOf(redes),
                "dia", "1", "inicio", "20:40", "fim", "21:30", "sala", "");

        String html = abrir("grade", sessao);
        assertTrue(html.contains("Banco Grade") && html.contains("Redes Grade") && html.contains("19:00–20:40")
                && html.contains("Sala 12"), "as aulas não apareceram juntas na grade");
        assertFalse(html.contains("Há aulas no mesmo horário"));

        // editar uma aula sem mudar o horário não bate com ela mesma
        String aulaBanco = primeiro(html, "/grade/aulas/(\\d+)/editar");
        assertVoltaPara("/grade", "/grade/aulas/" + aulaBanco + "/editar", sessao, "disciplinaId", String.valueOf(banco),
                "dia", "1", "inicio", "19:00", "fim", "20:40", "sala", "Sala 99");
        assertTrue(abrir("grade", sessao).contains("Sala 99"));

        assertVoltaPara("/grade", "/grade/aulas", sessao, "disciplinaId", String.valueOf(banco),
                "dia", "2", "inicio", "10:00", "fim", "09:00");
        assertTrue(abrir("grade", sessao).contains("A aula precisa terminar depois de começar."));

        String aula = primeiro(html, "/grade/aulas/(\\d+)/excluir");
        String outra = entrar(fabrica.criarUsuarioAutenticado());
        assertFalse(abrir("grade", outra).contains("Banco Grade"), "a grade de uma pessoa apareceu para outra");
        try (Response r = postar("/grade/aulas/" + aula + "/excluir", outra, BASE_URL, null)) {
            assertEquals(404, r.code());
        }

        assertVoltaPara("/grade", "/grade/aulas/" + aula + "/excluir", sessao);
        assertFalse(abrir("grade", sessao).contains("19:00–20:40"), "a aula não foi excluída");
    }

    private void assertVoltaPara(String destino, String rota, String sessao, String... campos) throws Exception {
        try (Response r = postar(rota, sessao, BASE_URL, null, campos)) {
            assertEquals(302, r.code(), rota);
            String local = r.header("Location");
            assertTrue(local.equals(destino) || local.equals(BASE_URL + destino), rota + " foi para " + local);
        }
    }

    @Test
    @DisplayName("CPF: as telas de cadastro e inicial não pedem nem citam, e dá para cadastrar sem ele")
    void telasSemCpf() throws Exception {
        assertTrue(!textoDe("/cadastro", null).contains("CPF"), "o cadastro ainda fala em CPF");
        assertTrue(!textoDe("/", null).contains("CPF"), "a página inicial ainda fala em CPF");
        cadastrarPeloFormulario("sem.cpf." + System.nanoTime() + "@exemplo.com", null);
    }

    @Test
    @DisplayName("Pomodoro: a tela traz os atalhos e a pausa longa é gravada no banco de verdade (ou fica sem)")
    void pomodoroComPausaLonga() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        String tela = abrir("cronometro", sessao);

        assertTrue(tela.contains("data-foco=\"52\"") && tela.contains("name=\"pausaLonga\""),
                "faltam os atalhos ou o campo da pausa longa");

        enviarEdicao("/cronometro/iniciar", sessao, BASE_URL, "modo", "POMODORO", "foco", "25", "pausa", "5",
                "pausaLonga", "200", "disciplinaId", "");
        assertTrue(abrir("cronometro", sessao).contains("A pausa longa deve ser de 1 a 90"));

        enviarEdicao("/cronometro/iniciar", sessao, BASE_URL, "modo", "POMODORO", "foco", "25", "pausa", "5",
                "pausaLonga", "15", "disciplinaId", "");
        assertTrue(abrir("cronometro", sessao).contains("25 min de foco e 5 de pausa (15 a cada 4 ciclos)"),
                "a pausa longa não foi gravada");
    }

    @Test
    @DisplayName("Painel: o cartão Minhas metas vai de 'nenhuma' a pendente e a 'em dia', sem misturar contas")
    void painelMostraAsMetas() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        String outra = entrar(fabrica.criarUsuarioAutenticado());

        assertTrue(abrir("dashboard", sessao).contains("Nenhuma meta ainda"));

        enviarEdicao("/metas/quantidade", sessao, BASE_URL, "titulo", "Ler o capitulo", "unidade", "paginas",
                "alvo", "10", "prazo", "", "disciplinaId", "");
        String painel = abrir("dashboard", sessao);
        assertTrue(painel.contains("Ler o capitulo") && painel.contains("faltam 10")
                && painel.contains("0 de 10 paginas") && !painel.contains("Nenhuma meta ainda"),
                "a meta pendente não apareceu no painel");
        assertTrue(!abrir("dashboard", outra).contains("Ler o capitulo"), "meta de uma conta apareceu em outra");

        java.util.regex.Matcher m = java.util.regex.Pattern.compile("/metas/quantidade/([0-9]+)/somar")
                .matcher(abrir("metas", sessao));
        assertTrue(m.find());
        enviarEdicao(m.group(), sessao, BASE_URL, "valor", "10");
        painel = abrir("dashboard", sessao);
        assertTrue(painel.contains("Metas em dia!") && !painel.contains("Ler o capitulo"),
                "meta cumprida deveria sair do cartão");
    }

    @Test
    @DisplayName("Comece por aqui: conta nova vê os 3 passos, cada um vira Feito, e com os três o bloco some (sem misturar contas)")
    void comecePorAqui() throws Exception {
        UsuarioAutenticadoTestData pessoa = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData outra = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(pessoa);

        String painel = abrir("dashboard", sessao);
        assertTrue(painel.contains("Comece por aqui") && painel.contains("0 de 3 feitos")
                && painel.contains("Cadastrar disciplina") && painel.contains("Adicionar tarefa")
                && painel.contains("Planejar estudo"), "conta nova deveria ver os três passos");

        long disciplina = criarDisciplinaPelaApi(pessoa.getToken(), "Primeira");
        painel = abrir("dashboard", sessao);
        assertTrue(painel.contains("1 de 3 feitos") && !painel.contains("Cadastrar disciplina"),
                "o passo da disciplina não virou Feito");

        criarTarefaPelaApi(pessoa.getToken(), disciplina, "Primeira tarefa");
        painel = abrir("dashboard", sessao);
        assertTrue(painel.contains("2 de 3 feitos") && !painel.contains("Adicionar tarefa")
                && painel.contains("Planejar estudo"), "o passo da tarefa não virou Feito");

        criarAtividade(sessao, "Primeiro estudo", QUARTA_2030);
        assertTrue(!abrir("dashboard", sessao).contains("Comece por aqui"), "com os três passos o bloco deveria sumir");

        assertTrue(abrir("dashboard", entrar(outra)).contains("0 de 3 feitos"),
                "o que uma pessoa fez contou para outra");
    }

    @Test
    @DisplayName("Cronômetro: corrigir (só para menos) e excluir uma sessão pela tela, com o banco de verdade; outra pessoa recebe 404")
    void corrigirEExcluirSessaoPelaTela() throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData outra = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(dono);
        long disciplina = criarDisciplinaPelaApi(dono.getToken(), "Calculo Sessao");

        long id;
        try (java.sql.Connection conexao = AmbienteDeApi.conectarAoBanco();
             java.sql.PreparedStatement inserir = conexao.prepareStatement(
                     "INSERT INTO sessoes_estudo (usuario_id, modo, iniciada_em, finalizada_em, acumulado_seg, estudado_seg)"
                             + " SELECT u.id, 'LIVRE', ?, ?, 18000, 18000 FROM usuarios u WHERE u.email = ? RETURNING id")) {
            inserir.setTimestamp(1, java.sql.Timestamp.from(Agora.instante().minusSeconds(5)));
            inserir.setTimestamp(2, java.sql.Timestamp.from(Agora.instante()));   // 5 horas esquecidas ligadas
            inserir.setString(3, dono.getEmail());
            try (java.sql.ResultSet resultado = inserir.executeQuery()) {
                assertTrue(resultado.next(), "não consegui preparar a sessão");
                id = resultado.getLong(1);
            }
        }

        String tela = abrir("cronometro", sessao);
        String corrigir = "/cronometro/sessoes/" + id + "/corrigir";
        String excluir = "/cronometro/sessoes/" + id + "/excluir";
        assertTrue(tela.contains("data-acao=\"" + corrigir + "\"") && tela.contains("action=\"" + excluir + "\"")
                && tela.contains("id=\"janelaSessao\"") && tela.contains("data-campo-minutos=\"300\""),
                "a tela não tem os botões de corrigir e excluir a sessão");

        String sessaoOutra = entrar(outra);
        assertEquals(404, enviarEdicao(corrigir, sessaoOutra, BASE_URL, "minutos", "1", "disciplinaId", ""));
        assertEquals(404, enviarEdicao(excluir, sessaoOutra, BASE_URL));

        enviarEdicao(corrigir, sessao, BASE_URL, "minutos", "600", "disciplinaId", "");
        assertTrue(abrir("cronometro", sessao).contains("não aumentar"), "aumentar o tempo deveria ser recusado");

        assertEquals(302, enviarEdicao(corrigir, sessao, BASE_URL, "minutos", "40",
                "disciplinaId", String.valueOf(disciplina)));
        tela = abrir("cronometro", sessao);
        assertTrue(tela.contains("Sessão corrigida.") && tela.contains("data-campo-minutos=\"40\"")
                && tela.contains("data-campo-disciplina-id=\"" + disciplina + "\""), "a correção não foi gravada");
        assertTrue(abrir("progresso", sessao).contains("40min"), "o Progresso não acompanhou a correção");

        assertEquals(302, enviarEdicao(excluir, sessao, BASE_URL));
        tela = abrir("cronometro", sessao);
        assertTrue(tela.contains("Sessão excluída.") && !tela.contains(excluir), "a sessão não foi excluída");
    }

    @Test
    @DisplayName("Tela da disciplina: mostra só o que é dela (tarefa, prova, meta); outra pessoa recebe 404 e não liga evento a ela; apagar a disciplina mantém o evento")
    void telaDaDisciplina() throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData outra = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(dono);

        long calculo = criarDisciplinaPelaApi(dono.getToken(), "Calculo Integral");
        long fisica = criarDisciplinaPelaApi(dono.getToken(), "Fisica Basica");
        criarTarefaPelaApi(dono.getToken(), calculo, "Lista de limites");
        criarTarefaPelaApi(dono.getToken(), fisica, "Relatorio de laboratorio");

        assertEquals(302, enviarEdicao("/eventos", sessao, BASE_URL, "titulo", "Prova 1 de Calculo",
                "categoria", "PROVA", "dataEvento", "2030-05-20T08:00", "descricao", "",
                "disciplinaId", String.valueOf(calculo)));
        enviarEdicao("/eventos", sessao, BASE_URL, "titulo", "Prova de Fisica",
                "categoria", "PROVA", "dataEvento", "2030-05-21T08:00", "descricao", "",
                "disciplinaId", String.valueOf(fisica));
        enviarEdicao("/metas/quantidade", sessao, BASE_URL, "titulo", "Resolver a lista 3",
                "unidade", "exercicios", "alvo", "20", "prazo", "", "disciplinaId", String.valueOf(calculo));

        String tela = abrir("disciplinas/" + calculo, sessao);
        assertTrue(tela.contains("Calculo Integral") && tela.contains("Lista de limites")
                        && tela.contains("Prova 1 de Calculo") && tela.contains("Resolver a lista 3"),
                "faltou algo da disciplina na tela dela");
        assertTrue(!tela.contains("Relatorio de laboratorio") && !tela.contains("Prova de Fisica"),
                "a tela misturou coisas de outra disciplina");

        assertTrue(abrir("disciplinas", sessao).contains("href=\"/disciplinas/" + calculo + "\""),
                "a lista de disciplinas não leva à tela da disciplina");

        String sessaoOutra = entrar(outra);
        Request pedido = new Request.Builder().url(BASE_URL + "/disciplinas/" + calculo)
                .header("Cookie", sessaoOutra).build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(404, r.code(), "outra pessoa não pode abrir a disciplina");
        }

        enviarEdicao("/eventos", sessaoOutra, BASE_URL, "titulo", "Prova intrusa",
                "categoria", "PROVA", "dataEvento", "2030-05-22T08:00", "descricao", "",
                "disciplinaId", String.valueOf(calculo));
        assertEquals("[]", lerPelaApi(outra.getToken(), "/api/eventos").replaceAll("\\s", ""),
                "outra pessoa ligou um evento a uma disciplina que não é dela");

        assertEquals(302, enviarEdicao("/disciplinas/" + calculo + "/excluir", sessao, BASE_URL));
        assertTrue(lerPelaApi(dono.getToken(), "/api/eventos").contains("Prova 1 de Calculo"),
                "apagar a disciplina apagou o evento");
    }

    @Test
    @DisplayName("A API lista só as metas de quantidade da própria pessoa; as rotas antigas (POST, PUT, DELETE) não existem mais")
    void apiDasMetasDeQuantidade() throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData outra = fabrica.criarUsuarioAutenticado();

        assertEquals(302, enviarEdicao("/metas/quantidade", entrar(dono), BASE_URL, "titulo", "Resolver exercícios",
                "unidade", "exercícios", "alvo", "30", "prazo", "", "disciplinaId", ""));

        String json = lerPelaApi(dono.getToken(), "/api/metas");
        assertTrue(json.contains("\"titulo\":\"Resolver exercícios\"") && json.contains("\"alvo\":30"), json);
        assertEquals("[]", lerPelaApi(outra.getToken(), "/api/metas").replaceAll("\\s", ""));

        MediaType tipo = MediaType.get("application/json");
        for (Request pedido : List.of(
                new Request.Builder().url(BASE_URL + "/api/metas").post(RequestBody.create("{}", tipo))
                        .header("Authorization", "Bearer " + dono.getToken()).build(),
                new Request.Builder().url(BASE_URL + "/api/metas/1").delete()
                        .header("Authorization", "Bearer " + dono.getToken()).build())) {
            try (Response r = semRedirecionar.newCall(pedido).execute()) {
                assertTrue(r.code() == 404 || r.code() == 405, pedido.method() + " respondeu " + r.code());
            }
        }
    }

    @Test
    @DisplayName("Progresso reúne o que era dos Relatórios: /relatorios redireciona e a tela mostra metas de tempo, média e faltas permitidas")
    void progressoReuneOsRelatorios() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);

        Request antigo = new Request.Builder().url(BASE_URL + "/relatorios").header("Cookie", sessao).build();
        try (Response r = semRedirecionar.newCall(antigo).execute()) {
            assertEquals(302, r.code());
            assertEquals("/progresso", r.header("Location"));
        }

        long id = criarDisciplinaPelaApi(usuario.getToken(), "Cálculo");
        String[] base = {"nome", "Cálculo", "professor", "Prof. Teste", "cargaHoraria", "60", "totalAulas", "30",
                "status", "EM_ANDAMENTO", "media", "7.5"};
        assertEquals(302, enviarEdicao("/disciplinas/" + id + "/editar", sessao, BASE_URL, com(base, "faltasPermitidas", "9")));
        postarFormulario("/disciplinas/" + id + "/faltas", sessao, BASE_URL, "acao", "mais");
        postarFormulario("/disciplinas/" + id + "/faltas", sessao, BASE_URL, "acao", "mais");
        enviarEdicao("/metas/tempo", sessao, BASE_URL, "disciplinaId", "", "horas", "10");
        enviarEdicao("/metas/quantidade", sessao, BASE_URL, "titulo", "Ler o capítulo", "unidade", "páginas",
                "alvo", "10", "prazo", "", "disciplinaId", "");

        String tela = abrir("progresso", sessao);

        // o cartão do percentual mede só as tarefas, então o nome não pode prometer "geral"
        assertTrue(tela.contains("Conclusão das tarefas") && !tela.contains("Progresso geral"),
                "o cartão do percentual de tarefas está com o nome errado");

        assertTrue(tela.contains("Metas de quantidade") && tela.contains("Ler o capítulo")
                && tela.contains("0 de 10 páginas"), "faltaram as metas de quantidade no Progresso");

        assertTrue(tela.contains("Metas de tempo desta semana") && tela.contains("Geral (todo o estudo)")
                && tela.contains("faltam 10h"), "faltaram as metas de tempo");
        assertTrue(tela.contains("Média geral:") && tela.contains("Frequência média:"), "faltou a média e a frequência");
        assertTrue(tela.contains("2 de 9 faltas permitidas") && tela.contains("restam 7"),
                "faltou o acompanhamento de faltas por disciplina");
        assertFalse(tela.contains("Progresso das metas") || tela.contains("Resumo das metas"),
                "ainda mostra as seções das metas antigas");
    }

    /** O id da primeira meta de quantidade da tela (do endereço de somar). */
    private static long idDaMetaDeQuantidade(String html) {
        Matcher m = Pattern.compile("/metas/quantidade/(\\d+)/somar").matcher(html);
        assertTrue(m.find(), "nenhuma meta de quantidade na tela");
        return Long.parseLong(m.group(1));
    }

    /** O id da primeira meta de tempo da tela (do endereço de editar). */
    private static long idDaMetaDeTempo(String html) {
        Matcher m = Pattern.compile("/metas/tempo/(\\d+)/editar").matcher(html);
        assertTrue(m.find(), "nenhuma meta de tempo na tela");
        return Long.parseLong(m.group(1));
    }

    @Test
    @DisplayName("Editar evento pela janela do Planejamento: volta para o dia do evento; outra pessoa recebe 404")
    void editarEvento() throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData outra = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(dono);
        long id = criarPelaApi(dono.getToken(), "/api/eventos",
                "{\"titulo\":\"Evento original\",\"descricao\":\"d\",\"categoria\":\"PROVA\",\"dataEvento\":\"2030-01-10T10:00:00\"}");
        String rota = "/eventos/" + id + "/editar";
        String[] novos = {"titulo", "Evento novo", "descricao", "Descrição nova", "categoria", "ENTREGA", "dataEvento", "2031-03-05T15:30"};

        // outra pessoa: 404 e nada muda
        assertEquals(404, enviarEdicao(rota, entrar(outra), BASE_URL, novos));
        assertTrue(lerPelaApi(dono.getToken(), "/api/eventos/" + id).contains("Evento original"));

        // inválido: não altera e avisa no Planejamento, no dia que foi pedido
        String[] destino = enviarEVerDestino(rota, sessao,
                "titulo", "", "descricao", "d", "categoria", "ENTREGA", "dataEvento", "2031-03-05T15:30");
        assertEquals("302", destino[0]);
        assertEquals("/planejamento?semana=2031-03-03&dia=2031-03-05", destino[1]);
        assertTrue(lerPelaApi(dono.getToken(), "/api/eventos/" + id).contains("Evento original"), "inválido alterou o evento");
        assertTrue(abrir("planejamento?semana=2031-03-03&dia=2031-03-05", sessao).contains("Título é obrigatório."),
                "faltou o aviso de erro");

        // válido: muda e volta para a semana e o dia NOVOS do evento
        destino = enviarEVerDestino(rota, sessao, novos);
        assertEquals("/planejamento?semana=2031-03-03&dia=2031-03-05", destino[1]);
        String json = lerPelaApi(dono.getToken(), "/api/eventos/" + id);
        for (String trecho : new String[]{"\"titulo\":\"Evento novo\"", "Descrição nova", "ENTREGA", "2031-03-05T15:30"}) {
            assertTrue(json.contains(trecho), "faltou " + trecho + " em " + json);
        }
        String tela = abrir("planejamento?semana=2031-03-03&dia=2031-03-05", sessao);
        assertTrue(tela.contains("Evento atualizado com sucesso."), "faltou o aviso de sucesso");
        assertTrue(tela.contains("Evento novo") && tela.contains("15:30"), "o evento não apareceu no dia");
    }

    @Test
    @DisplayName("A Agenda virou parte do Planejamento: /eventos redireciona; criar e excluir voltam para o dia do evento")
    void agendaNoPlanejamento() throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(dono);

        Request pedido = new Request.Builder().url(BASE_URL + "/eventos").header("Cookie", sessao).build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(302, r.code());
            assertEquals("/planejamento", r.header("Location"));
        }

        String[] destino = enviarEVerDestino("/eventos", sessao,
                "titulo", "Seminário de POO", "descricao", "", "categoria", "SEMINARIO", "dataEvento", "2030-01-10T14:00");
        assertEquals("302", destino[0]);
        assertEquals("/planejamento?semana=2030-01-07&dia=2030-01-10", destino[1]);

        String tela = abrir("planejamento?semana=2030-01-07&dia=2030-01-10", sessao);
        assertTrue(tela.contains("Seminário de POO") && tela.contains("Seminário") && tela.contains("14:00"));
        assertTrue(tela.contains("Evento cadastrado com sucesso."));

        // data quebrada vira aviso, não erro 500
        destino = enviarEVerDestino("/eventos", sessao, "titulo", "X", "descricao", "", "categoria", "PROVA", "dataEvento", "amanhã");
        assertEquals("/planejamento", destino[1]);
        assertTrue(abrir("planejamento", sessao).contains("Data do evento inválida."));

        String json = lerPelaApi(dono.getToken(), "/api/eventos");
        long id = Long.parseLong(json.replaceAll("(?s).*\"id\":(\\d+).*", "$1"));

        destino = enviarEVerDestino("/eventos/" + id + "/excluir", sessao);
        assertEquals("/planejamento?semana=2030-01-07&dia=2030-01-10", destino[1]);
        assertTrue(!lerPelaApi(dono.getToken(), "/api/eventos").contains("Seminário de POO"), "não excluiu");
    }

    /** Envia um formulário logado e devolve {código, Location}. */
    private String[] enviarEVerDestino(String rota, String cookie, String... camposEValores) throws Exception {
        FormBody.Builder corpo = new FormBody.Builder();
        for (int i = 0; i < camposEValores.length; i += 2) {
            corpo.add(camposEValores[i], camposEValores[i + 1]);
        }
        Request pedido = new Request.Builder()
                .url(BASE_URL + rota)
                .header("Origin", BASE_URL)
                .header("Cookie", cookie)
                .post(corpo.build())
                .build();
        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            return new String[]{String.valueOf(r.code()), r.header("Location")};
        }
    }

    @Test
    @DisplayName("Editar anotação pela janela")
    void editarAnotacao() throws Exception {
        roteiroDeEdicao("anotacoes", "/api/anotacoes",
                "{\"titulo\":\"Anotacao original\",\"conteudo\":\"texto antigo\"}",
                new String[]{"titulo", "Anotacao nova", "conteudo", "texto novo", "disciplinaId", ""},
                new String[]{"\"titulo\":\"Anotacao nova\"", "texto novo"},
                new String[]{"titulo", "", "conteudo", "texto novo", "disciplinaId", ""},
                "\"titulo\":\"Anotacao original\"");
    }

    @Test
    @DisplayName("Sem login ou por pedido de outro site, nenhuma edição passa")
    void edicoesExigemLoginEOrigem() throws Exception {
        UsuarioAutenticadoTestData dono = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(dono);
        enviarEdicao("/metas/tempo", sessao, BASE_URL, "disciplinaId", "", "horas", "10");
        String rota = "/metas/tempo/" + idDaMetaDeTempo(abrir("metas", sessao)) + "/editar";
        String[] campos = {"disciplinaId", "", "horas", "99"};

        int semLogin = enviarEdicao(rota, null, BASE_URL, campos);
        assertTrue(semLogin == 302 || semLogin == 401, "sem login: " + semLogin);
        assertTrue(enviarEdicao(rota, sessao, "https://site-malicioso.example", campos) >= 400);
        assertTrue(abrir("metas", sessao).contains("data-campo-horas=\"10\""), "a meta mudou");
    }

    @Test
    @DisplayName("Cada tela traz o botão Editar com os dados do item e a janela de edição, com escape no atributo")
    void telasTrazemBotaoEJanelaDeEdicao() throws Exception {
        UsuarioAutenticadoTestData u = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(u);
        String nomeMalicioso = "X\\\" onfocus=\\\"alert(1)<b>y</b>";

        criarPelaApi(u.getToken(), "/api/disciplinas",
                "{\"nome\":\"" + nomeMalicioso + "\",\"professor\":\"Prof. Teste\",\"cargaHoraria\":60,\"totalAulas\":30,\"status\":\"EM_ANDAMENTO\",\"media\":7}");
        enviarEdicao("/metas/tempo", sessao, BASE_URL, "disciplinaId", "", "horas", "4.5");
        criarPelaApi(u.getToken(), "/api/eventos", "{\"titulo\":\"E\",\"descricao\":\"d\",\"categoria\":\"PROVA\",\"dataEvento\":\"2030-01-10T10:00:00\"}");
        criarPelaApi(u.getToken(), "/api/anotacoes", "{\"titulo\":\"Anotacao de teste\",\"conteudo\":\"conteudo da anotacao de teste\"}");

        String[][] telas = {
                {"disciplinas", "janelaEditarDisciplina", "data-campo-carga-horaria=\"60\""},
                {"metas", "janelaMetaDeTempo", "data-campo-horas=\"4.5\""},
                {"planejamento?semana=2030-01-07&dia=2030-01-10", "janelaEvento", "data-campo-data-evento=\"2030-01-10T10:00\""},
                {"anotacoes", "janelaEditarAnotacao", "data-campo-conteudo=\"conteudo da anotacao de teste\""}
        };
        for (String[] t : telas) {
            String html = abrir(t[0], sessao);
            assertTrue(html.contains("data-editar=\"" + t[1] + "\""), "sem botão Editar em /" + t[0]);
            assertTrue(html.contains("id=\"" + t[1] + "\""), "sem janela de edição em /" + t[0]);
            assertTrue(html.contains(t[2]), "faltou " + t[2] + " em /" + t[0]);
            assertTrue(!html.contains("onfocus=\"alert(1)") && !html.contains("<b>y</b>"), "escape falhou em /" + t[0]);
        }
    }

    // ------------------------------------------------ busca do topo e sino de avisos

    private String textoDe(String caminho, String cookie) throws Exception {
        Request.Builder pedido = new Request.Builder().url(BASE_URL + caminho);
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }
        try (Response r = semRedirecionar.newCall(pedido.build()).execute()) {
            assertEquals(200, r.code(), caminho);
            return r.body().string();
        }
    }

    private long criarTarefaComData(String token, String titulo, int diasAPartirDeHoje, String status) throws Exception {
        String json = "{\"titulo\":\"" + titulo + "\",\"descricao\":\"d\",\"dataEntrega\":\""
                + java.time.LocalDate.now().plusDays(diasAPartirDeHoje) + "\",\"prioridade\":\"ALTA\",\"status\":\"" + status + "\"}";
        return criarPelaApi(token, "/api/tarefas", json);
    }

    private int resumoDoSino(String cookie) throws Exception {
        return Integer.parseInt(primeiro(textoDe("/notificacoes/resumo", cookie), "\"total\":(\\d+)"));
    }

    @Test
    @DisplayName("Toda tela de dentro traz o campo de busca (formulário GET /busca) e o sino")
    void telasTrazemBuscaESino() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        for (String tela : List.of("dashboard", "disciplinas", "tarefas", "anotacoes", "metas",
                "progresso", "perfil", "configuracoes", "busca", "notificacoes")) {
            String html = abrir(tela, sessao);

            assertTrue(Pattern.compile("<form[^>]*action=\"/busca\"", Pattern.DOTALL).matcher(html).find(), "sem busca em /" + tela);
            assertTrue(html.contains("name=\"q\""), "sem campo q em /" + tela);
            assertTrue(html.contains("id=\"sino\"") && html.contains("href=\"/notificacoes\""), "sem sino em /" + tela);
            assertTrue(html.contains("/js/sino.js"), "sem sino.js em /" + tela);
            assertTrue(html.contains("/css/avisos.css"), "sem avisos.css em /" + tela);
        }
    }

    @Test
    @DisplayName("A busca acha tarefas, disciplinas e anotações pelo texto, sem acento nem maiúscula")
    void buscaAchaOsItens() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        criarPelaApi(usuario.getToken(), "/api/disciplinas",
                "{\"nome\":\"Cálculo Diferencial\",\"professor\":\"Prof. Almeida\",\"cargaHoraria\":60,\"totalAulas\":30,\"status\":\"EM_ANDAMENTO\",\"media\":7}");
        criarTarefaComData(usuario.getToken(), "Lista de calculo", 5, "PENDENTE");
        criarPelaApi(usuario.getToken(), "/api/anotacoes",
                "{\"titulo\":\"Anotacao qualquer\",\"conteudo\":\"derivadas e CÁLCULO de limites\"}");

        String html = textoDe("/busca?q=CALCULO", sessao);

        assertTrue(html.contains("Cálculo Diferencial"), "faltou a disciplina");
        assertTrue(html.contains("Lista de calculo"), "faltou a tarefa");
        assertTrue(html.contains("Anotacao qualquer"), "faltou a anotação (achada pelo conteúdo)");
        assertTrue(html.contains("Disciplinas") && html.contains("Tarefas") && html.contains("Anotações"));
    }

    @Test
    @DisplayName("A busca nunca mostra itens de outra pessoa")
    void buscaNaoVazaDadosDeOutraPessoa() throws Exception {
        UsuarioAutenticadoTestData ana = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData bia = fabrica.criarUsuarioAutenticado();
        criarTarefaComData(ana.getToken(), "Segredo da Ana", 5, "PENDENTE");
        criarPelaApi(bia.getToken(), "/api/anotacoes", "{\"titulo\":\"Nota da Bia\",\"conteudo\":\"texto da bia\"}");

        String htmlDaBia = textoDe("/busca?q=segredo", entrar(bia));
        assertTrue(!htmlDaBia.contains("Segredo da Ana"), "vazou a tarefa da Ana");
        assertTrue(htmlDaBia.contains("Nada encontrado"));

        assertTrue(textoDe("/busca?q=segredo", entrar(ana)).contains("Segredo da Ana"));
    }

    @Test
    @DisplayName("Termo curto ou vazio avisa; termo com HTML é escrito escapado (sem injeção)")
    void buscaTermosEspeciais() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        assertTrue(textoDe("/busca?q=a", sessao).contains("Digite pelo menos 2 letras"));
        assertTrue(textoDe("/busca", sessao).contains("Digite pelo menos 2 letras"));

        String html = textoDe("/busca?q=" + java.net.URLEncoder.encode("<script>alert(1)</script>", java.nio.charset.StandardCharsets.UTF_8), sessao);
        assertTrue(!html.contains("<script>alert(1)</script>"), "o termo foi escrito sem escapar");
        assertTrue(html.contains("&lt;script&gt;"), "o termo deveria aparecer escapado");
    }

    @Test
    @DisplayName("Sem login, a busca e as notificações mandam para o login")
    void buscaENotificacoesExigemLogin() throws Exception {
        for (String caminho : List.of("/busca?q=teste", "/notificacoes", "/notificacoes/resumo")) {
            Request pedido = new Request.Builder().url(BASE_URL + caminho).header("Accept", "text/html").build();
            try (Response r = semRedirecionar.newCall(pedido).execute()) {
                assertTrue(r.code() == 302 || r.code() == 401, caminho + ": " + r.code());
            }
        }
    }

    @Test
    @DisplayName("O sino conta atrasadas e as que vencem logo, e ignora concluídas e prazos distantes")
    void sinoContaOsAvisos() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);

        // Só o resumo da semana (sempre ligado por padrão) existe sem tarefas: total 1.
        assertEquals(1, resumoDoSino(sessao));

        criarTarefaComData(usuario.getToken(), "Atrasada de teste", -10, "PENDENTE");
        criarTarefaComData(usuario.getToken(), "Vence logo", 1, "PENDENTE");
        criarTarefaComData(usuario.getToken(), "Concluida velha", -20, "CONCLUIDA");
        criarTarefaComData(usuario.getToken(), "Prazo distante", 30, "PENDENTE");

        assertEquals(3, resumoDoSino(sessao), "atrasada + vence logo + resumo da semana");

        String json = textoDe("/notificacoes/resumo", sessao);
        assertTrue(json.contains("\"urgentes\":1"), json);

        String pagina = textoDe("/notificacoes", sessao);
        assertTrue(pagina.contains("Tarefa atrasada: Atrasada de teste"));
        assertTrue(pagina.contains("Vence logo"));
        assertTrue(!pagina.contains("Concluida velha") && !pagina.contains("Prazo distante"));
    }

    @Test
    @DisplayName("Os avisos de uma pessoa não aparecem para outra")
    void avisosSaoSoDaPropriaPessoa() throws Exception {
        UsuarioAutenticadoTestData ana = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData bia = fabrica.criarUsuarioAutenticado();
        criarTarefaComData(ana.getToken(), "Atrasada da Ana", -3, "PENDENTE");

        assertTrue(textoDe("/notificacoes", entrar(ana)).contains("Atrasada da Ana"));
        assertTrue(!textoDe("/notificacoes", entrar(bia)).contains("Atrasada da Ana"));
    }

    @Test
    @DisplayName("Desligar um aviso em Configurações o tira do sino, e a escolha fica salva na conta")
    void interruptoresDeConfiguracoes() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        criarTarefaComData(usuario.getToken(), "Atrasada configuravel", -4, "PENDENTE");
        assertEquals(2, resumoDoSino(sessao));

        // desmarcou "Lembretes de tarefas": o navegador simplesmente não envia esse campo
        assertEquals(302, enviarEdicao("/configuracoes/notificacoes", sessao, BASE_URL,
                "eventosAgenda", "on", "resumoSemanal", "on"));

        assertEquals(1, resumoDoSino(sessao), "sobrou só o resumo");
        assertTrue(!textoDe("/notificacoes", sessao).contains("Atrasada configuravel"));

        String config = textoDe("/configuracoes", sessao);
        assertTrue(config.contains("Preferências de aviso salvas."));
        assertTrue(!textoDe("/configuracoes", sessao).contains("Preferências de aviso salvas."), "o aviso aparece uma vez só");
        assertTrue(Pattern.compile("name=\"eventosAgenda\"[^>]*checked", Pattern.DOTALL).matcher(config).find());
        assertTrue(!Pattern.compile("name=\"lembretesTarefas\"[^>]*checked", Pattern.DOTALL).matcher(config).find());

        // vale em outro login (está na conta, não só na sessão)
        assertEquals(1, resumoDoSino(entrar(usuario)));

        // desligar tudo
        enviarEdicao("/configuracoes/notificacoes", sessao, BASE_URL, "x", "y");
        assertEquals(0, resumoDoSino(sessao));
        assertTrue(textoDe("/notificacoes", sessao).contains("Você desligou todos os avisos"));
    }

    @Test
    @DisplayName("Salvar os avisos exige login e não aceita pedido de outro site")
    void salvarAvisosProtegido() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);

        int semLogin = enviarEdicao("/configuracoes/notificacoes", null, BASE_URL, "x", "y");
        assertTrue(semLogin == 302 || semLogin == 401, "sem login: " + semLogin);
        assertTrue(enviarEdicao("/configuracoes/notificacoes", sessao, "https://site-malicioso.example", "x", "y") >= 400);

        assertEquals(1, resumoDoSino(sessao), "as preferências continuam como estavam (resumo ligado)");
    }

    // --------------------------------------------- notificação no aparelho (push)

    private int postarJson(String caminho, String cookie, String origem, String json) throws Exception {
        Request.Builder pedido = new Request.Builder()
                .url(BASE_URL + caminho)
                .header("Origin", origem)
                .post(RequestBody.create(json, MediaType.get("application/json")));
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }
        try (Response r = semRedirecionar.newCall(pedido.build()).execute()) {
            return r.code();
        }
    }

    @Test
    @DisplayName("O service worker e o JS do push são servidos, e Configurações traz o cartão Neste aparelho")
    void arquivosDoPushSaoServidos() throws Exception {
        for (String caminho : List.of("/sw.js", "/js/push.js")) {
            Request pedido = new Request.Builder().url(BASE_URL + caminho).build();
            try (Response r = semRedirecionar.newCall(pedido).execute()) {
                assertEquals(200, r.code(), caminho);
                assertTrue(r.body().string().contains("push"), caminho);
            }
        }

        String html = textoDe("/configuracoes", entrar(fabrica.criarUsuarioAutenticado()));
        assertTrue(html.contains("id=\"aparelho\"") && html.contains("id=\"aparelhoAtivar\""));
        assertTrue(html.contains("/js/push.js"));
    }

    @Test
    @DisplayName("Sem as chaves no servidor, o estado diz indisponível e inscrever e testar respondem 503")
    void semChavesPushFicaIndisponivel() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        String estado = textoDe("/push/estado", sessao);
        if (estado.contains("\"disponivel\":true")) {
            return; // este ambiente tem VAPID configurado: o cenário "sem chaves" não se aplica
        }

        assertTrue(estado.contains("\"disponivel\":false") && estado.contains("\"aparelhos\":0"), estado);

        String corpo = "{\"endpoint\":\"https://fcm.googleapis.com/fcm/send/x\",\"keys\":{\"p256dh\":\"abcdefghijklmnop\",\"auth\":\"abcdefghijklmnop\"}}";
        assertEquals(503, postarJson("/push/inscrever", sessao, BASE_URL, corpo));
        assertEquals(503, postarJson("/push/teste", sessao, BASE_URL, "{}"));
    }

    @Test
    @DisplayName("As rotas de push exigem login e não aceitam pedido de outro site")
    void rotasDePushProtegidas() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        Request semLogin = new Request.Builder().url(BASE_URL + "/push/estado").header("Accept", "application/json").build();
        try (Response r = semRedirecionar.newCall(semLogin).execute()) {
            assertTrue(r.code() == 302 || r.code() == 401, "estado sem login: " + r.code());
        }

        for (String caminho : List.of("/push/inscrever", "/push/cancelar", "/push/teste")) {
            int semSessao = postarJson(caminho, null, BASE_URL, "{}");
            assertTrue(semSessao == 302 || semSessao == 401, caminho + " sem login: " + semSessao);

            assertTrue(postarJson(caminho, sessao, "https://site-malicioso.example", "{}") >= 400,
                    caminho + " aceitou pedido de outro site");
        }
    }

    @Test
    @DisplayName("Cancelar um aparelho que não existe responde removido=false, sem erro")
    void cancelarAparelhoInexistente() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        Request pedido = new Request.Builder()
                .url(BASE_URL + "/push/cancelar")
                .header("Origin", BASE_URL)
                .header("Cookie", sessao)
                .post(RequestBody.create("{\"endpoint\":\"https://fcm.googleapis.com/fcm/send/nao-existe\"}", MediaType.get("application/json")))
                .build();

        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(200, r.code());
            assertTrue(r.body().string().contains("\"removido\":false"));
        }
    }

    // ------------------------------------ Perfil e Configurações: uma coluna e salvar ao escolher

    private Response postarComoAutosave(String caminho, String cookie, String origem, String... camposEValores) throws Exception {
        FormBody.Builder corpo = new FormBody.Builder();
        for (int i = 0; i < camposEValores.length; i += 2) {
            corpo.add(camposEValores[i], camposEValores[i + 1]);
        }
        return semRedirecionar.newCall(new Request.Builder()
                .url(BASE_URL + caminho)
                .header("Origin", origem)
                .header("Cookie", cookie)
                .header("Accept", "application/json")
                .post(corpo.build())
                .build()).execute();
    }

    @Test
    @DisplayName("Salvar ao escolher: cor, modo e avisos respondem JSON (sem redirecionar) e valem nas telas seguintes")
    void autosaveRespondeJsonEGrava() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);

        try (Response r = postarComoAutosave("/configuracoes/tema", sessao, BASE_URL, "temaCor", "verde-musgo")) {
            assertEquals(200, r.code());
            String json = r.body().string();
            assertTrue(json.contains("\"ok\":true") && json.contains("verde-musgo"), json);
        }
        try (Response r = postarComoAutosave("/configuracoes/modo", sessao, BASE_URL, "temaModo", "escuro")) {
            assertEquals(200, r.code());
            assertTrue(r.body().string().contains("\"ok\":true"));
        }
        try (Response r = postarComoAutosave("/configuracoes/notificacoes", sessao, BASE_URL, "eventosAgenda", "on")) {
            assertEquals(200, r.code());
        }

        // a sessão já usa a cor e o modo novos, e os avisos ficaram só com o que foi marcado
        assertEquals("verde-musgo", dataCorDe("dashboard", sessao));
        assertEquals("escuro", dataModoDe("dashboard", sessao));
        String config = textoDe("/configuracoes", sessao);
        assertTrue(!Pattern.compile("name=\"lembretesTarefas\"[^>]*checked", Pattern.DOTALL).matcher(config).find());
        assertTrue(Pattern.compile("name=\"eventosAgenda\"[^>]*checked", Pattern.DOTALL).matcher(config).find());

        // e vale num novo login (está na conta)
        assertEquals("verde-musgo", dataCorDe("dashboard", entrar(usuario)));
    }

    @Test
    @DisplayName("Salvar ao escolher não deixa aviso preso na sessão (o aviso de sucesso é só do formulário sem JavaScript)")
    void autosaveNaoDeixaAvisoNaSessao() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        try (Response r = postarComoAutosave("/configuracoes/tema", sessao, BASE_URL, "temaCor", "rosa")) {
            assertEquals(200, r.code());
        }
        try (Response r = postarComoAutosave("/configuracoes/modo", sessao, BASE_URL, "temaModo", "claro")) {
            assertEquals(200, r.code());
        }

        String config = textoDe("/configuracoes", sessao);
        assertTrue(!config.contains("Cor atualizada com sucesso.") && !config.contains("Modo atualizado com sucesso."),
                "o aviso do formulário comum apareceu depois de um salvar automático");
    }

    @Test
    @DisplayName("Valor inventado no salvar ao escolher dá 400 em JSON e não muda nada; fora do site ou sem login, também recusa")
    void autosaveRecusaValorRuimEPedidoDeFora() throws Exception {
        String sessao = entrar(novaPessoaComCor("terracota"));

        try (Response r = postarComoAutosave("/configuracoes/tema", sessao, BASE_URL, "temaCor", "roxo")) {
            assertEquals(400, r.code());
            assertTrue(r.body().string().contains("\"ok\":false"));
        }
        try (Response r = postarComoAutosave("/configuracoes/modo", sessao, BASE_URL, "temaModo", "noturno")) {
            assertEquals(400, r.code());
        }
        assertEquals("terracota", dataCorDe("configuracoes", sessao));

        try (Response r = postarComoAutosave("/configuracoes/tema", sessao, "https://site-malicioso.example", "temaCor", "rosa")) {
            assertTrue(r.code() >= 400, "aceitou pedido de outro site: " + r.code());
        }
        assertEquals("terracota", dataCorDe("configuracoes", sessao));
    }

    @Test
    @DisplayName("Configurações é uma tela só de aparência e avisos, em formulários que salvam sozinhos (com botão de reserva sem JavaScript)")
    void configuracoesEnxuta() throws Exception {
        String html = textoDe("/configuracoes", entrar(fabrica.criarUsuarioAutenticado()));

        for (String modo : List.of("cor", "modo", "avisos")) {
            assertTrue(html.contains("data-autosave=\"" + modo + "\""), "sem formulário que salva sozinho: " + modo);
        }
        assertEquals(3, Pattern.compile("<noscript>").matcher(html).results().count(), "cada formulário precisa do botão de reserva");
        assertTrue(html.contains("/js/autosave.js") && html.contains("id=\"avisoSalvo\""));
        assertTrue(html.contains("page-content--estreito"), "deve ser uma coluna só");

        for (String sobra : List.of("Idioma", "Privacidade e segurança", "Recursos do EduPlanner", "Abrir meu perfil", "Em desenvolvimento")) {
            assertTrue(!html.contains(sobra), "ficou enchimento na tela: " + sobra);
        }
    }

    @Test
    @DisplayName("Perfil: uma coluna, sem campos de mentira, e desativar a conta pede confirmação")
    void perfilEnxuto() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String html = textoDe("/perfil", entrar(usuario));

        assertTrue(html.contains("page-content--estreito"), "deve ser uma coluna só");
        for (String bloco : List.of("Dados pessoais", "Senha", "Desativar conta")) {
            assertTrue(html.contains(bloco), "faltou o bloco " + bloco);
        }

        // nada de caixas desativadas fingindo ser campos
        assertTrue(!Pattern.compile("<input[^>]*disabled", Pattern.DOTALL).matcher(html).find(), "ainda há campo de mentira");
        assertTrue(!html.contains("CPF"), "o perfil ainda fala em CPF");

        // desativar: formulário com confirmação e o script que a mostra
        assertTrue(Pattern.compile("<form[^>]*action=\"/perfil/desativar\"[^>]*data-confirmar=", Pattern.DOTALL).matcher(html).find(),
                "desativar a conta não pode ser de um clique só");
        assertTrue(html.contains("/js/janelas.js"));
        assertTrue(html.contains(usuario.getNome().substring(0, 1)), "mostra a inicial do nome");
    }

    // ------------------------------------------------------------ planejamento

    /** Quarta-feira de 2030: a semana dela começa na segunda, 11 de março. */
    private static final String QUARTA_2030 = "2030-03-13";
    private static final String QUINTA_2030 = "2030-03-14";
    private static final String SEMANA_2030 = "/planejamento?semana=2030-03-11&dia=";

    private Response postar(String caminho, String cookie, String origem, String json, String... campos) throws Exception {
        FormBody.Builder corpo = new FormBody.Builder();
        for (int i = 0; i < campos.length; i += 2) {
            corpo.add(campos[i], campos[i + 1]);
        }
        Request.Builder pedido = new Request.Builder()
                .url(BASE_URL + caminho)
                .header("Origin", origem)
                .post(corpo.build());
        if (cookie != null) {
            pedido.header("Cookie", cookie);
        }
        if (json != null) {
            pedido.header("Accept", "application/json");
        }
        return semRedirecionar.newCall(pedido.build()).execute();
    }

    private String criarAtividade(String sessao, String titulo, String dia) throws Exception {
        try (Response r = postar("/planejamento/atividades", sessao, BASE_URL, null,
                "titulo", titulo, "dia", dia, "horaInicio", "14:00", "duracaoMin", "90")) {
            assertEquals(302, r.code());
            return r.header("Location");
        }
    }

    @Test
    @DisplayName("Criar, ver, marcar como feita (JSON), mover de dia e excluir uma atividade")
    void planejamentoDoComecoAoFim() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        String destino = criarAtividade(sessao, "Resolver lista de limites", QUARTA_2030);
        assertTrue(destino.endsWith("/planejamento?semana=2030-03-11&dia=" + QUARTA_2030), destino);

        String html = abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessao);
        assertTrue(html.contains("Resolver lista de limites"));
        assertTrue(html.contains("14:00 · 1h 30min"), "horário e duração");
        assertTrue(html.contains("0 de 1"), "contagem do dia na faixa");
        String id = primeiro(html, "/planejamento/atividades/(\\d+)/concluir");

        // Marcar como feita sem recarregar: o navegador pede JSON e recebe as contas novas.
        try (Response r = postar("/planejamento/atividades/" + id + "/concluir", sessao, BASE_URL, "json",
                "feita", "true")) {
            assertEquals(200, r.code());
            String corpo = r.body().string();
            assertTrue(corpo.contains("\"concluida\":true"), corpo);
            assertTrue(corpo.contains("\"diaFeitas\":1") && corpo.contains("\"diaTotal\":1"), corpo);
            assertTrue(corpo.contains("\"semanaPercentual\":100"), corpo);
        }
        assertTrue(abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessao).contains("plan-atividade--feita"));

        // Sem JavaScript: o formulário comum desmarca e volta para a mesma tela.
        try (Response r = postar("/planejamento/atividades/" + id + "/concluir", sessao, BASE_URL, null,
                "feita", "false", "semana", "2030-03-11", "selecionado", QUARTA_2030)) {
            assertEquals(302, r.code());
            assertTrue(r.header("Location").endsWith(SEMANA_2030 + QUARTA_2030), r.header("Location"));
        }
        assertFalse(abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessao).contains("plan-atividade--feita"));

        // Mover de dia = editar o campo dia; a tela vai para o dia novo.
        try (Response r = postar("/planejamento/atividades/" + id + "/editar", sessao, BASE_URL, null,
                "titulo", "Lista movida", "dia", QUINTA_2030, "duracaoMin", "45")) {
            assertEquals(302, r.code());
            assertTrue(r.header("Location").endsWith(SEMANA_2030 + QUINTA_2030), r.header("Location"));
        }
        assertFalse(abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessao).contains("Lista movida"));
        assertTrue(abrir("planejamento?semana=2030-03-11&dia=" + QUINTA_2030, sessao).contains("Lista movida"));

        try (Response r = postar("/planejamento/atividades/" + id + "/excluir", sessao, BASE_URL, null,
                "semana", "2030-03-11", "selecionado", QUINTA_2030)) {
            assertEquals(302, r.code());
        }
        assertFalse(abrir("planejamento?semana=2030-03-11&dia=" + QUINTA_2030, sessao).contains("Lista movida"));
    }

    @Test
    @DisplayName("Mover a atividade para outro dia: pela data ou pelo atalho; dia passado é recusado; outra pessoa recebe 404")
    void moverAtividadeParaOutroDia() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        String sessaoOutra = entrar(fabrica.criarUsuarioAutenticado());

        criarAtividade(sessao, "Atividade que ficou para tras", QUARTA_2030);
        String html = abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessao);
        String id = primeiro(html, "/planejamento/atividades/(\\d+)/dia");
        assertTrue(html.contains("id=\"janelaMoverDia\"") && html.contains("name=\"atalho\" value=\"amanha\""),
                "a tela não tem a janela de mover de dia");

        String rota = "/planejamento/atividades/" + id + "/dia";

        try (Response r = postar(rota, sessao, BASE_URL, null, "dia", QUINTA_2030)) {
            assertEquals(302, r.code());
            assertTrue(r.header("Location").endsWith(SEMANA_2030 + QUINTA_2030), r.header("Location"));
        }
        String nova = abrir("planejamento?semana=2030-03-11&dia=" + QUINTA_2030, sessao);
        assertTrue(nova.contains("Atividade que ficou para tras") && nova.contains("Atividade movida para"),
                "a atividade não foi para o dia novo");
        assertFalse(abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessao)
                .contains("Atividade que ficou para tras"));

        // o atalho "amanhã" vale mais do que a data do campo
        try (Response r = postar(rota, sessao, BASE_URL, null, "atalho", "amanha", "dia", QUINTA_2030)) {
            assertEquals(302, r.code());
            assertTrue(r.header("Location").endsWith("dia=" + Agora.hoje().plusDays(1)), r.header("Location"));
        }

        // dia que já passou: recusado, a atividade continua onde está
        try (Response r = postar(rota, sessao, BASE_URL, null, "dia", "2020-01-01",
                "semana", "2030-03-11", "selecionado", QUINTA_2030)) {
            assertEquals(302, r.code());
        }
        assertTrue(abrir("planejamento?semana=" + Agora.hoje().with(java.time.DayOfWeek.MONDAY)
                + "&dia=" + Agora.hoje().plusDays(1), sessao).contains("Esse dia já passou"));

        try (Response r = postar(rota, sessaoOutra, BASE_URL, null, "dia", QUARTA_2030)) {
            assertEquals(404, r.code());
        }
    }

    @Test
    @DisplayName("Ninguém mexe na atividade de outra pessoa (404), nem sem login, nem a partir de outro site")
    void planejamentoProtegido() throws Exception {
        String sessaoAna = entrar(fabrica.criarUsuarioAutenticado());
        String sessaoBia = entrar(fabrica.criarUsuarioAutenticado());

        criarAtividade(sessaoAna, "Segredo da Ana", QUARTA_2030);
        String id = primeiro(abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessaoAna),
                "/planejamento/atividades/(\\d+)/concluir");

        for (String acao : new String[]{"concluir", "editar", "excluir"}) {
            try (Response r = postar("/planejamento/atividades/" + id + "/" + acao, sessaoBia, BASE_URL, null,
                    "titulo", "Invasão", "dia", QUARTA_2030, "feita", "true")) {
                assertEquals(404, r.code(), acao + " na atividade de outra pessoa");
            }
        }

        try (Response r = postar("/planejamento/atividades/" + id + "/excluir", null, BASE_URL, null)) {
            assertTrue(r.code() == 302 || r.code() == 401, "sem login: " + r.code());
        }
        try (Response r = postar("/planejamento/atividades/" + id + "/excluir", sessaoAna,
                "https://site-malicioso.example", null)) {
            assertTrue(r.code() >= 400, "outro site: " + r.code());
        }

        String daAna = abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessaoAna);
        assertTrue(daAna.contains("Segredo da Ana") && !daAna.contains("Invasão"));
        assertFalse(abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessaoBia).contains("Segredo da Ana"));
    }

    @Test
    @DisplayName("O planejamento pede login")
    void planejamentoSemLogin() throws Exception {
        Request pedido = new Request.Builder().url(BASE_URL + "/planejamento").header("Accept", "text/html").build();

        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(302, r.code());
            assertTrue(r.header("Location").contains("/login"));
        }
    }

    @Test
    @DisplayName("Título com tags aparece escrito como texto, sem virar HTML (sem injeção)")
    void planejamentoEscapaOTitulo() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        criarAtividade(sessao, "<script>alert(1)</script>", QUARTA_2030);

        String html = abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessao);
        assertFalse(html.contains("<script>alert(1)</script>"), "o título virou HTML");
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"));
    }

    @Test
    @DisplayName("Datas estragadas na tela não dão erro: ela cai na semana de hoje")
    void planejamentoComDatasInvalidas() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        for (String consulta : new String[]{"?semana=abc&dia=xyz", "?semana=2030-13-45", "?dia=2030-03-13", "?semana="}) {
            assertTrue(abrir("planejamento" + consulta, sessao).contains("Minha semana"), consulta);
        }
    }

    @Test
    @DisplayName("Título vazio volta para a tela com a mensagem de erro, sem criar nada")
    void planejamentoMostraErroDeValidacao() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        try (Response r = postar("/planejamento/atividades", sessao, BASE_URL, null,
                "titulo", "   ", "dia", QUARTA_2030, "semana", "2030-03-11", "selecionado", QUARTA_2030)) {
            assertEquals(302, r.code());
            assertTrue(r.header("Location").endsWith(SEMANA_2030 + QUARTA_2030), r.header("Location"));
        }

        String html = abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessao);
        assertTrue(html.contains("Informe o título da atividade."));
        assertTrue(html.contains("Nada planejado para este dia."));

        // A mensagem é lida uma vez só.
        assertFalse(abrir("planejamento?semana=2030-03-11&dia=" + QUARTA_2030, sessao).contains("Informe o título da atividade."));
    }

    // ------------------------------------------------- planejamento: parte B

    private static final String SEMANA_ANTERIOR_2030 = "2030-03-06";

    private String criarAtividadeSemHorario(String sessao, String titulo, String dia) throws Exception {
        try (Response r = postar("/planejamento/atividades", sessao, BASE_URL, null, "titulo", titulo, "dia", dia)) {
            assertEquals(302, r.code());
            return r.header("Location");
        }
    }

    private String paginaDoDia(String sessao, String dia) throws Exception {
        return abrir("planejamento?semana=" + dia + "&dia=" + dia, sessao);
    }

    /** O id da atividade com esse título: o último "…/atividades/ID/concluir" que aparece ANTES do título na página. */
    private static String idDaAtividade(String html, String titulo) {
        int posicaoDoTitulo = html.indexOf("<b>" + titulo + "</b>");
        assertTrue(posicaoDoTitulo >= 0, "atividade não aparece na tela: " + titulo);

        Matcher m = Pattern.compile("/planejamento/atividades/(\\d+)/concluir").matcher(html.substring(0, posicaoDoTitulo));
        String id = null;
        while (m.find()) {
            id = m.group(1);
        }
        assertTrue(id != null, "sem id para " + titulo);
        return id;
    }

    @Test
    @DisplayName("Etapas: adicionar, marcar (JSON, sem concluir a atividade), erro de nome vazio e excluir")
    void planejamentoEtapas() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        criarAtividade(sessao, "Estudar derivação", QUARTA_2030);
        String atividade = idDaAtividade(paginaDoDia(sessao, QUARTA_2030), "Estudar derivação");

        try (Response r = postar("/planejamento/atividades/" + atividade + "/etapas", sessao, BASE_URL, null,
                "titulo", "Ler o capítulo", "semana", "2030-03-11", "selecionado", QUARTA_2030)) {
            assertEquals(302, r.code());
            assertTrue(r.header("Location").endsWith("&abrir=" + atividade), "volta com as etapas abertas: " + r.header("Location"));
        }

        String html = paginaDoDia(sessao, QUARTA_2030);
        assertTrue(html.contains("Ler o capítulo"));
        assertTrue(html.contains("0 de 1 etapa"));
        String etapa = primeiro(html, "/planejamento/etapas/(\\d+)/concluir");

        try (Response r = postar("/planejamento/etapas/" + etapa + "/concluir", sessao, BASE_URL, "json", "feita", "true")) {
            assertEquals(200, r.code());
            String corpo = r.body().string();
            assertTrue(corpo.contains("\"concluida\":true"), corpo);
            assertTrue(corpo.contains("\"etapasFeitas\":1") && corpo.contains("\"etapasTotal\":1"), corpo);
        }

        html = paginaDoDia(sessao, QUARTA_2030);
        assertTrue(html.contains("1 de 1 etapa"));
        assertFalse(html.contains("plan-atividade--feita"), "marcar todas as etapas não conclui a atividade");

        // nome vazio: volta para a tela com a mensagem e nada é criado
        try (Response r = postar("/planejamento/atividades/" + atividade + "/etapas", sessao, BASE_URL, null,
                "titulo", "   ", "semana", "2030-03-11", "selecionado", QUARTA_2030)) {
            assertEquals(302, r.code());
        }
        html = paginaDoDia(sessao, QUARTA_2030);
        assertTrue(html.contains("Informe o nome da etapa."));
        assertTrue(html.contains("1 de 1 etapa"));

        try (Response r = postar("/planejamento/etapas/" + etapa + "/excluir", sessao, BASE_URL, null,
                "semana", "2030-03-11", "selecionado", QUARTA_2030)) {
            assertEquals(302, r.code());
        }
        html = paginaDoDia(sessao, QUARTA_2030);
        assertFalse(html.contains("Ler o capítulo"));
        assertFalse(html.contains("plan-etapa--feita"));
    }

    @Test
    @DisplayName("Ninguém mexe na etapa nem acrescenta etapa na atividade de outra pessoa (404)")
    void planejamentoEtapasProtegidas() throws Exception {
        String sessaoAna = entrar(fabrica.criarUsuarioAutenticado());
        String sessaoBia = entrar(fabrica.criarUsuarioAutenticado());

        criarAtividade(sessaoAna, "Da Ana", QUARTA_2030);
        String atividade = idDaAtividade(paginaDoDia(sessaoAna, QUARTA_2030), "Da Ana");
        try (Response r = postar("/planejamento/atividades/" + atividade + "/etapas", sessaoAna, BASE_URL, null,
                "titulo", "Etapa da Ana")) {
            assertEquals(302, r.code());
        }
        String etapa = primeiro(paginaDoDia(sessaoAna, QUARTA_2030), "/planejamento/etapas/(\\d+)/concluir");

        try (Response r = postar("/planejamento/atividades/" + atividade + "/etapas", sessaoBia, BASE_URL, null,
                "titulo", "Invasão")) {
            assertEquals(404, r.code(), "acrescentar etapa na atividade alheia");
        }
        for (String acao : new String[]{"concluir", "excluir"}) {
            try (Response r = postar("/planejamento/etapas/" + etapa + "/" + acao, sessaoBia, BASE_URL, null, "feita", "true")) {
                assertEquals(404, r.code(), acao + " na etapa alheia");
            }
        }
        try (Response r = postar("/planejamento/etapas/" + etapa + "/excluir", null, BASE_URL, null)) {
            assertTrue(r.code() == 302 || r.code() == 401, "sem login: " + r.code());
        }
        try (Response r = postar("/planejamento/etapas/" + etapa + "/excluir", sessaoAna, "https://site-malicioso.example", null)) {
            assertTrue(r.code() >= 400, "outro site: " + r.code());
        }

        String daAna = paginaDoDia(sessaoAna, QUARTA_2030);
        assertTrue(daAna.contains("Etapa da Ana") && !daAna.contains("Invasão") && !daAna.contains("plan-etapa--feita"));
    }

    @Test
    @DisplayName("Setas: sobe e desce atividades sem horário; atividade com horário e direção inventada são recusadas")
    void planejamentoMoverAtividades() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        criarAtividadeSemHorario(sessao, "Primeira", QUARTA_2030);
        criarAtividadeSemHorario(sessao, "Segunda", QUARTA_2030);
        criarAtividadeSemHorario(sessao, "Terceira", QUARTA_2030);
        criarAtividade(sessao, "Com horário", QUARTA_2030);

        String html = paginaDoDia(sessao, QUARTA_2030);
        assertTrue(html.indexOf("<b>Primeira</b>") < html.indexOf("<b>Segunda</b>")
                && html.indexOf("<b>Segunda</b>") < html.indexOf("<b>Terceira</b>"));
        assertTrue(html.indexOf("<b>Com horário</b>") < html.indexOf("<b>Primeira</b>"), "quem tem horário vem antes");

        String segunda = idDaAtividade(html, "Segunda");
        try (Response r = postar("/planejamento/atividades/" + segunda + "/mover", sessao, BASE_URL, null,
                "direcao", "subir", "semana", "2030-03-11", "selecionado", QUARTA_2030)) {
            assertEquals(302, r.code());
        }
        html = paginaDoDia(sessao, QUARTA_2030);
        assertTrue(html.indexOf("<b>Segunda</b>") < html.indexOf("<b>Primeira</b>"), "Segunda subiu");

        try (Response r = postar("/planejamento/atividades/" + segunda + "/mover", sessao, BASE_URL, null,
                "direcao", "descer", "semana", "2030-03-11", "selecionado", QUARTA_2030)) {
            assertEquals(302, r.code());
        }
        html = paginaDoDia(sessao, QUARTA_2030);
        assertTrue(html.indexOf("<b>Primeira</b>") < html.indexOf("<b>Segunda</b>"), "Segunda voltou");

        // com horário: recusado com mensagem; direção inventada: idem
        String comHorario = idDaAtividade(html, "Com horário");
        postar("/planejamento/atividades/" + comHorario + "/mover", sessao, BASE_URL, null,
                "direcao", "subir", "semana", "2030-03-11", "selecionado", QUARTA_2030).close();
        assertTrue(paginaDoDia(sessao, QUARTA_2030).contains("Só atividades sem horário podem mudar de lugar"));

        postar("/planejamento/atividades/" + segunda + "/mover", sessao, BASE_URL, null,
                "direcao", "diagonal", "semana", "2030-03-11", "selecionado", QUARTA_2030).close();
        assertTrue(paginaDoDia(sessao, QUARTA_2030).contains("Direção inválida."));
    }

    @Test
    @DisplayName("Ninguém move a atividade de outra pessoa (404)")
    void planejamentoMoverProtegido() throws Exception {
        String sessaoAna = entrar(fabrica.criarUsuarioAutenticado());
        String sessaoBia = entrar(fabrica.criarUsuarioAutenticado());

        criarAtividadeSemHorario(sessaoAna, "Da Ana", QUARTA_2030);
        String id = idDaAtividade(paginaDoDia(sessaoAna, QUARTA_2030), "Da Ana");

        try (Response r = postar("/planejamento/atividades/" + id + "/mover", sessaoBia, BASE_URL, null, "direcao", "subir")) {
            assertEquals(404, r.code());
        }
    }

    @Test
    @DisplayName("Copiar a semana anterior: leva atividade e etapas (desmarcadas), avisa o resultado e não duplica")
    void planejamentoCopiarSemana() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        // semana anterior: 4 a 10 de março de 2030; a quarta-feira é o dia 6
        criarAtividade(sessao, "Estudar derivação", SEMANA_ANTERIOR_2030);
        String atividade = idDaAtividade(paginaDoDia(sessao, SEMANA_ANTERIOR_2030), "Estudar derivação");
        postar("/planejamento/atividades/" + atividade + "/etapas", sessao, BASE_URL, null, "titulo", "Ler o capítulo").close();
        String etapa = primeiro(paginaDoDia(sessao, SEMANA_ANTERIOR_2030), "/planejamento/etapas/(\\d+)/concluir");
        postar("/planejamento/etapas/" + etapa + "/concluir", sessao, BASE_URL, "json", "feita", "true").close();
        postar("/planejamento/atividades/" + atividade + "/concluir", sessao, BASE_URL, "json", "feita", "true").close();

        // a semana de 11 a 17 ainda está vazia
        assertTrue(paginaDoDia(sessao, QUARTA_2030).contains("Nada planejado para este dia."));

        try (Response r = postar("/planejamento/copiar-semana", sessao, BASE_URL, null, "semana", "2030-03-11")) {
            assertEquals(302, r.code());
            assertTrue(r.header("Location").endsWith("/planejamento?semana=2030-03-11"), r.header("Location"));
        }

        String html = paginaDoDia(sessao, QUARTA_2030);
        assertTrue(html.contains("1 atividade copiada."), "aviso da cópia");
        assertTrue(html.contains("Estudar derivação"), "a atividade veio para a quarta seguinte");
        assertTrue(html.contains("0 de 1 etapa"), "a etapa veio, desmarcada");
        assertFalse(html.contains("plan-atividade--feita"), "a cópia não vem como feita");
        assertFalse(html.contains("plan-etapa--feita"));

        // a original continua intacta e feita
        assertTrue(paginaDoDia(sessao, SEMANA_ANTERIOR_2030).contains("plan-atividade--feita"));

        // apertar de novo não duplica
        postar("/planejamento/copiar-semana", sessao, BASE_URL, null, "semana", "2030-03-11").close();
        html = paginaDoDia(sessao, QUARTA_2030);
        assertTrue(html.contains("Nenhuma atividade copiada. 1 já existia e não foi repetida."), "segunda vez");
        assertEquals(1, html.split("<b>Estudar derivação</b>", -1).length - 1);
    }

    @Test
    @DisplayName("Copiar semana sem nada na anterior só avisa; pede login e não aceita outro site")
    void planejamentoCopiarSemanaVaziaEProtegida() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        postar("/planejamento/copiar-semana", sessao, BASE_URL, null, "semana", "2030-03-11").close();
        assertTrue(paginaDoDia(sessao, QUARTA_2030).contains("A semana anterior não tem nenhuma atividade para copiar."));

        try (Response r = postar("/planejamento/copiar-semana", null, BASE_URL, null, "semana", "2030-03-11")) {
            assertTrue(r.code() == 302 || r.code() == 401, "sem login: " + r.code());
        }
        try (Response r = postar("/planejamento/copiar-semana", sessao, "https://site-malicioso.example", null,
                "semana", "2030-03-11")) {
            assertTrue(r.code() >= 400, "outro site: " + r.code());
        }
    }

    // ------------------------------------------------------------ cronômetro

    private String paginaDoCronometro(String sessao) throws Exception {
        return abrir("cronometro", sessao);
    }

    private String estadoDoCronometro(String sessao) throws Exception {
        Request pedido = new Request.Builder()
                .url(BASE_URL + "/cronometro/estado")
                .header("Cookie", sessao)
                .header("Accept", "application/json")
                .build();

        try (Response r = semRedirecionar.newCall(pedido).execute()) {
            assertEquals(200, r.code());
            return r.body().string();
        }
    }

    private void acaoDoCronometro(String sessao, String acao, String... campos) throws Exception {
        try (Response r = postar("/cronometro/" + acao, sessao, BASE_URL, null, campos)) {
            assertEquals(302, r.code(), "/cronometro/" + acao);
            assertTrue(r.header("Location").endsWith("/cronometro"), r.header("Location"));
        }
    }

    @Test
    @DisplayName("A tela do cronômetro abre e oferece os três modos (sem nada ligado)")
    void cronometroOferecaOsModos() throws Exception {
        String html = paginaDoCronometro(entrar(fabrica.criarUsuarioAutenticado()));

        assertTrue(html.contains("Hora de estudar"));
        for (String modo : new String[]{"LIVRE", "REGRESSIVA", "POMODORO"}) {
            assertTrue(html.contains("value=\"" + modo + "\""), "falta o modo " + modo);
        }
        assertFalse(html.contains("data-crono"), "sem cronômetro ligado, não há relógio");
        assertTrue(html.contains("Nenhuma sessão encerrada hoje."));
        assertTrue(html.contains("/js/cronometro.js") && html.contains("/css/cronometro.css"));
    }

    @Test
    @DisplayName("Ciclo completo: iniciar, pausar, continuar, não aceitar um segundo, e encerrar (menos de 1 minuto não guarda)")
    void cronometroCicloCompleto() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        acaoDoCronometro(sessao, "iniciar", "modo", "LIVRE");

        String html = paginaDoCronometro(sessao);
        assertTrue(html.contains("data-crono"));
        assertTrue(html.contains("data-modo=\"LIVRE\"") && html.contains("data-sentido=\"sobe\""));
        assertTrue(html.contains("data-rodando=\"true\""));
        assertTrue(html.contains("action=\"/cronometro/pausar\""));

        String estado = estadoDoCronometro(sessao);
        assertTrue(estado.contains("\"ativa\":true") && estado.contains("\"modo\":\"LIVRE\"") && estado.contains("\"rodando\":true"), estado);

        // só um por vez
        acaoDoCronometro(sessao, "iniciar", "modo", "LIVRE");
        assertTrue(paginaDoCronometro(sessao).contains("Já existe um cronômetro em andamento"));

        acaoDoCronometro(sessao, "pausar");
        html = paginaDoCronometro(sessao);
        assertTrue(html.contains("Pausado") && html.contains("action=\"/cronometro/retomar\""));
        assertTrue(html.contains("data-rodando=\"false\""));
        assertTrue(estadoDoCronometro(sessao).contains("\"rodando\":false"));

        // pausar duas vezes seguidas não dá erro nem estraga
        acaoDoCronometro(sessao, "pausar");
        assertFalse(paginaDoCronometro(sessao).contains("mensagem-erro"));

        acaoDoCronometro(sessao, "retomar");
        assertTrue(paginaDoCronometro(sessao).contains("action=\"/cronometro/pausar\""));

        acaoDoCronometro(sessao, "finalizar");
        html = paginaDoCronometro(sessao);
        assertTrue(html.contains("Menos de 1 minuto de estudo: a sessão não foi guardada."));
        assertFalse(html.contains("data-crono"));
        assertTrue(estadoDoCronometro(sessao).contains("\"ativa\":false"));

        // depois de encerrar, dá para começar outro
        acaoDoCronometro(sessao, "iniciar", "modo", "LIVRE");
        assertTrue(paginaDoCronometro(sessao).contains("data-crono"));
    }

    @Test
    @DisplayName("Regressiva e Pomodoro: a tela mostra a configuração, o sentido do relógio e a fase")
    void cronometroRegressivaEPomodoro() throws Exception {
        String regressiva = entrar(fabrica.criarUsuarioAutenticado());
        acaoDoCronometro(regressiva, "iniciar", "modo", "REGRESSIVA", "minutos", "30");

        String html = paginaDoCronometro(regressiva);
        assertTrue(html.contains("data-sentido=\"desce\""));
        assertTrue(html.contains("regressiva de 30 min"));
        assertTrue(Pattern.compile("data-relogio[^>]*>\\s*(30:00|29:5\\d)\\s*<").matcher(html).find(), "mostra o tempo escolhido");

        String pomodoro = entrar(fabrica.criarUsuarioAutenticado());
        acaoDoCronometro(pomodoro, "iniciar", "modo", "POMODORO", "foco", "50", "pausa", "10");

        html = paginaDoCronometro(pomodoro);
        assertTrue(html.contains("50 min de foco e 10 de pausa"));
        assertTrue(html.contains("data-fase=\"FOCO\"") && html.contains("ciclo 1"));
        assertTrue(estadoDoCronometro(pomodoro).contains("\"fase\":\"FOCO\""));
    }

    @Test
    @DisplayName("Dados inválidos voltam para a tela com a mensagem e nada é ligado")
    void cronometroValidacoes() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        String[][] casos = {
                {"Escolha o modo do cronômetro.", "modo", ""},
                {"Modo inválido.", "modo", "DIAGONAL"},
                {"O tempo da regressiva deve ser de 1 a 720 minutos.", "modo", "REGRESSIVA", "minutos", "0"},
                {"O tempo da regressiva deve ser de 1 a 720 minutos.", "modo", "REGRESSIVA", "minutos", "721"},
                {"O tempo da regressiva deve ser de 1 a 720 minutos.", "modo", "REGRESSIVA"},
                {"O foco do pomodoro deve ser de 1 a 180 minutos.", "modo", "POMODORO", "foco", "999", "pausa", "5"},
                {"A pausa do pomodoro deve ser de 1 a 60 minutos.", "modo", "POMODORO", "foco", "25", "pausa", "0"},
                {"Informe os minutos com números inteiros.", "modo", "REGRESSIVA", "minutos", "abc"},
                {"Disciplina inválida.", "modo", "LIVRE", "disciplinaId", "99999999"},
        };

        for (String[] caso : casos) {
            acaoDoCronometro(sessao, "iniciar", java.util.Arrays.copyOfRange(caso, 1, caso.length));

            String html = paginaDoCronometro(sessao);
            assertTrue(html.contains(caso[0]), "esperava: " + caso[0]);
            assertFalse(html.contains("data-crono"), "não podia ligar com: " + caso[0]);
        }

        // a mensagem é lida uma vez só
        assertFalse(paginaDoCronometro(sessao).contains("mensagem-erro"));
    }

    @Test
    @DisplayName("Cada pessoa tem o seu cronômetro: o da Ana não aparece nem é mexido pela Bia")
    void cronometroIsoladoPorPessoa() throws Exception {
        String ana = entrar(fabrica.criarUsuarioAutenticado());
        String bia = entrar(fabrica.criarUsuarioAutenticado());

        acaoDoCronometro(ana, "iniciar", "modo", "LIVRE");

        assertTrue(estadoDoCronometro(bia).contains("\"ativa\":false"));
        assertFalse(paginaDoCronometro(bia).contains("data-crono"));

        acaoDoCronometro(bia, "pausar");
        assertTrue(paginaDoCronometro(bia).contains("Não há cronômetro em andamento."));
        acaoDoCronometro(bia, "finalizar");
        assertTrue(paginaDoCronometro(bia).contains("Não há cronômetro em andamento."));

        // a Bia pode ter o dela ao mesmo tempo
        acaoDoCronometro(bia, "iniciar", "modo", "LIVRE");
        assertTrue(paginaDoCronometro(bia).contains("data-crono"));

        // o da Ana continua rodando, intacto
        assertTrue(estadoDoCronometro(ana).contains("\"rodando\":true"));
    }

    @Test
    @DisplayName("O cronômetro pede login e não aceita pedido de outro site")
    void cronometroProtegido() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        for (String caminho : new String[]{"/cronometro", "/cronometro/estado"}) {
            Request pedido = new Request.Builder().url(BASE_URL + caminho).header("Accept", "text/html").build();

            try (Response r = semRedirecionar.newCall(pedido).execute()) {
                assertEquals(302, r.code(), caminho);
                assertTrue(r.header("Location").contains("/login"), r.header("Location"));
            }
        }

        for (String acao : new String[]{"iniciar", "pausar", "retomar", "finalizar"}) {
            try (Response r = postar("/cronometro/" + acao, null, BASE_URL, null, "modo", "LIVRE")) {
                assertTrue(r.code() == 302 || r.code() == 401, "sem login em " + acao + ": " + r.code());
            }
            try (Response r = postar("/cronometro/" + acao, sessao, "https://site-malicioso.example", null, "modo", "LIVRE")) {
                assertTrue(r.code() >= 400, "outro site em " + acao + ": " + r.code());
            }
        }

        assertFalse(paginaDoCronometro(sessao).contains("data-crono"), "nada pode ter sido ligado");
    }

    @Test
    @DisplayName("Dois 'iniciar' ao mesmo tempo: só um cronômetro nasce (o banco garante)")
    void cronometroCorridaDeIniciar() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
        java.util.concurrent.CountDownLatch largada = new java.util.concurrent.CountDownLatch(1);

        try {
            java.util.concurrent.Callable<Integer> iniciar = () -> {
                largada.await();
                try (Response r = postar("/cronometro/iniciar", sessao, BASE_URL, null, "modo", "LIVRE")) {
                    return r.code();
                }
            };

            java.util.concurrent.Future<Integer> a = pool.submit(iniciar);
            java.util.concurrent.Future<Integer> b = pool.submit(iniciar);
            largada.countDown();

            assertEquals(302, a.get(), "nenhum dos dois pode virar erro 500");
            assertEquals(302, b.get(), "nenhum dos dois pode virar erro 500");
        } finally {
            pool.shutdownNow();
        }

        // se tivessem nascido dois, o segundo ficaria ligado depois de encerrar o primeiro
        paginaDoCronometro(sessao);
        acaoDoCronometro(sessao, "finalizar");
        assertTrue(estadoDoCronometro(sessao).contains("\"ativa\":false"), "sobrou um cronômetro: nasceram dois");
    }

    // --------------------------------------------- estudar pela atividade

    private String idDaAtividadeNaTela(String sessao, String titulo) throws Exception {
        return idDaAtividade(paginaDoDia(sessao, QUARTA_2030), titulo);
    }

    @Test
    @DisplayName("Começar a estudar: o Planejamento leva ao Cronômetro já preenchido, e ao encerrar a pessoa decide se conclui")
    void estudarPelaAtividade() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        criarAtividade(sessao, "Estudar derivação", QUARTA_2030); // 14:00 por 90 minutos
        String id = idDaAtividadeNaTela(sessao, "Estudar derivação");

        // o botão aparece na atividade pendente
        String plano = paginaDoDia(sessao, QUARTA_2030);
        assertTrue(plano.contains("href=\"/cronometro?atividade=" + id + "\""), "falta o botão Começar a estudar");
        assertTrue(plano.contains("Começar a estudar"));

        // o Cronômetro chega preenchido: atividade, hidden e a Regressiva com a duração planejada
        String tela = abrir("cronometro?atividade=" + id, sessao);
        assertTrue(tela.contains("Estudando:") && tela.contains("Estudar derivação"));
        assertTrue(tela.contains("name=\"atividadeId\"") && tela.contains("value=\"" + id + "\""));
        assertTrue(Pattern.compile("id=\"modoRegressiva\"[^>]*checked", Pattern.DOTALL).matcher(tela).find(),
                "com duração planejada, vem a Regressiva marcada");
        assertTrue(Pattern.compile("id=\"cronoMinutos\"[^>]*value=\"90\"", Pattern.DOTALL).matcher(tela).find(),
                "com os 90 minutos da atividade");

        acaoDoCronometro(sessao, "iniciar", "modo", "LIVRE", "atividadeId", id);

        String ligado = paginaDoCronometro(sessao);
        assertTrue(ligado.contains("data-crono") && ligado.contains("Estudando:") && ligado.contains("Estudar derivação"));
        assertTrue(ligado.contains("Encerrar e concluir a atividade") && ligado.contains("Encerrar e deixar pendente"));
        assertTrue(ligado.contains("name=\"concluir\" value=\"true\"") && ligado.contains("name=\"concluir\" value=\"false\""));

        // com um cronômetro ligado, não dá para começar outro estudo
        assertTrue(abrir("cronometro?atividade=" + id, sessao).contains("Encerre-o antes de estudar outra atividade."));

        // DEIXAR PENDENTE: a atividade segue pendente
        acaoDoCronometro(sessao, "finalizar", "concluir", "false");
        assertTrue(paginaDoCronometro(sessao).contains("Atividade &quot;Estudar derivação&quot; continua pendente."));
        plano = paginaDoDia(sessao, QUARTA_2030);
        assertFalse(plano.contains("plan-atividade--feita"));
        assertTrue(plano.contains("href=\"/cronometro?atividade=" + id + "\""));

        // CONCLUIR: a atividade vira feita e perde o botão
        acaoDoCronometro(sessao, "iniciar", "modo", "LIVRE", "atividadeId", id);
        acaoDoCronometro(sessao, "finalizar", "concluir", "true");
        assertTrue(paginaDoCronometro(sessao).contains("Atividade &quot;Estudar derivação&quot; concluída."));

        plano = paginaDoDia(sessao, QUARTA_2030);
        assertTrue(plano.contains("plan-atividade--feita"), "a atividade deveria estar concluída");
        assertFalse(plano.contains("href=\"/cronometro?atividade=" + id + "\""), "concluída não tem mais o botão");

        // e não dá para estudar uma atividade concluída
        assertTrue(abrir("cronometro?atividade=" + id, sessao).contains("não está disponível para estudar"));
        acaoDoCronometro(sessao, "iniciar", "modo", "LIVRE", "atividadeId", id);
        assertTrue(paginaDoCronometro(sessao).contains("Essa atividade já está concluída."));
    }

    @Test
    @DisplayName("Sessão sem atividade tem um botão Encerrar só, e encerrar com 'concluir' não mexe em nada")
    void encerrarSemAtividade() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        acaoDoCronometro(sessao, "iniciar", "modo", "LIVRE");

        String html = paginaDoCronometro(sessao);
        assertTrue(html.contains("Encerrar"));
        assertFalse(html.contains("Encerrar e concluir a atividade"));
        assertFalse(html.contains("Encerrar e deixar pendente"));

        acaoDoCronometro(sessao, "finalizar", "concluir", "true");
        String depois = paginaDoCronometro(sessao);
        assertTrue(depois.contains("Menos de 1 minuto de estudo: a sessão não foi guardada."));
        assertFalse(depois.contains("Atividade &quot;"));
    }

    @Test
    @DisplayName("Atividade de outra pessoa, inventada ou com id estragado: recusada, e nada é ligado")
    void estudarAtividadeInvalida() throws Exception {
        String ana = entrar(fabrica.criarUsuarioAutenticado());
        String bia = entrar(fabrica.criarUsuarioAutenticado());

        criarAtividade(ana, "Da Ana", QUARTA_2030);
        String idDaAna = idDaAtividadeNaTela(ana, "Da Ana");

        // a Bia abre o endereço da atividade da Ana: não aparece nada preenchido
        String tela = abrir("cronometro?atividade=" + idDaAna, bia);
        assertTrue(tela.contains("não está disponível para estudar"));
        assertFalse(tela.contains("Da Ana"));
        assertFalse(tela.contains("name=\"atividadeId\""));

        for (String atividadeId : new String[]{idDaAna, "999999999"}) {
            acaoDoCronometro(bia, "iniciar", "modo", "LIVRE", "atividadeId", atividadeId);
            assertTrue(paginaDoCronometro(bia).contains("Atividade inválida."), atividadeId);
            assertFalse(paginaDoCronometro(bia).contains("data-crono"));
        }

        acaoDoCronometro(bia, "iniciar", "modo", "LIVRE", "atividadeId", "abc");
        assertTrue(paginaDoCronometro(bia).contains("Atividade inválida."));

        // endereço estragado não derruba a tela
        assertTrue(abrir("cronometro?atividade=xyz", bia).contains("Hora de estudar"));
    }

    @Test
    @DisplayName("Apagar a atividade no meio do estudo: o cronômetro segue, com o botão Encerrar simples")
    void apagarAtividadeNoMeioDoEstudo() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());
        criarAtividade(sessao, "Vai sumir", QUARTA_2030);
        String id = idDaAtividadeNaTela(sessao, "Vai sumir");

        acaoDoCronometro(sessao, "iniciar", "modo", "LIVRE", "atividadeId", id);
        assertTrue(paginaDoCronometro(sessao).contains("Encerrar e concluir a atividade"));

        postar("/planejamento/atividades/" + id + "/excluir", sessao, BASE_URL, null,
                "semana", "2030-03-11", "selecionado", QUARTA_2030).close();

        String html = paginaDoCronometro(sessao);
        assertTrue(html.contains("data-crono"), "o cronômetro continua");
        assertFalse(html.contains("Encerrar e concluir a atividade"));

        acaoDoCronometro(sessao, "finalizar", "concluir", "true");
        assertFalse(paginaDoCronometro(sessao).contains("mensagem-erro"));
    }

    // ------------------------------------------ progresso: tempo de estudo

    private String paginaDoProgresso(String sessao, String semana) throws Exception {
        return abrir("progresso" + (semana == null ? "" : "?semana=" + semana), sessao);
    }

    private static void assertNumero(String html, String rotulo, String valor) {
        assertTrue(Pattern.compile("<small>" + rotulo + "</small>\\s*<strong[^>]*>" + Pattern.quote(valor) + "</strong>",
                Pattern.DOTALL).matcher(html).find(), "esperava " + rotulo + " = " + valor);
    }

    @Test
    @DisplayName("Progresso mostra o Tempo de estudo da semana: planejado, cumprido, dia a dia, disciplinas e últimas 8 semanas")
    void progressoTempoDeEstudo() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        criarAtividade(sessao, "Estudar derivação", QUARTA_2030);   // 14:00 por 90 minutos
        try (Response r = postar("/planejamento/atividades", sessao, BASE_URL, null,
                "titulo", "Revisar", "dia", QUARTA_2030, "duracaoMin", "30")) {
            assertEquals(302, r.code());
        }

        String html = paginaDoProgresso(sessao, "2030-03-11");

        assertTrue(html.contains("id=\"tempo-de-estudo\"") && html.contains("Tempo de estudo"));
        assertTrue(html.contains("11 a 17 de março"));
        assertNumero(html, "Planejado", "2h");
        assertNumero(html, "Estudado", "0min");
        assertNumero(html, "Cumprido", "0%");

        // navegação entre semanas, voltando sempre para a seção
        assertTrue(html.contains("href=\"/progresso?semana=2030-03-04#tempo-de-estudo\""));
        assertTrue(html.contains("href=\"/progresso?semana=2030-03-18#tempo-de-estudo\""));
        assertTrue(html.contains("Esta semana"), "outra semana oferece o atalho para a de hoje");

        // gráficos de colunas: 7 dias + 8 semanas = 15 colunas; a quarta é a única com planejado (a caixa tracejada)
        Matcher colunas = Pattern.compile("class=\"est-coluna[ \"]").matcher(html);
        int quantas = 0;
        while (colunas.find()) {
            quantas++;
        }
        assertEquals(15, quantas);
        assertEquals(2, html.split("class=\"est-caixa\"", -1).length - 1,
                "duas caixas de planejado: a quarta (gráfico dos dias) e a semana mostrada (gráfico das semanas)");
        assertTrue(html.contains("QUA 13: planejado 2h, estudado —"), "a quarta tem 2h planejadas e nada estudado");
        assertFalse(html.contains("class=\"est-cheio\""), "ninguém estudou: nenhuma parte cheia");

        // a régua do gráfico dos dias vai até 2h (a quarta tem 2h): 0, 30min, 1h, 1h30 e 2h
        for (String marca : new String[]{">30min<", ">1h<", ">1h30<", ">2h<"}) {
            assertTrue(html.contains(marca), "falta a marca " + marca + " na régua");
        }

        assertTrue(html.contains("Nenhuma sessão de estudo encerrada nesta semana."));
        assertTrue(html.contains("Constância") && html.contains("0</span> de 7 dias"));
        assertTrue(html.contains("Sequência atual:") && html.contains("nenhuma"));

        // últimas 8 semanas, cada uma levando à sua semana, e a mostrada destacada
        assertEquals(8, html.split("est-rotulo--link", -1).length - 1);
        assertTrue(html.contains("href=\"/progresso?semana=2030-02-18#tempo-de-estudo\""), "a mais antiga: 7 semanas antes");
    }

    @Test
    @DisplayName("Sem a semana no endereço, ou com ela estragada, a tela mostra a semana de hoje (sem erro)")
    void progressoSemanaInvalida() throws Exception {
        String sessao = entrar(fabrica.criarUsuarioAutenticado());

        for (String semana : new String[]{null, "abc", "2030-13-45", "", "31/12/2030"}) {
            String html = paginaDoProgresso(sessao, semana);

            assertTrue(html.contains("Tempo de estudo"), String.valueOf(semana));
            assertFalse(html.contains("href=\"/progresso#tempo-de-estudo\""),
                    "é a semana de hoje: não precisa do atalho 'Esta semana'");
        }
    }

    @Test
    @DisplayName("Cada pessoa vê só o próprio planejamento no Tempo de estudo, e sem dados a tela explica o que fazer")
    void progressoIsoladoPorPessoa() throws Exception {
        String ana = entrar(fabrica.criarUsuarioAutenticado());
        String bia = entrar(fabrica.criarUsuarioAutenticado());

        criarAtividade(ana, "Da Ana", QUARTA_2030);

        assertNumero(paginaDoProgresso(ana, "2030-03-11"), "Planejado", "1h 30min");

        String daBia = paginaDoProgresso(bia, "2030-03-11");
        assertNumero(daBia, "Planejado", "0min");
        assertTrue(daBia.contains("Ainda não há planejamento nem estudo nesta semana."));
        assertTrue(daBia.contains("href=\"/planejamento\"") && daBia.contains("href=\"/cronometro\""));
        assertFalse(daBia.contains("Da Ana"));
    }

    // ------------------------------------- tarefas ligadas ao planejamento

    /** A tarefa criada por criarTarefaSimples vence em 10/01/2030 (quinta); a semana dela começa em 07/01. */
    private static final String SEMANA_DA_TAREFA = "2030-01-07";
    private static final String PRAZO_DA_TAREFA = "2030-01-10";
    private static final String DIA_DE_PLANEJAR = "2030-01-08";

    private String semanaDaTarefa(String sessao, String dia) throws Exception {
        return abrir("planejamento?semana=" + SEMANA_DA_TAREFA + "&dia=" + dia, sessao);
    }

    private void planejarTarefa(String sessao, long tarefa, String titulo, String dia) throws Exception {
        try (Response r = postar("/planejamento/atividades", sessao, BASE_URL, null,
                "titulo", titulo, "dia", dia, "duracaoMin", "60", "tarefaId", String.valueOf(tarefa))) {
            assertEquals(302, r.code());
        }
    }

    @Test
    @DisplayName("Planejar uma tarefa: botão em Tarefas, prazo na semana, atividade ligada e 'Planejada para'")
    void planejarUmaTarefa() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long tarefa = criarTarefaSimples(usuario.getToken(), "Trabalho de Cálculo");

        // na tela de Tarefas: o botão, a janela e nenhuma marca de "planejada"
        String lista = abrir("tarefas", sessao);
        assertTrue(lista.contains("title=\"Planejar esta tarefa\""));
        assertTrue(lista.contains("id=\"janelaPlanejarTarefa\""));
        assertTrue(lista.contains("data-campo-tarefa-id=\"" + tarefa + "\""));
        assertFalse(lista.contains("Planejada para"));

        // no Planejamento: o prazo aparece no dia da entrega, com o marcador na faixa dos dias
        String semana = semanaDaTarefa(sessao, PRAZO_DA_TAREFA);
        assertTrue(semana.contains("Prazos de entrega neste dia") && semana.contains("Trabalho de Cálculo"));
        assertTrue(semana.contains("plan-dia__prazo"), "marcador de prazo no dia");
        assertFalse(semana.contains("planejada para"));

        // planejar: a atividade nasce no dia escolhido, ligada à tarefa
        planejarTarefa(sessao, tarefa, "Pesquisar fontes", DIA_DE_PLANEJAR);

        String diaPlanejado = semanaDaTarefa(sessao, DIA_DE_PLANEJAR);
        assertTrue(diaPlanejado.contains("Pesquisar fontes"));
        assertTrue(diaPlanejado.contains("Tarefa · entrega 10/01"), "a atividade mostra de qual tarefa veio");

        // o prazo agora diz para quando foi planejada, e a lista de tarefas também
        assertTrue(semanaDaTarefa(sessao, PRAZO_DA_TAREFA).contains("planejada para"));
        assertTrue(semanaDaTarefa(sessao, PRAZO_DA_TAREFA).contains("08/01"));
        assertTrue(abrir("tarefas", sessao).contains("Planejada para 08/01"));
    }

    @Test
    @DisplayName("Editar a atividade mantém a ligação com a tarefa; concluir a tarefa tira o prazo e recusa novos planejamentos")
    void atividadeDaTarefaAoLongoDaVida() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long tarefa = criarTarefaSimples(usuario.getToken(), "Trabalho de Algoritmos");

        planejarTarefa(sessao, tarefa, "Escrever", DIA_DE_PLANEJAR);
        String id = idDaAtividade(semanaDaTarefa(sessao, DIA_DE_PLANEJAR), "Escrever");

        // editar o título não solta a atividade da tarefa
        try (Response r = postar("/planejamento/atividades/" + id + "/editar", sessao, BASE_URL, null,
                "titulo", "Escrever o relatório", "dia", DIA_DE_PLANEJAR, "duracaoMin", "90")) {
            assertEquals(302, r.code());
        }
        String editada = semanaDaTarefa(sessao, DIA_DE_PLANEJAR);
        assertTrue(editada.contains("Escrever o relatório") && editada.contains("Tarefa · entrega 10/01"));

        // concluir a tarefa: o prazo some do dia da entrega e a atividade avisa
        assertEquals(302, postarFormulario("/tarefas/" + tarefa + "/status", sessao, BASE_URL, "status", "CONCLUIDA"));

        String depois = semanaDaTarefa(sessao, PRAZO_DA_TAREFA);
        assertFalse(depois.contains("Prazos de entrega neste dia"), "tarefa concluída não é mais prazo");
        assertTrue(semanaDaTarefa(sessao, DIA_DE_PLANEJAR).contains("Tarefa · tarefa concluída"));
        assertFalse(abrir("tarefas", sessao).contains("title=\"Planejar esta tarefa\""), "concluída não tem o botão");

        // e não dá para planejar uma tarefa que já está concluída
        planejarTarefa(sessao, tarefa, "Outra tentativa", "2030-01-09");
        assertTrue(abrir("planejamento", sessao).contains("Essa tarefa já está concluída."));
        assertFalse(semanaDaTarefa(sessao, "2030-01-09").contains("Outra tentativa"));
    }

    @Test
    @DisplayName("Tarefa de outra pessoa, inventada ou com número estragado: recusada ('Tarefa inválida'), e nada é criado")
    void planejarTarefaInvalida() throws Exception {
        UsuarioAutenticadoTestData ana = fabrica.criarUsuarioAutenticado();
        UsuarioAutenticadoTestData bia = fabrica.criarUsuarioAutenticado();
        String sessaoBia = entrar(bia);
        long tarefaDaAna = criarTarefaSimples(ana.getToken(), "Da Ana");

        for (String tarefaId : new String[]{String.valueOf(tarefaDaAna), "999999999", "abc"}) {
            try (Response r = postar("/planejamento/atividades", sessaoBia, BASE_URL, null,
                    "titulo", "Invasão", "dia", DIA_DE_PLANEJAR, "tarefaId", tarefaId)) {
                assertEquals(302, r.code(), tarefaId);
            }

            assertTrue(abrir("planejamento", sessaoBia).contains("Tarefa inválida."), tarefaId);
        }

        assertFalse(semanaDaTarefa(sessaoBia, DIA_DE_PLANEJAR).contains("Invasão"), "nada foi criado");

        // o prazo e a tarefa da Ana não aparecem para a Bia
        String semanaDaBia = semanaDaTarefa(sessaoBia, PRAZO_DA_TAREFA);
        assertFalse(semanaDaBia.contains("Da Ana"));
        assertFalse(semanaDaBia.contains("Prazos de entrega neste dia"));
        assertFalse(abrir("tarefas", sessaoBia).contains("Da Ana"));
    }

    @Test
    @DisplayName("Apagar a tarefa mantém a atividade planejada, só sem a ligação")
    void apagarATarefaMantemAAtividade() throws Exception {
        UsuarioAutenticadoTestData usuario = fabrica.criarUsuarioAutenticado();
        String sessao = entrar(usuario);
        long tarefa = criarTarefaSimples(usuario.getToken(), "Vai ser apagada");

        planejarTarefa(sessao, tarefa, "Pesquisar", DIA_DE_PLANEJAR);
        assertTrue(semanaDaTarefa(sessao, DIA_DE_PLANEJAR).contains("Tarefa · entrega 10/01"));

        assertEquals(302, postarFormulario("/tarefas/" + tarefa + "/excluir", sessao, BASE_URL, null, null));

        String depois = semanaDaTarefa(sessao, DIA_DE_PLANEJAR);
        assertTrue(depois.contains("Pesquisar"), "a atividade continua");
        assertFalse(depois.contains("Tarefa · "), "mas sem a ligação com a tarefa");
    }
}
