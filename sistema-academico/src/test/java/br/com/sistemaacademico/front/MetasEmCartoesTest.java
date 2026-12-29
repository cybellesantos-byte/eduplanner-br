package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Tela Metas: cada meta é um cartão em grade (a barra não ocupa a tela toda)")
class MetasEmCartoesTest {

    private static String regra(String css, String seletor) {
        int i = css.indexOf(seletor + " {");
        assertTrue(i >= 0, "faltou a regra " + seletor);

        return css.substring(i, css.indexOf('}', i));
    }

    @Test
    @DisplayName("a lista é uma grade de colunas automáticas e cada meta tem borda e cantos redondos")
    void gradeDeCartoes() throws Exception {
        String css = Files.readString(Path.of("src/main/resources/static/css/metas.css"));

        String lista = regra(css, ".meta-tempo-lista");
        assertTrue(lista.contains("display: grid") && lista.contains("auto-fill"),
                "a lista de metas tem de ser uma grade que quebra em colunas");

        String meta = regra(css, ".meta-tempo");
        assertTrue(meta.contains("border:") && meta.contains("border-radius"),
                "cada meta tem de parecer um cartão");
    }
}
