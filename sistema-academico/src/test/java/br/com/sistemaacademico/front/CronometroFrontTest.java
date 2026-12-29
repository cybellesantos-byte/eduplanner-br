package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Confere as ligações da tela do Cronômetro que só quebram "de verdade" no navegador:
 * os atributos que o JavaScript lê, as classes do estilo e os itens de menu.
 */
@DisplayName("Tela do Cronômetro (ligações entre página, script, estilo e menu)")
class CronometroFrontTest {

    private static String ler(String caminho) throws IOException {
        try (InputStream in = CronometroFrontTest.class.getResourceAsStream(caminho)) {
            assertNotNull(in, "arquivo não encontrado: " + caminho);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("Carrega os estilos e scripts certos, e cada um existe")
    void arquivosCarregados() throws IOException {
        String html = ler("/templates/cronometro.html");

        for (String arquivo : new String[]{"/css/cronometro.css", "/js/cronometro.js", "/js/sino.js",
                "/js/appPages.js", "/css/avisos.css", "/css/tokens.css"}) {
            assertTrue(html.contains("@{" + arquivo + "}"), "a tela não carrega " + arquivo);
            ler("/static" + arquivo);
        }
    }

    @Test
    @DisplayName("Todo atributo data-* que o script procura na página existe na página")
    void atributosDoScript() throws IOException {
        String html = ler("/templates/cronometro.html");
        String js = ler("/static/js/cronometro.js");

        // seletores do tipo [data-xxx]
        Matcher m = Pattern.compile("\\[(data-[a-z-]+)\\]").matcher(js);
        int achados = 0;
        while (m.find()) {
            achados++;
            assertTrue(html.contains(m.group(1)), "a página não tem " + m.group(1));
        }
        assertTrue(achados >= 6, "o script deveria procurar vários atributos");

        // painel.dataset.xxx  ->  data-xxx-yyy na página
        Matcher d = Pattern.compile("painel\\.dataset\\.([a-zA-Z]+)").matcher(js);
        int lidos = 0;
        while (d.find()) {
            lidos++;
            String atributo = "data-" + d.group(1).replaceAll("([A-Z])", "-$1").toLowerCase();
            assertTrue(html.contains(atributo + "="), "a página não entrega " + atributo + " ao script");
        }
        assertTrue(lidos >= 5);
    }

    @Test
    @DisplayName("O script pergunta a hora certa ao servidor no endereço que existe")
    void endpointDoEstado() throws IOException {
        assertTrue(ler("/static/js/cronometro.js").contains("'/cronometro/estado'"));
    }

    @Test
    @DisplayName("Os formulários da tela apontam para as rotas do cronômetro")
    void formularios() throws IOException {
        String html = ler("/templates/cronometro.html");

        for (String rota : new String[]{"/cronometro/iniciar", "/cronometro/pausar", "/cronometro/retomar",
                "/cronometro/finalizar"}) {
            assertTrue(html.contains("action=\"" + rota + "\""), "sem formulário para " + rota);
        }

        // os três modos e os campos que o controlador lê
        for (String ponto : new String[]{"value=\"LIVRE\"", "value=\"REGRESSIVA\"", "value=\"POMODORO\"",
                "name=\"minutos\"", "name=\"foco\"", "name=\"pausa\"", "name=\"disciplinaId\""}) {
            assertTrue(html.contains(ponto), "a tela não tem " + ponto);
        }
    }

    @Test
    @DisplayName("Atividade ligada ao cronômetro: banner, campo escondido e os dois botões de encerrar")
    void atividadeLigada() throws IOException {
        String html = ler("/templates/cronometro.html");
        String css = ler("/static/css/cronometro.css");

        for (String ponto : new String[]{"name=\"atividadeId\"", "name=\"concluir\" value=\"true\"",
                "name=\"concluir\" value=\"false\"", "Encerrar e concluir a atividade",
                "Encerrar e deixar pendente", "paraEstudar", "ligadaAUmaAtividade", "atividadeTitulo"}) {
            assertTrue(html.contains(ponto), "a tela não tem " + ponto);
        }

        assertTrue(css.contains(".crono-atividade"));
    }

    @Test
    @DisplayName("O estilo tem as classes que a página usa")
    void classesDoEstilo() throws IOException {
        String html = ler("/templates/cronometro.html");
        String css = ler("/static/css/cronometro.css");

        for (String classe : new String[]{"crono-grade", "crono-painel", "crono-modos", "crono-relogio",
                "crono-acoes", "crono-hoje", "crono-historico", "crono-fase", "crono-extras", "crono-pausado",
                "crono-painel--pausa-pomodoro"}) {
            assertTrue(css.contains("." + classe), "o estilo não tem ." + classe);
        }

        // e o script alterna uma classe que o estilo conhece
        assertTrue(ler("/static/js/cronometro.js").contains("crono-painel--pausa-pomodoro"));
        assertTrue(html.contains("crono-painel--pausa-pomodoro"));
    }

    @Test
    @DisplayName("O item Cronômetro está no menu compartilhado e no menu próprio do dashboard")
    void menus() throws IOException {
        String menu = ler("/templates/fragmentos/app.html");
        assertTrue(menu.contains("href=\"/cronometro\"") && menu.contains("ativo == 'cronometro'"));

        String dashboard = ler("/templates/dashboard.html");
        assertTrue(dashboard.contains("href=\"/cronometro\"") && dashboard.contains("<span>Cronômetro</span>"),
                "o menu do dashboard esqueceu o Cronômetro");
    }
}
