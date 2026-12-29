package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Dois problemas que só aparecem no celular:
 *  - textos de 8, 9 e 10 px (o painel tinha 83 elementos abaixo de 12 px), difíceis de ler;
 *  - botões, links e ícones de 23 a 38 px (o botão de menu, único jeito de navegar, tinha 23 x 27), difíceis de tocar:
 *    o mínimo para o dedo é 44 x 44 px.
 *
 * O tamanho real só se mede num navegador (conferido à mão no celular simulado). Estes testes seguram os arquivos
 * de CSS para ninguém voltar a escrever fontes minúsculas ou tirar os alvos de 44 px.
 */
@DisplayName("Celular: textos legíveis (mínimo 11 px) e alvos de toque de 44 px")
class ToqueEFontesTest {

    private static final List<String> ARQUIVOS_CSS = List.of(
            "appPages", "avisos", "cronometro", "dashboard", "escolha-de-cor", "global", "landing", "login",
            "metas", "planejamento", "recuperar-senha", "tempo-de-estudo", "tokens");

    private static final String CONSULTA_DE_TOQUE = "@media (pointer: coarse), (max-width: 720px)";

    private static String css(String nome) throws IOException {
        try (InputStream in = ToqueEFontesTest.class.getResourceAsStream("/static/css/" + nome + ".css")) {
            assertTrue(in != null, "não achei " + nome + ".css");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?s)/\\*.*?\\*/", "");
        }
    }

    /** O conteúdo do bloco "@media (pointer: coarse), (max-width: 720px) { ... }" do arquivo. */
    private static String blocoDeToque(String arquivo) throws IOException {
        String css = css(arquivo);
        int inicio = css.indexOf(CONSULTA_DE_TOQUE);
        assertTrue(inicio >= 0, arquivo + ".css não tem o bloco de alvos de toque");

        int abre = css.indexOf('{', inicio);
        int nivel = 0;

        for (int i = abre; i < css.length(); i++) {
            if (css.charAt(i) == '{') {
                nivel++;
            } else if (css.charAt(i) == '}' && --nivel == 0) {
                return css.substring(abre + 1, i);
            }
        }

        throw new AssertionError("o bloco de toque de " + arquivo + ".css não fecha");
    }

    private static boolean regraTem(String bloco, String seletor, String declaracao) {
        Matcher m = Pattern.compile("([^{}]+)\\{([^}]*)\\}").matcher(bloco);

        while (m.find()) {
            boolean noGrupo = List.of(m.group(1).split(",")).stream().anyMatch(s -> s.strip().equals(seletor));

            if (noGrupo && m.group(2).replaceAll("\\s+", " ").contains(declaracao)) {
                return true;
            }
        }

        return false;
    }

    private static void exigir(String arquivo, String seletor, String declaracao) throws IOException {
        assertTrue(regraTem(blocoDeToque(arquivo), seletor, declaracao),
                arquivo + ".css: " + seletor + " precisa de \"" + declaracao + "\" nas telas de toque");
    }

    // ------------------------------------------------------------------ fontes

    @Test
    @DisplayName("Nenhum CSS declara fonte menor que 11 px")
    void semFontesMinusculas() throws IOException {
        List<String> ruins = new ArrayList<>();
        Pattern tamanho = Pattern.compile("font-size:\\s*(\\d+(?:\\.\\d+)?)px");

        for (String arquivo : ARQUIVOS_CSS) {
            Matcher m = tamanho.matcher(css(arquivo));

            while (m.find()) {
                if (Double.parseDouble(m.group(1)) < 11) {
                    ruins.add(arquivo + ".css: font-size " + m.group(1) + "px");
                }
            }
        }

        assertTrue(ruins.isEmpty(), "fontes abaixo de 11 px: " + ruins);
    }

    @Test
    @DisplayName("<small> sem tamanho próprio nunca fica abaixo de 11 px (ele herdava \"menor que o pai\" e virava 10 px)")
    void smallComPiso() throws IOException {
        assertTrue(regraTem(css("global"), "small", "font-size: max(11px, 0.85em)"), "falta o piso do <small> no global.css");
    }

    // ------------------------------------------------------------------ alvos de toque

    @Test
    @DisplayName("Menu e avatar das telas do app: o botão de menu tinha 23 x 27 px")
    void menuEAvatar() throws IOException {
        exigir("appPages", ".mobile-toggle", "min-width: 44px");
        exigir("appPages", ".mobile-toggle", "min-height: 44px");
        exigir("appPages", ".profile-mini", "min-width: 44px");
        exigir("appPages", ".action-btn", "width: 44px");
        exigir("appPages", ".action-btn", "height: 44px");
        exigir("appPages", ".app-sidebar nav a", "height: 44px");
        exigir("appPages", "select", "min-height: 44px");
    }

    @Test
    @DisplayName("Painel: botão de menu, setas do calendário e links de seção (que tinham 14 px de altura)")
    void painel() throws IOException {
        exigir("dashboard", ".mobile-menu", "width: 44px");
        exigir("dashboard", ".calendar-arrow", "width: 44px");
        exigir("dashboard", ".calendar-arrow", "height: 44px");
        exigir("dashboard", ".panel-link", "min-height: 44px");
        exigir("dashboard", ".quick-action", "min-height: 44px");
        exigir("dashboard", ".nav-item", "min-height: 44px");
    }

    @Test
    @DisplayName("Sino, setas da semana, planejamento e links do login")
    void demais() throws IOException {
        exigir("avisos", ".sino", "width: 44px");
        exigir("tempo-de-estudo", ".estudo__seta", "min-width: 44px");
        exigir("planejamento", ".plan-etapas summary", "min-height: 44px");
        exigir("planejamento", ".plan-adicionar", "min-height: 44px");
        exigir("planejamento", ".plan-marca__botao::after", "width: 44px");
        exigir("planejamento", ".plan-marca__botao::after", "height: 44px");
        exigir("planejamento", ".plan-etapa__botao::after", "width: 44px");
        exigir("planejamento", ".plan-etapa__botao::after", "height: 44px");
        exigir("planejamento", ".plan-etapa", "min-height: 44px");
        exigir("login", ".custom-link", "padding: 12px 0");
    }

    @Test
    @DisplayName("No cartão da atividade, editar, mover de dia e excluir têm cada um o seu lugar (um não cobre o outro)")
    void botoesDaAtividadeNaoSeCobrem() throws Exception {
        String css = new String(getClass().getResourceAsStream("/static/css/planejamento.css").readAllBytes(),
                java.nio.charset.StandardCharsets.UTF_8);
        String html = new String(getClass().getResourceAsStream("/templates/planejamento.html").readAllBytes(),
                java.nio.charset.StandardCharsets.UTF_8);

        org.junit.jupiter.api.Assertions.assertTrue(html.contains("class=\"action-btn plan-mover\""),
                "o botão de mover precisa de classe própria");

        // em cada regra (computador e celular) as três colunas têm que ser diferentes
        List<java.util.regex.MatchResult> editar = regras(css, "\\.plan-atividade > \\.action-btn");
        List<java.util.regex.MatchResult> mover = regras(css, "\\.plan-atividade > \\.plan-mover");
        List<java.util.regex.MatchResult> excluir = regras(css, "\\.plan-excluir");
        org.junit.jupiter.api.Assertions.assertTrue(editar.size() >= 2 && editar.size() == mover.size()
                && mover.size() == excluir.size(), "faltou a coluna de algum botão");

        for (int i = 0; i < editar.size(); i++) {
            String a = editar.get(i).group(1), b = mover.get(i).group(1), c = excluir.get(i).group(1);
            org.junit.jupiter.api.Assertions.assertTrue(!a.equals(b) && !b.equals(c) && !a.equals(c),
                    "dois botões na mesma coluna: " + a + ", " + b + ", " + c);
        }
    }

    private static List<java.util.regex.MatchResult> regras(String css, String seletor) {
        return java.util.regex.Pattern
                .compile("(?m)^\\s*" + seletor + " \\{ grid-column: (\\d+);")
                .matcher(css).results().toList();
    }

    // ------------------------------------------------------------------ o próprio leitor

    @Test
    @DisplayName("O leitor enxerga fonte pequena e regra ausente (se não visse, os testes acima nunca falhariam)")
    void leitorEnxergaOsProblemas() {
        assertTrue(Pattern.compile("font-size:\\s*(\\d+(?:\\.\\d+)?)px").matcher("a{font-size: 9px}").find());
        assertTrue(regraTem(".a, .b { width: 44px; height: 44px; }", ".b", "width: 44px"));
        assertTrue(!regraTem(".a { width: 31px; }", ".a", "width: 44px"));
    }
}
