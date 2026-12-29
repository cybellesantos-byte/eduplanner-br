package br.com.sistemaacademico.config;

import io.javalin.Javalin;
import io.javalin.rendering.template.JavalinThymeleaf;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * O tema de cor, com servidor real e o renderizador de produção.
 *
 * Telas de FORA (login): sempre a cor da identidade (azul), para todo mundo.
 * Telas de DENTRO (configuracoes): a cor guardada na sessão (copiada da conta no login), começando em azul.
 */
@DisplayName("Tema de cor: de fora é igual para todos, de dentro é a escolha da pessoa")
class TemaDeCorTest {

    private static Javalin app;
    private static String base;

    @BeforeAll
    static void subir() {
        app = Javalin.create(config -> {
            config.fileRenderer(new JavalinThymeleaf());

            config.routes.before(new TemaDeCor());

            Map<String, Object> modelo = new HashMap<>();
            modelo.put("titulo", "Teste");
            modelo.put("usuarioNome", "Maria");

            // Faz o papel do login: guarda a cor da conta na sessão.
            config.routes.get("/guardar-cor", ctx -> ctx.sessionAttribute(TemaDeCor.CHAVE_NA_SESSAO, ctx.queryParam("cor")));
            config.routes.get("/guardar-modo", ctx -> ctx.sessionAttribute(TemaDeCor.CHAVE_MODO_NA_SESSAO, ctx.queryParam("modo")));
            config.routes.get("/login", ctx -> ctx.render("templates/login.html", modelo));
            config.routes.get("/configuracoes", ctx -> ctx.render("templates/configuracoes.html", modelo));
        });

        app.start(0);
        base = "http://localhost:" + app.port();
    }

    @AfterAll
    static void parar() {
        app.stop();
    }

    private static String dataModo(String caminho, String modoNaSessao) throws Exception {
        HttpClient cliente = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .cookieHandler(new java.net.CookieManager())
                .build();

        if (modoNaSessao != null) {
            String param = java.net.URLEncoder.encode(modoNaSessao, java.nio.charset.StandardCharsets.UTF_8);
            cliente.send(HttpRequest.newBuilder(URI.create(base + "/guardar-modo?modo=" + param)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> r = cliente.send(
                HttpRequest.newBuilder(URI.create(base + caminho)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, r.statusCode());

        Matcher m = Pattern.compile("<html[^>]*data-modo=\"([^\"]*)\"").matcher(r.body());
        assertTrue(m.find(), "a tela não tem data-modo no html");
        return m.group(1);
    }

    private static String dataCor(String caminho, String corNaSessao) throws Exception {
        // Cliente novo por pedido, com seu próprio cookie de sessão.
        HttpClient cliente = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .cookieHandler(new java.net.CookieManager())
                .build();

        if (corNaSessao != null) {
            String param = java.net.URLEncoder.encode(corNaSessao, java.nio.charset.StandardCharsets.UTF_8);
            cliente.send(HttpRequest.newBuilder(URI.create(base + "/guardar-cor?cor=" + param)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> r = cliente.send(
                HttpRequest.newBuilder(URI.create(base + caminho)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(200, r.statusCode());

        Matcher m = Pattern.compile("<html[^>]*data-cor=\"([^\"]*)\"").matcher(r.body());
        assertTrue(m.find(), "a tela não tem data-cor no html");
        return m.group(1);
    }

    // ---------------------------------------------------------- as regras

    @Test
    @DisplayName("Os seis temas existem; a identidade (fora) e o padrão de dentro são o azul")
    void seisTemas() {
        assertEquals(6, TemaDeCor.VALIDOS.size());
        assertEquals("azul", TemaDeCor.IDENTIDADE);
        assertEquals("azul", TemaDeCor.PADRAO_INTERNO);
        assertTrue(TemaDeCor.VALIDOS.contains(TemaDeCor.IDENTIDADE));
        assertTrue(TemaDeCor.VALIDOS.contains(TemaDeCor.PADRAO_INTERNO));
    }

    @Test
    @DisplayName("As telas de dentro são exatamente as 14 da área logada")
    void telasInternas() {
        assertEquals(14, TemaDeCor.TELAS_INTERNAS.size());
        assertTrue(TemaDeCor.ehTelaInterna("/disciplinas/7"));
        assertTrue(TemaDeCor.ehTelaInterna("/disciplinas/historico"), "o Histórico também é da área logada");
        for (String tela : new String[]{"/dashboard", "/disciplinas", "/tarefas", "/anotacoes",
                "/metas", "/progresso", "/perfil", "/configuracoes", "/busca", "/notificacoes", "/planejamento", "/cronometro",
                "/fale-conosco", "/relatos"}) {
            assertTrue(TemaDeCor.ehTelaInterna(tela), tela);
        }
        for (String fora : new String[]{"/", "/login", "/cadastro", "/esqueci-senha", "/redefinir-senha",
                "/api/tarefas", "/css/tokens.css", "/usuarios", "/qualquer-coisa", "", null}) {
            assertFalse(TemaDeCor.ehTelaInterna(fora), String.valueOf(fora));
        }
    }

    @Test
    @DisplayName("paraCaminho(): fora é sempre azul (identidade); dentro é a escolha válida ou azul")
    void paraCaminho() {
        assertEquals("azul", TemaDeCor.paraCaminho("/login", "terracota"));
        assertEquals("azul", TemaDeCor.paraCaminho("/", null));
        assertEquals("azul", TemaDeCor.paraCaminho("/cadastro", "rosa"));
        assertEquals("terracota", TemaDeCor.paraCaminho("/dashboard", "terracota"));
        assertEquals("azul", TemaDeCor.paraCaminho("/dashboard", null));
        assertEquals("azul", TemaDeCor.paraCaminho("/dashboard", "roxo"));
        assertEquals("terracota", TemaDeCor.paraCaminho("/tarefas/", "terracota"));
    }

    // ------------------------------------------------- telas de FORA (login)

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"ameixa", "azul", "verde-azulado", "terracota", "verde-musgo", "rosa"})
    @DisplayName("Telas de fora: a escolha da pessoa NÃO vale, é sempre azul")
    void foraIgnoraAEscolha(String tema) throws Exception {
        assertEquals("azul", dataCor("/login", tema));
    }

    @Test
    @DisplayName("Telas de fora sem escolha: azul")
    void foraSemCookie() throws Exception {
        assertEquals("azul", dataCor("/login", null));
    }

    // ----------------------------------------------- telas de DENTRO (configuracoes)

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"ameixa", "azul", "verde-azulado", "terracota", "verde-musgo", "rosa"})
    @DisplayName("Telas de dentro: cada tema escolhido aparece no html")
    void dentroUsaAEscolha(String tema) throws Exception {
        assertEquals(tema, dataCor("/configuracoes", tema));
    }

    @Test
    @DisplayName("Telas de dentro sem escolha: azul")
    void dentroSemEscolhaEAzul() throws Exception {
        assertEquals("azul", dataCor("/configuracoes", null));
    }

    @ParameterizedTest(name = "[{0}]")
    @ValueSource(strings = {"roxo", "AZUL", "azulx", "\"><script>alert(1)</script>", "../../etc"})
    @DisplayName("Valor inventado, vazio ou malicioso cai no azul e NUNCA é escrito na página")
    void valorInvalidoCaiNoPadrao(String valor) throws Exception {
        assertEquals("azul", dataCor("/configuracoes", valor));
    }

    @Test
    @DisplayName("escolher(): aceita só os nomes da lista; o resto é o padrão de dentro")
    void escolher() {
        assertEquals("rosa", TemaDeCor.escolher("rosa"));
        assertEquals("azul", TemaDeCor.escolher(null));
        assertEquals("azul", TemaDeCor.escolher("vermelho"));
        assertEquals("azul", TemaDeCor.escolher(""));
    }

    // ------------------------------------------------------ modo claro/escuro

    @Test
    @DisplayName("Modo: são três; a identidade (fora) é claro e o padrão de dentro segue o computador")
    void tresModos() {
        assertEquals(3, br.com.sistemaacademico.enums.ModoDoTema.valores().size());
        assertEquals("claro", TemaDeCor.MODO_IDENTIDADE);
        assertEquals("automatico", TemaDeCor.MODO_PADRAO_INTERNO);
    }

    @Test
    @DisplayName("modoParaCaminho(): fora é sempre claro; dentro é a escolha válida ou automático")
    void modoParaCaminho() {
        assertEquals("claro", TemaDeCor.modoParaCaminho("/login", "escuro"));
        assertEquals("claro", TemaDeCor.modoParaCaminho("/", null));
        assertEquals("escuro", TemaDeCor.modoParaCaminho("/dashboard", "escuro"));
        assertEquals("automatico", TemaDeCor.modoParaCaminho("/dashboard", null));
        assertEquals("automatico", TemaDeCor.modoParaCaminho("/dashboard", "noturno"));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"automatico", "claro", "escuro"})
    @DisplayName("Telas de fora ignoram o modo escolhido: sempre claro")
    void foraIgnoraOModo(String modo) throws Exception {
        assertEquals("claro", dataModo("/login", modo));
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"automatico", "claro", "escuro"})
    @DisplayName("Telas de dentro usam o modo da sessão")
    void dentroUsaOModo(String modo) throws Exception {
        assertEquals(modo, dataModo("/configuracoes", modo));
    }

    @Test
    @DisplayName("Telas de dentro sem escolha: automático")
    void dentroSemModoEAutomatico() throws Exception {
        assertEquals("automatico", dataModo("/configuracoes", null));
    }

    @ParameterizedTest(name = "[{0}]")
    @ValueSource(strings = {"noturno", "ESCURO", "escuro ", "\"><script>alert(1)</script>", "../../etc"})
    @DisplayName("Modo inventado ou malicioso cai em automático e NUNCA é escrito na página")
    void modoInvalidoCaiNoPadrao(String valor) throws Exception {
        assertEquals("automatico", dataModo("/configuracoes", valor));
    }
}
