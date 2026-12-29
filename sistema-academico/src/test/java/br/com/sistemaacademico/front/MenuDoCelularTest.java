package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * O menu no celular: o botão, o menu e o JavaScript que os liga têm de existir juntos.
 * Antes, o CSS e o JS estavam prontos mas o botão não estava no HTML e nenhuma tela
 * carregava o JS: no celular não havia como abrir o menu.
 */
@DisplayName("Menu do celular: botão, menu e JavaScript existem juntos")
class MenuDoCelularTest {

    private static final Path RECURSOS = Path.of("src", "main", "resources");
    private static final Path TEMPLATES = RECURSOS.resolve("templates");
    private static final Path CSS = RECURSOS.resolve("static").resolve("css");
    private static final Path JS = RECURSOS.resolve("static").resolve("js");

    private static final List<String> TELAS_COM_MENU_PADRAO = List.of(
            "disciplinas", "tarefas", "anotacoes", "metas",
            "progresso", "perfil", "configuracoes", "busca", "notificacoes"
    );

    private static String ler(Path arquivo) throws IOException {
        return Files.readString(arquivo, StandardCharsets.UTF_8);
    }

    private static List<String> idsLidosPeloJs(String js) {
        List<String> ids = new ArrayList<>();
        Matcher m = Pattern.compile("getElementById\\(['\"]([\\w-]+)['\"]\\)").matcher(js);
        while (m.find()) {
            ids.add(m.group(1));
        }
        return ids;
    }

    @Test
    @DisplayName("As nove telas com menu padrão carregam o appPages.js; o painel carrega o dashboard.js")
    void telasCarregamOJs() throws IOException {
        for (String tela : TELAS_COM_MENU_PADRAO) {
            assertTrue(ler(TEMPLATES.resolve(tela + ".html")).contains("/js/appPages.js"),
                    tela + " não carrega o appPages.js (o botão do menu não funcionaria)");
        }

        assertTrue(ler(TEMPLATES.resolve("dashboard.html")).contains("/js/dashboard.js"),
                "o painel não carrega o dashboard.js");
    }

    @Test
    @DisplayName("O menu e o topo compartilhados têm o botão e os ids que o appPages.js procura")
    void fragmentoTemOsIdsDoJs() throws IOException {
        String fragmento = ler(TEMPLATES.resolve("fragmentos").resolve("app.html"));
        List<String> ids = idsLidosPeloJs(ler(JS.resolve("appPages.js")));

        assertEquals(List.of("appSidebar", "mobileToggle"), ids);

        for (String id : ids) {
            assertTrue(fragmento.contains("id=\"" + id + "\""), "o fragmento não tem o id " + id);
        }

        // O botão é acessível: tem nome e diz o que controla.
        assertTrue(fragmento.contains("aria-label=\"Abrir o menu\""));
        assertTrue(fragmento.contains("aria-controls=\"appSidebar\""));
    }

    @Test
    @DisplayName("O painel tem o botão, o menu e a sobreposição que o dashboard.js procura")
    void painelTemOsIdsDoJs() throws IOException {
        String painel = ler(TEMPLATES.resolve("dashboard.html"));
        List<String> ids = idsLidosPeloJs(ler(JS.resolve("dashboard.js")));

        for (String id : List.of("sidebar", "sidebarOverlay", "mobileMenu")) {
            assertTrue(ids.contains(id), "o dashboard.js não usa mais o id " + id);
            assertTrue(painel.contains("id=\"" + id + "\""), "o painel não tem o id " + id);
        }
    }

    @Test
    @DisplayName("O CSS esconde o botão no computador e o mostra no celular")
    void cssMostraOBotaoSoNoCelular() throws IOException {
        String css = ler(CSS.resolve("appPages.css"));

        assertTrue(Pattern.compile("\\.mobile-toggle\\s*\\{\\s*display:\\s*none;").matcher(css).find(),
                "o botão deveria ficar escondido no computador");
        assertTrue(Pattern.compile("@media \\(max-width: 850px\\)\\s*\\{.*?\\.mobile-toggle\\s*\\{\\s*display:\\s*block;",
                Pattern.DOTALL).matcher(css).find(), "o botão deveria aparecer no celular");
    }

    @Test
    @DisplayName("O botão \"Nova ...\" dentro do cabeçalho do cartão mantém o texto branco")
    void botaoNovoTemTextoBranco() throws IOException {
        String css = ler(CSS.resolve("appPages.css"));

        assertTrue(Pattern.compile("\\.card-head span\\.btn-main\\s*\\{[^}]*color:\\s*white;").matcher(css).find(),
                "sem isto o cinza do .card-head span vence o branco do botão");
    }

    @Test
    @DisplayName("No celular os cartões de números ficam 2 por linha (e não 1 por linha)")
    void cartoesDeNumerosEmDuasColunas() throws IOException {
        String css = ler(CSS.resolve("appPages.css"));

        assertTrue(Pattern.compile("@media \\(max-width: 600px\\)\\s*\\{.*?\\.grid-4\\s*\\{\\s*grid-template-columns:\\s*repeat\\(2, 1fr\\);",
                Pattern.DOTALL).matcher(css).find(), "os cartões deveriam ficar em 2 colunas no celular");
    }
}
