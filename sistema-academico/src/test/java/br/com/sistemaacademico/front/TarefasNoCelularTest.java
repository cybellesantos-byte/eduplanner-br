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
 * No celular a lista de tarefas tem que virar cartões (como a de disciplinas): senão os botões de planejar,
 * editar, concluir e excluir ficam fora da tela. O estilo dos cartões é conferido em DisciplinasNoCelularTest.
 */
@DisplayName("Tarefas no celular: a tabela vira cartões")
class TarefasNoCelularTest {

    private static String tela() throws IOException {
        try (InputStream entrada = TarefasNoCelularTest.class.getResourceAsStream("/templates/tarefas.html")) {
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    @DisplayName("a tabela usa o modo cartões e cada célula diz o que é; as ações ficam na célula de ações")
    void cadaCelulaTemRotulo() throws IOException {
        String html = tela();
        assertTrue(html.contains("<table class=\"data-table data-table--cartoes\">"), "a tabela não vira cartões");

        String corpo = html.substring(html.indexOf("<tbody"), html.indexOf("</tbody>"));
        List<String> rotulos = new ArrayList<>();
        Matcher celula = Pattern.compile("<td\\s+data-label=\"([^\"]+)\"").matcher(corpo);
        while (celula.find()) {
            rotulos.add(celula.group(1));
        }

        assertEquals(List.of("Tarefa", "Entrega", "Prioridade", "Status"), rotulos);
        assertTrue(corpo.contains("<td class=\"actions\">"), "faltou a célula de ações");
    }
}
