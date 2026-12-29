package br.com.sistemaacademico.front;

import br.com.sistemaacademico.dto.DisciplinaDashboardResponse;
import br.com.sistemaacademico.dto.EscalaDeEstudo;
import br.com.sistemaacademico.dto.TempoDeEstudo;
import br.com.sistemaacademico.dto.UsuarioResponse;
import io.javalin.Javalin;
import io.javalin.rendering.template.JavalinThymeleaf;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Renderiza as telas de verdade (Thymeleaf, sem navegador) e confere o menu lateral
 * e o topo, que agora vêm de UM arquivo (templates/fragmentos/app.html) em vez de
 * estarem copiados em cada tela.
 *
 * Antes das cópias serem unificadas, o topo tinha 5 versões: em algumas telas o
 * avatar era sempre "E", em Configurações o nome era sempre "Estudante", e em
 * Disciplinas a tela quebrava sem nome.
 */
@DisplayName("Menu e topo compartilhados entre as telas")
class FragmentosDoMenuTest {

    private static final List<String> TELAS = List.of(
            "disciplinas", "tarefas", "anotacoes", "metas",
            "progresso", "perfil", "configuracoes"
    );

    private static final List<String> ITENS_DO_MENU = List.of(
            "/dashboard", "/disciplinas", "/tarefas", "/planejamento", "/anotacoes", "/cronometro",
            "/metas", "/progresso", "/configuracoes", "/perfil"
    );

    private static Javalin app;
    private static String base;
    private static final HttpClient cliente = HttpClient.newHttpClient();

    /**
     * Sobe o mesmo renderizador de produção (JavalinThymeleaf) e serve as 9 telas
     * como o sistema serve: ctx.render("templates/x.html", modelo). Assim o teste
     * confere também como o fragmento é encontrado de verdade.
     */
    @BeforeAll
    static void subir() {
        app = Javalin.create(config -> {
            config.fileRenderer(new JavalinThymeleaf());

            config.routes.get("/tela/{nome}", ctx -> {
                Map<String, Object> modelo = new HashMap<>();
                modelo.put("titulo", "Teste");
                modelo.put("usuarioNome", ctx.queryParam("u"));

                // Dados mínimos que as telas pedem (o conteúdo delas não importa aqui; o
                // que se confere é o menu e o topo).
                DisciplinaDashboardResponse resumo =
                        new DisciplinaDashboardResponse(List.of(), 0, 0, 0, null, null);
                modelo.put("resumo", resumo);
                modelo.put("resumoDisciplinas", resumo);
                modelo.put("disciplinas", List.of());
                modelo.put("tela", br.com.sistemaacademico.dto.CadernosDeAnotacoes.montar(List.of(), List.of(), null, null));
                modelo.put("metas", List.of());
                modelo.put("progressoGeral", 0);
                modelo.put("tarefasConcluidas", 0);
                modelo.put("tarefasPendentes", 0);
                modelo.put("metasConcluidas", 0);
                modelo.put("metasEmAndamento", 0);
                modelo.put("progressoMedioMetas", 0);

                // A seção "Tempo de estudo" do Progresso pede uma semana (vazia basta para desenhar a tela).
                modelo.put("estudo", new TempoDeEstudo(
                        java.time.LocalDate.of(2026, 11, 16), "16 a 22 de novembro",
                        java.time.LocalDate.of(2026, 11, 9), java.time.LocalDate.of(2026, 11, 23), true,
                        List.of(), 0, 0L, null, List.of(), 0, 0, List.of(),
                        new EscalaDeEstudo(60, List.of()), new EscalaDeEstudo(60, List.of())));

                modelo.put("usuario", new UsuarioResponse(1L, "Maria", "maria@exemplo.com", true));

                ctx.render("templates/" + ctx.pathParam("nome") + ".html", modelo);
            });
        });

        app.start(0);
        base = "http://localhost:" + app.port();
    }

    @AfterAll
    static void parar() {
        app.stop();
    }

    private static String renderizar(String tela, String nomeDoUsuario) {
        try {
            String consulta = nomeDoUsuario == null
                    ? ""
                    : "?u=" + URLEncoder.encode(nomeDoUsuario, StandardCharsets.UTF_8);

            HttpResponse<String> r = cliente.send(
                    HttpRequest.newBuilder(URI.create(base + "/tela/" + tela + consulta)).GET().build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );

            assertEquals(200, r.statusCode(), "a tela " + tela + " não renderizou: " + r.body());
            return r.body();

        } catch (java.io.IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
    private static String menu(String html) {
        Matcher m = Pattern.compile("(?s)<aside class=\"app-sidebar\".*?</aside>").matcher(html);
        assertTrue(m.find(), "menu lateral não apareceu na tela");
        return m.group();
    }

    private static String topo(String html) {
        Matcher m = Pattern.compile("(?s)<header class=\"app-topbar\".*?</header>").matcher(html);
        assertTrue(m.find(), "topo não apareceu na tela");
        return m.group();
    }

    private static List<String> linksAtivos(String menu) {
        Matcher m = Pattern.compile("<a[^>]*href=\"([^\"]+)\"[^>]*class=\"[^\"]*\\bactive\\b[^\"]*\"").matcher(menu);
        java.util.ArrayList<String> ativos = new java.util.ArrayList<>();
        while (m.find()) {
            ativos.add(m.group(1));
        }
        return ativos;
    }

    private static String semEspacos(String texto) {
        return texto.replaceAll("\\s+", " ").replaceAll("\\s*class=\"[^\"]*\\bactive\\b[^\"]*\"", "").trim();
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "disciplinas", "tarefas", "anotacoes", "metas",
            "progresso", "perfil", "configuracoes"
    })
    @DisplayName("Cada tela destaca exatamente o próprio item do menu")
    void itemAtivoEhOdaTela(String tela) {
        List<String> ativos = linksAtivos(menu(renderizar(tela, "Maria")));

        assertEquals(List.of("/" + tela), ativos);
    }

    @Test
    @DisplayName("O menu é idêntico em todas as telas (muda só o item destacado)")
    void menuIgualEmTodasAsTelas() {
        String referencia = semEspacos(menu(renderizar("tarefas", "Maria")));

        for (String tela : TELAS) {
            assertEquals(referencia, semEspacos(menu(renderizar(tela, "Maria"))), "menu diferente em " + tela);
        }
    }

    @Test
    @DisplayName("O menu tem todos os destinos")
    void menuTemTodosOsDestinos() {
        String menu = menu(renderizar("tarefas", "Maria"));

        for (String destino : ITENS_DO_MENU) {
            assertTrue(menu.contains("href=\"" + destino + "\""), "falta o link " + destino);
        }
    }

    @Test
    @DisplayName("\"Sair\" é um botão que envia POST para /logout em todas as telas (um link para /login não encerrava a sessão)")
    void sairEnviaPostParaOLogout() {
        for (String tela : TELAS) {
            String menu = menu(renderizar(tela, "Maria"));

            assertTrue(menu.contains("<form action=\"/logout\" method=\"post\""), "falta o formulário de sair em " + tela);
            assertTrue(menu.contains("Sair"), "falta o texto Sair em " + tela);
            assertFalse(menu.contains("href=\"/login\""), "o Sair não pode ser só um link para /login em " + tela);
        }
    }

    @Test
    @DisplayName("Os Relatórios saíram do menu: o que havia neles agora está no Progresso")
    void relatoriosForaDoMenu() {
        String menu = menu(renderizar("tarefas", "Maria"));

        assertTrue(!menu.contains("href=\"/relatorios\""), "o menu ainda leva para /relatorios");
        assertTrue(menu.contains("href=\"/progresso\""));
    }

    @Test
    @DisplayName("A Agenda saiu do menu: os eventos agora ficam no Planejamento")
    void agendaForaDoMenu() {
        String menu = menu(renderizar("tarefas", "Maria"));

        assertTrue(!menu.contains("href=\"/eventos\""), "o menu ainda leva para /eventos");
        assertTrue(menu.contains("href=\"/planejamento\""));
    }

    @Test
    @DisplayName("O topo é idêntico em todas as telas")
    void topoIgualEmTodasAsTelas() {
        String referencia = semEspacos(topo(renderizar("tarefas", "Maria")));

        for (String tela : TELAS) {
            assertEquals(referencia, semEspacos(topo(renderizar(tela, "Maria"))), "topo diferente em " + tela);
        }
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "disciplinas", "tarefas", "anotacoes", "metas",
            "progresso", "perfil", "configuracoes"
    })
    @DisplayName("O topo mostra o nome e a inicial de quem está logada, em todas as telas")
    void topoMostraQuemEstaLogada(String tela) {
        String topo = semEspacos(topo(renderizar(tela, "beatriz Lima")));

        assertTrue(topo.contains(">B</span>") || topo.contains("> B </span>"), "inicial errada em " + tela + ": " + topo);
        assertTrue(topo.contains("beatriz Lima"), "nome ausente em " + tela + ": " + topo);
        assertFalse(topo.contains("Estudante"), "nome genérico apareceu em " + tela + ": " + topo);
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "disciplinas", "tarefas", "anotacoes", "metas",
            "progresso", "perfil", "configuracoes"
    })
    @DisplayName("Sem nome (sessão sem usuarioNome) a tela não quebra e mostra 'E' de Estudante")
    void semNomeNaoQuebra(String tela) {
        String topo = semEspacos(topo(renderizar(tela, null)));

        assertTrue(topo.contains("Estudante"), topo);
        assertTrue(topo.contains(">E</span>") || topo.contains("> E </span>"), topo);

        String vazio = semEspacos(topo(renderizar(tela, "   ")));
        assertTrue(vazio.contains("Estudante"), vazio);
    }

    @Test
    @DisplayName("As telas não carregam mais uma cópia própria do menu")
    void telasUsamOFragmento() throws Exception {
        for (String tela : TELAS) {
            String fonte = java.nio.file.Files.readString(
                    java.nio.file.Path.of("src", "main", "resources", "templates", tela + ".html"),
                    java.nio.charset.StandardCharsets.UTF_8
            );

            assertTrue(fonte.contains("fragmentos/app.html :: menu('" + tela + "')"), tela + " não usa o menu compartilhado");
            assertTrue(fonte.contains("fragmentos/app.html :: topo"), tela + " não usa o topo compartilhado");
            assertFalse(fonte.contains("class=\"app-sidebar\""), tela + " ainda tem cópia do menu");
            assertFalse(fonte.contains("class=\"app-topbar\""), tela + " ainda tem cópia do topo");
        }
    }
}