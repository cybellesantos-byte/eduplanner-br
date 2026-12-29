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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A tabela de disciplinas tem 735 px. Num celular de 375 px, as colunas Faltas (com o + e o -), Status e Ações ficavam
 * FORA da tela, com só uma barrinha de rolagem como pista. Até 720 px, cada linha vira um cartão "rótulo: valor".
 *
 * O layout só se mede num navegador (foi conferido à mão, no celular simulado). Estes testes seguram as marcações do
 * HTML e as regras do CSS que fazem a tabela virar cartões.
 */
@DisplayName("Disciplinas no celular: a tabela vira cartões")
class DisciplinasNoCelularTest {

    private static final List<String> ROTULOS = List.of(
            "Disciplina", "Professor", "Carga horária", "Média", "Frequência", "Faltas", "Status", "Ações");

    private static String ler(String caminho) throws IOException {
        try (InputStream in = DisciplinasNoCelularTest.class.getResourceAsStream(caminho)) {
            assertTrue(in != null, "não achei " + caminho);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** O último bloco "@media (max-width: 720px) { ... }" do arquivo: é o dos cartões. */
    private static String blocoDoCelular(String css) {
        int inicio = css.lastIndexOf("@media (max-width: 720px)");
        assertTrue(inicio >= 0, "appPages.css não tem a regra para telas de até 720 px");

        int abre = css.indexOf('{', inicio);
        int nivel = 0;

        for (int i = abre; i < css.length(); i++) {
            if (css.charAt(i) == '{') {
                nivel++;
            } else if (css.charAt(i) == '}' && --nivel == 0) {
                return css.substring(abre + 1, i);
            }
        }

        throw new AssertionError("o bloco de 720 px não fecha");
    }

    private static boolean regraTem(String bloco, String seletor, String declaracao) {
        // cada regra é "seletor1, seletor2 { declarações }": vale se o seletor está no grupo e a declaração no corpo
        Matcher m = Pattern.compile("([^{}]+)\\{([^}]*)\\}").matcher(bloco.replaceAll("(?s)/\\*.*?\\*/", ""));

        while (m.find()) {
            boolean noGrupo = List.of(m.group(1).split(",")).stream().anyMatch(s -> s.strip().equals(seletor));

            if (noGrupo && m.group(2).replaceAll("\\s+", " ").contains(declaracao)) {
                return true;
            }
        }

        return false;
    }

    @Test
    @DisplayName("A tabela usa a classe dos cartões e cada uma das 8 células do corpo traz o seu rótulo")
    void celulasComRotulo() throws IOException {
        String html = ler("/templates/disciplinas.html");

        assertTrue(html.contains("<table class=\"data-table data-table--cartoes data-table--materias\">"), "a tabela perdeu a classe dos cartões");

        String corpo = html.substring(html.indexOf("<tbody>"), html.indexOf("</tbody>"));
        List<String> rotulos = new ArrayList<>();
        Matcher m = Pattern.compile("<td(?=[\\s>])([^>]*)>").matcher(corpo);

        while (m.find()) {
            Matcher r = Pattern.compile("data-label=\"([^\"]+)\"").matcher(m.group(1));
            rotulos.add(r.find() ? r.group(1) : "(sem rótulo)");
        }

        assertEquals(ROTULOS, rotulos, "toda célula do corpo precisa do data-label (é ele que aparece no cartão)");
    }

    @Test
    @DisplayName("Número e unidade (60 h, 80,0 %) ficam juntos: o cartão não os separa")
    void numeroEUnidadeJuntos() throws IOException {
        String html = ler("/templates/disciplinas.html");

        assertEquals(2, Pattern.compile("class=\"celula-valor\"").matcher(html).results().count(),
                "carga horária e frequência precisam agrupar o número com a unidade");
    }

    @Test
    @DisplayName("No celular as linhas viram blocos, cada célula mostra o rótulo e o cabeçalho sai da vista")
    void cssTransformaEmCartoes() throws IOException {
        String bloco = blocoDoCelular(ler("/static/css/appPages.css"));

        assertTrue(regraTem(bloco, ".data-table--cartoes tr", "display: block"), "a linha tem de virar bloco");
        assertTrue(regraTem(bloco, ".data-table--cartoes td", "display: flex"), "a célula tem de virar uma linha rótulo/valor");
        assertTrue(regraTem(bloco, ".data-table--cartoes td::before", "content: attr(data-label)"),
                "falta mostrar o rótulo de cada célula");
        assertTrue(regraTem(bloco, ".data-table--cartoes thead", "clip: rect(0, 0, 0, 0)"),
                "o cabeçalho tem de sair da vista (mas continuar para leitores de tela)");
    }

    @Test
    @DisplayName("No celular os botões de ícone (+, -, editar, excluir) têm 44 px, o mínimo para tocar com o dedo")
    void botoesCom44Px() throws IOException {
        String bloco = blocoDoCelular(ler("/static/css/appPages.css"));

        assertTrue(regraTem(bloco, ".data-table--cartoes .action-btn", "width: 44px"), "largura do botão");
        assertTrue(regraTem(bloco, ".data-table--cartoes .action-btn", "height: 44px"), "altura do botão");
    }
}
