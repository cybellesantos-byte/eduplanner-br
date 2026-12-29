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
 * Confere as ligações da seção "Tempo de estudo" (tela Progresso) que só quebram "de verdade" no navegador:
 * o arquivo de estilo, as classes usadas e os endereços de navegação.
 */
@DisplayName("Tempo de estudo no Progresso (ligações entre página e estilo)")
class TempoDeEstudoFrontTest {

    private static String ler(String caminho) throws IOException {
        try (InputStream in = TempoDeEstudoFrontTest.class.getResourceAsStream(caminho)) {
            assertNotNull(in, "arquivo não encontrado: " + caminho);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("A tela Progresso carrega o estilo novo e ele existe")
    void estiloCarregado() throws IOException {
        assertTrue(ler("/templates/progresso.html").contains("@{/css/tempo-de-estudo.css}"));
        ler("/static/css/tempo-de-estudo.css");
    }

    @Test
    @DisplayName("Toda classe estudo__* e est-* usada na página existe no estilo")
    void classesDaPaginaExistemNoEstilo() throws IOException {
        String html = ler("/templates/progresso.html");
        String css = ler("/static/css/tempo-de-estudo.css");

        Matcher m = Pattern.compile("class=\"([^\"]*)\"").matcher(html);
        int conferidas = 0;

        while (m.find()) {
            for (String classe : m.group(1).split("\\s+")) {
                // a seção usa as classes estudo*, est-barra*, est-ponto*; as demais são do resto da tela
                if (classe.startsWith("estudo") || classe.startsWith("est-")) {
                    conferidas++;
                    assertTrue(css.contains("." + classe), "o estilo não tem ." + classe);
                }
            }
        }

        assertTrue(conferidas >= 20, "a seção deveria usar bem mais classes: " + conferidas);
    }

    @Test
    @DisplayName("As seis cores das disciplinas existem no estilo (a cor vem de 'disciplina % 6')")
    void coresDasDisciplinas() throws IOException {
        String css = ler("/static/css/tempo-de-estudo.css");

        for (int i = 0; i < 6; i++) {
            assertTrue(css.contains(".est-cor-" + i), "falta .est-cor-" + i);
        }

        assertTrue(ler("/templates/progresso.html").contains("'est-cor-' + ${x.cor}"));
    }

    @Test
    @DisplayName("A navegação volta sempre para a seção, e o Progresso continua com o resto da tela")
    void navegacao() throws IOException {
        String html = ler("/templates/progresso.html");

        assertTrue(html.contains("id=\"tempo-de-estudo\""));
        assertTrue(html.contains("estudo.semanaAnterior") && html.contains("estudo.proximaSemana"));
        assertTrue(html.contains("'#tempo-de-estudo'"), "os links precisam levar de volta à seção");
        assertTrue(html.contains("href=\"/progresso#tempo-de-estudo\""), "falta o atalho 'Esta semana'");

        // o que já existia no Progresso continua lá
        assertTrue(html.contains("Metas de tempo desta semana") && html.contains("Desempenho por disciplina"));
    }

    @Test
    @DisplayName("Os gráficos são de COLUNAS: caixa tracejada (planejado), parte cheia (estudado), régua e números embaixo")
    void graficosDeColunas() throws IOException {
        String html = ler("/templates/progresso.html");
        String css = ler("/static/css/tempo-de-estudo.css");

        // dois gráficos (dias e semanas), cada um com régua, colunas e rótulos
        for (String ponto : new String[]{"est-plot", "est-regua", "est-colunas", "est-coluna", "est-caixa", "est-cheio",
                "est-rotulos", "est-rotulo", "estudo.escalaDosDias.marcas", "estudo.escalaDasSemanas.marcas",
                "estudadoCompacto", "planejadoCompacto"}) {
            assertTrue(html.contains(ponto), "a tela não tem " + ponto);
        }

        // a altura de cada coluna vem do servidor (em %) e as bolinhas da constância, das iniciais dos dias
        assertTrue(html.contains("th:style=\"'height:' + ${d.planejadoPct} + '%'\""));
        assertTrue(html.contains("th:style=\"'bottom:' + ${m.posicaoPct} + '%'\""));
        assertTrue(html.contains("estudo__bolinhas") && html.contains("d.inicial"));

        // o estilo dá um mínimo de altura (estudo pequeno não some) e impede o texto de quebrar linha
        assertTrue(css.contains("min-height"));
        assertTrue(css.contains("white-space: nowrap"));
    }

    @Test
    @DisplayName("Só o 'cumprido' e as disciplinas usam <progress>; no celular some a linha 'de X' para caber")
    void barrasEResponsivo() throws IOException {
        String html = ler("/templates/progresso.html");
        String css = ler("/static/css/tempo-de-estudo.css");

        assertTrue(html.split("<progress class=\"est-barra", -1).length - 1 == 2, "o cumprido e a barra de cada disciplina");
        assertTrue(css.contains("@media (max-width: 600px)") && css.contains(".est-rotulo > em"));
    }
}
