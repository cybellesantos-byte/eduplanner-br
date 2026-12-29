package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * No "Fale com a gente", o aviso "Seu nome e e-mail vão junto..." aparecia com a letra grande, maior que o resto da
 * tela, porque era um parágrafo sem estilo próprio. Agora ele usa a classe {@code form-nota}, com letra pequena.
 */
@DisplayName("Fale com a gente: o aviso do formulário tem letra pequena")
class NotaDoFormularioTest {

    private static String ler(String caminho) throws IOException {
        try (InputStream in = NotaDoFormularioTest.class.getResourceAsStream(caminho)) {
            assertTrue(in != null, "não achei " + caminho);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("o parágrafo do aviso usa a classe form-nota")
    void oAvisoUsaAClasse() throws IOException {
        String pagina = ler("/templates/fale-conosco.html");

        assertTrue(Pattern.compile("<p class=\"[^\"]*\\bform-nota\\b[^\"]*\">\\s*Seu nome e e-mail").matcher(pagina).find(),
                "o aviso 'Seu nome e e-mail...' precisa estar num <p> com a classe form-nota");
    }

    @Test
    @DisplayName("a classe form-nota existe no CSS, com letra menor que 16 px")
    void aClasseTemLetraPequena() throws IOException {
        String css = ler("/static/css/appPages.css");

        Matcher m = Pattern.compile("(?s)\\.form-nota\\s*\\{([^}]*)\\}").matcher(css);
        assertTrue(m.find(), "appPages.css não tem a regra .form-nota");

        Matcher tamanho = Pattern.compile("font-size:\\s*(\\d+(?:\\.\\d+)?)px").matcher(m.group(1));
        assertTrue(tamanho.find(), ".form-nota precisa definir font-size em px");
        assertTrue(Double.parseDouble(tamanho.group(1)) < 16, "a letra do aviso precisa ser menor que a do texto comum");
    }
}
