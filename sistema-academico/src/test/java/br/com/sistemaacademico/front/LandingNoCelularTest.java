package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A página inicial foi escrita só para tela grande: no celular (375 px) o menu do topo passava de 440 px e a página
 * ficava mais larga que a tela, com os botões colados na borda. E os botões "Criar Conta" levavam à tela de LOGIN.
 *
 * Não dá para medir o layout sem um navegador (isso foi conferido à mão, no celular simulado); estes testes seguram
 * o que dá para segurar nos arquivos.
 */
@DisplayName("Página inicial: pensada para o celular e com os links de cadastro certos")
class LandingNoCelularTest {

    private static String ler(String caminho) throws IOException {
        try (InputStream in = LandingNoCelularTest.class.getResourceAsStream(caminho)) {
            assertTrue(in != null, "não achei " + caminho);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** O conteúdo do primeiro bloco "@media (max-width: 720px) { ... }", até a chave que o fecha. */
    private static String blocoDoCelular(String css) {
        int inicio = css.indexOf("@media (max-width: 720px)");
        assertTrue(inicio >= 0, "landing.css não tem a regra para telas de até 720 px");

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
        Matcher m = Pattern.compile("(?s)" + Pattern.quote(seletor) + "\\s*\\{([^}]*)\\}").matcher(bloco);

        while (m.find()) {
            if (m.group(1).replaceAll("\\s+", " ").contains(declaracao)) {
                return true;
            }
        }

        return false;
    }

    @Test
    @DisplayName("No celular o menu de âncoras do topo some (ele passava de 440 px e alargava a página)")
    void menuDoTopoSomeNoCelular() throws IOException {
        assertTrue(regraTem(blocoDoCelular(ler("/static/css/landing.css")), ".header__nav", "display: none"),
                "o .header__nav tem de sumir em telas de até 720 px");
    }

    @Test
    @DisplayName("No celular os botões do topo da página ficam um embaixo do outro, em largura total")
    void botoesDoHeroEmpilhamNoCelular() throws IOException {
        String bloco = blocoDoCelular(ler("/static/css/landing.css"));

        assertTrue(regraTem(bloco, ".hero__actions", "flex-direction: column"), "falta empilhar os botões do hero");
        assertTrue(regraTem(bloco, ".hero__actions", "align-items: stretch"), "falta esticar os botões do hero");
    }

    @Test
    @DisplayName("No celular módulos e rodapé viram uma coluna só, e os links do rodapé têm área de toque")
    void moduloERodapeEmUmaColuna() throws IOException {
        String bloco = blocoDoCelular(ler("/static/css/landing.css"));

        assertTrue(regraTem(bloco, ".modulos__grid", "grid-template-columns: 1fr"), "falta empilhar os módulos");
        assertTrue(regraTem(bloco, ".footer__container", "grid-template-columns: 1fr"), "falta empilhar o rodapé");
        assertTrue(regraTem(bloco, ".footer a", "padding: 12px 0"), "falta a área de toque dos links do rodapé");
    }

    @Test
    @DisplayName("Os botões \"Criar Conta\" levam ao cadastro, e não à tela de login")
    void criarContaLevaAoCadastro() throws IOException {
        String html = ler("/templates/landing.html");

        assertFalse(html.contains("mode=register"), "sobrou um link para /login?mode=register (que mostra o login)");

        Matcher m = Pattern.compile("<a href=\"([^\"]+)\"[^>]*>\\s*Criar Conta[^<]*</a>").matcher(html);
        int achados = 0;

        while (m.find()) {
            achados++;
            assertTrue(m.group(1).equals("/cadastro"), "\"Criar Conta\" aponta para " + m.group(1));
        }

        assertTrue(achados >= 2, "esperava os botões Criar Conta do topo e do hero, achei " + achados);
    }

    @Test
    @DisplayName("Os dois círculos decorativos usam a classe certa (um erro de digitação o tirava do lugar e empurrava o texto para a direita)")
    void circulosDecorativos() throws IOException {
        String html = ler("/templates/landing.html");

        assertFalse(html.contains("circlle"), "sobrou o erro de digitação \"circlle\" (três l)");
        assertTrue(html.contains("class=\"hero-blur-circle circle-1\""), "o círculo 1 perdeu a classe hero-blur-circle");
        assertTrue(html.contains("class=\"hero-blur-circle circle-2\""), "o círculo 2 perdeu a classe hero-blur-circle");

        String css = ler("/static/css/landing.css");
        Matcher regra = Pattern.compile("(?s)\\.hero-blur-circle\\s*\\{([^}]*)\\}").matcher(css);
        assertTrue(regra.find() && regra.group(1).contains("position: absolute"),
                "os círculos precisam ser absolutos, senão entram na linha do hero e empurram o texto");
    }

    @Test
    @DisplayName("Nenhum conteúdo inventado: números, depoimentos de gente que não existe, imagens e galeria de exemplo")
    void semConteudoInventado() throws IOException {
        String html = ler("/templates/landing.html");

        for (String inventado : new String[]{"98%", "500+", "Mariana Costa", "Lucas Almeida", "Beatriz Lima", "Social Proof",
                "Imagem Módulo", "Representação visual", "Zero Prazos", "Junte-se a outros estudantes"}) {
            assertFalse(html.contains(inventado), "conteúdo inventado na página inicial: \"" + inventado + "\"");
        }
    }

    @Test
    @DisplayName("Todo link interno (#algo) da página leva a uma seção que existe")
    void ancorasResolvem() throws IOException {
        String html = ler("/templates/landing.html");
        Matcher links = Pattern.compile("href=\"#([a-z-]+)\"").matcher(html);
        int achados = 0;

        while (links.find()) {
            achados++;
            assertTrue(html.contains("id=\"" + links.group(1) + "\""),
                    "o link #" + links.group(1) + " não leva a nenhuma seção (id ausente)");
        }

        assertTrue(achados >= 4, "esperava os links do menu, achei " + achados);
    }

    @Test
    @DisplayName("Cada módulo descreve o que o sistema faz, e o Cronômetro (que não aparecia) está na lista")
    void modulosDescrevemOQueExiste() throws IOException {
        String html = ler("/templates/landing.html");

        for (String modulo : new String[]{"Planejamento da semana", "Cronômetro de estudo", "Tarefas", "Disciplinas e faltas",
                "Metas e progresso", "Anotações"}) {
            assertTrue(html.contains("<h3>" + modulo + "</h3>"), "falta o módulo \"" + modulo + "\"");
        }

        assertFalse(html.contains("Agenda e Eventos"), "a Agenda virou parte do Planejamento e não existe mais como módulo");
    }

    @Test
    @DisplayName("Os módulos ficam numa grade de cartões, e a seção repetida \"O que você ganha\" saiu")
    void modulosEmGradeSemBeneficios() throws IOException {
        String html = ler("/templates/landing.html");

        assertTrue(html.contains("class=\"modulos__grid\""), "falta a grade de módulos");
        assertFalse(html.contains("module-row"), "sobrou o layout antigo de blocos alternados");
        assertFalse(html.contains("id=\"beneficios\""), "a seção de benefícios repetia os módulos e deveria ter saído");
    }

    @Test
    @DisplayName("O menu diz \"Módulos\", com acento")
    void menuComAcento() throws IOException {
        assertFalse(ler("/templates/landing.html").contains(">Modulos<"), "\"Modulos\" sem acento no menu");
    }
}
