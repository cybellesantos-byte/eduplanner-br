package br.com.sistemaacademico.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** O dashboard tem um menu próprio: ele precisa levar aos mesmos lugares que o das outras telas. */
class MenuDoDashboardTest {

    private static Set<String> destinos(String arquivo, String inicio) throws IOException {
        String html = Files.readString(Path.of("src/main/resources/templates", arquivo), StandardCharsets.UTF_8);
        int de = html.indexOf(inicio);
        String menu = html.substring(de, html.indexOf("</aside>", de));
        var achados = Pattern.compile("(?:href|action)=\"(/[^\"]*)\"").matcher(menu);
        Set<String> destinos = new TreeSet<>();
        while (achados.find()) {
            destinos.add(achados.group(1));
        }
        return destinos;
    }

    @Test
    void temOsMesmosItensDasOutrasTelas() throws IOException {
        assertEquals(
                destinos("fragmentos/app.html", "<aside class=\"app-sidebar\""),
                destinos("dashboard.html", "<aside class=\"sidebar\""));
    }
}
