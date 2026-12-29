package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Salvar ao escolher e telas de uma coluna: o que o navegador faz")
class AutosaveFrontTest {

    private static final Path RECURSOS = Path.of("src", "main", "resources");

    private static String ler(Path arquivo) throws IOException {
        return Files.readString(arquivo, StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("A cor e o modo mudam na tela NA HORA (antes de o servidor responder) e o servidor grava em seguida")
    void corEModoMudamNaHora() throws IOException {
        String js = ler(RECURSOS.resolve("static").resolve("js").resolve("autosave.js"));

        assertTrue(js.contains("document.documentElement.dataset.cor = form.elements.temaCor.value"));
        assertTrue(js.contains("document.documentElement.dataset.modo = form.elements.temaModo.value"));
        assertTrue(js.contains("Accept: 'application/json'"), "pede JSON, para o servidor não redirecionar");
        assertTrue(js.contains("method: 'POST'") && js.contains("same-origin"));
    }

    @Test
    @DisplayName("Se o servidor recusar, a tela avisa e recarrega para mostrar o que realmente está salvo")
    void recusaRecarrega() throws IOException {
        String js = ler(RECURSOS.resolve("static").resolve("js").resolve("autosave.js"));

        assertTrue(js.contains("if (!resposta.ok) throw") && js.contains("location.reload()"));
        assertTrue(!js.contains("innerHTML"), "nada é escrito como HTML");
    }

    @Test
    @DisplayName("Os formulários de Configurações mantêm um botão dentro de <noscript> (reserva sem JavaScript)")
    void botaoDeReserva() throws IOException {
        String html = ler(RECURSOS.resolve("templates").resolve("configuracoes.html"));

        assertTrue(Pattern.compile("data-autosave=\"cor\".*?<noscript>.*?</noscript>", Pattern.DOTALL).matcher(html).find());
        assertTrue(Pattern.compile("data-autosave=\"modo\".*?<noscript>.*?</noscript>", Pattern.DOTALL).matcher(html).find());
        assertTrue(Pattern.compile("data-autosave=\"avisos\".*?<noscript>.*?</noscript>", Pattern.DOTALL).matcher(html).find());
    }

    @Test
    @DisplayName("As duas telas são uma coluna de largura limitada, e o interruptor tem foco visível para quem usa o teclado")
    void colunaEAcessibilidade() throws IOException {
        String css = ler(RECURSOS.resolve("static").resolve("css").resolve("avisos.css"));

        assertTrue(Pattern.compile("\\.page-content\\.page-content--estreito\\s*\\{[^}]*max-width:\\s*800px", Pattern.DOTALL).matcher(css).find(),
                "precisa de duas classes: o .page-content do appPages.css vem depois e tem max-width: 1500px");
        assertTrue(css.contains(".avatar.avatar--grande"), "o .avatar do appPages.css vem depois e venceria o avatar grande");
        assertTrue(css.contains(".setting-row--interruptor input[type=\"checkbox\"]:focus-visible"));
    }
}
