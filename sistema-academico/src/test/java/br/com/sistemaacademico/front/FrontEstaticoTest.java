package br.com.sistemaacademico.front;

import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusDisciplina;
import br.com.sistemaacademico.enums.StatusTarefa;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Confere o front SEM abrir navegador: o que as telas oferecem tem de bater com o
 * que o sistema aceita, e os arquivos estáticos não podem pesar à toa.
 *
 * Nasceu de bugs reais: a tela de tarefas oferecia a prioridade "NORMAL" (que o
 * sistema não conhece; o certo é MEDIA), então salvar com o valor padrão falhava, e
 * tarefas de prioridade média ficavam sem selo na tabela.
 */
@DisplayName("Front: valores das telas e arquivos estáticos")
class FrontEstaticoTest {

    private static final Path RECURSOS = Path.of("src", "main", "resources");
    private static final Path TEMPLATES = RECURSOS.resolve("templates");
    private static final Path ESTATICOS = RECURSOS.resolve("static");

    private static final long LIMITE_DE_PESO_EM_BYTES = 300 * 1024;

    private static final Pattern EXTENSOES_DE_IMAGEM =
            Pattern.compile(".*\\.(png|jpe?g|webp|svg|gif|ico)$", Pattern.CASE_INSENSITIVE);

    // ------------------------------------------------------------ apoio

    private static String ler(Path arquivo) throws IOException {
        return Files.readString(arquivo, StandardCharsets.UTF_8);
    }

    private static Set<String> opcoesDoSelect(String html, String nomeDoSelect) {
        Matcher select = Pattern
                .compile("(?s)<select[^>]*name=\"" + nomeDoSelect + "\"[^>]*>(.*?)</select>")
                .matcher(html);

        assertTrue(select.find(), "select '" + nomeDoSelect + "' não encontrado");

        Set<String> valores = new LinkedHashSet<>();
        Matcher opcao = Pattern.compile("<option[^>]*value=\"([^\"]*)\"").matcher(select.group(1));
        while (opcao.find()) {
            valores.add(opcao.group(1));
        }
        return valores;
    }

    private static Set<String> nomes(Enum<?>[] valores) {
        return Arrays.stream(valores).map(Enum::name).collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static Set<String> comparadosNoTemplate(String html, String expressao) {
        Matcher m = Pattern
                .compile(Pattern.quote(expressao) + "\\s*==\\s*'([A-Z_]+)'")
                .matcher(html);

        Set<String> valores = new LinkedHashSet<>();
        while (m.find()) {
            valores.add(m.group(1));
        }
        return valores;
    }

    private static List<Path> arquivos(Path pasta) throws IOException {
        try (Stream<Path> fluxo = Files.walk(pasta)) {
            return fluxo.filter(Files::isRegularFile).toList();
        }
    }

    // ------------------------------------------- valores das telas (tarefas)

    @Test
    @DisplayName("Tarefas: as prioridades do formulário são exatamente as que o sistema aceita")
    void prioridadesDoFormulario() throws IOException {
        Set<String> oferecidas = opcoesDoSelect(ler(TEMPLATES.resolve("tarefas.html")), "prioridade");

        assertEquals(nomes(PrioridadeTarefa.values()), oferecidas);
    }

    @Test
    @DisplayName("Tarefas: o formulário oferece pendente, em andamento e concluída (ATRASADA é calculada, não escolhida)")
    void statusDoFormulario() throws IOException {
        Set<String> oferecidos = opcoesDoSelect(ler(TEMPLATES.resolve("tarefas.html")), "status");

        Set<String> esperados = nomes(StatusTarefa.values());
        esperados.remove("ATRASADA");

        assertEquals(esperados, oferecidos);
    }

    @Test
    @DisplayName("Tarefas: toda prioridade e todo status têm selo na tabela, e nenhum selo é de valor inexistente")
    void selosDaTabela() throws IOException {
        String html = ler(TEMPLATES.resolve("tarefas.html"));

        assertEquals(
                nomes(PrioridadeTarefa.values()),
                comparadosNoTemplate(html, "tarefa.prioridade.name()")
        );
        assertEquals(
                nomes(StatusTarefa.values()),
                comparadosNoTemplate(html, "tarefa.status.name()")
        );
    }

    @Test
    @DisplayName("Disciplinas: os status do formulário existem no sistema")
    void statusDeDisciplina() throws IOException {
        Set<String> oferecidos = opcoesDoSelect(ler(TEMPLATES.resolve("disciplinas.html")), "status");

        assertEquals(nomes(StatusDisciplina.values()), oferecidos);
    }

    // ------------------------------------------------ arquivos estáticos

    @Test
    @DisplayName("Nenhum arquivo estático passa de 300 KB (antes havia imagens de 5 MB, 28 MB no total)")
    void nenhumArquivoPesaDemais() throws IOException {
        List<String> pesados = arquivos(ESTATICOS).stream()
                .filter(a -> a.toFile().length() > LIMITE_DE_PESO_EM_BYTES)
                .map(a -> a + " (" + a.toFile().length() / 1024 + " KB)")
                .toList();

        assertTrue(pesados.isEmpty(), "arquivos pesados demais: " + pesados);
    }

    @Test
    @DisplayName("Toda imagem citada nas telas e nos CSS existe")
    void imagensCitadasExistem() throws IOException {
        Pattern caminho = Pattern.compile("['\"(]\\s*(/[\\w\\-./]+\\.(?:png|jpe?g|webp|svg|gif|ico))", Pattern.CASE_INSENSITIVE);
        List<String> faltando = new java.util.ArrayList<>();

        for (Path fonte : fontesQueCitamImagens()) {
            Matcher m = caminho.matcher(ler(fonte));
            while (m.find()) {
                String citado = m.group(1);
                if (!Files.exists(ESTATICOS.resolve(citado.substring(1)))) {
                    faltando.add(fonte.getFileName() + " cita " + citado);
                }
            }
        }

        assertTrue(faltando.isEmpty(), "imagens citadas que não existem: " + faltando);
    }

    @Test
    @DisplayName("Nenhuma imagem fica parada sem uso (peso morto no projeto)")
    void semImagemSobrando() throws IOException {
        StringBuilder todasAsFontes = new StringBuilder();
        for (Path fonte : fontesQueCitamImagens()) {
            todasAsFontes.append(ler(fonte)).append('\n');
        }

        List<String> sobrando = arquivos(ESTATICOS).stream()
                .filter(a -> EXTENSOES_DE_IMAGEM.matcher(a.getFileName().toString()).matches())
                .filter(a -> !todasAsFontes.toString().contains(
                        ESTATICOS.relativize(a).toString().replace('\\', '/')))
                .map(a -> ESTATICOS.relativize(a).toString())
                .toList();

        assertTrue(sobrando.isEmpty(), "imagens que ninguém usa: " + sobrando);
    }

    private static List<Path> fontesQueCitamImagens() throws IOException {
        return Stream.concat(arquivos(TEMPLATES).stream(), arquivos(ESTATICOS).stream())
                .filter(a -> {
                    String nome = a.getFileName().toString();
                    return nome.endsWith(".html") || nome.endsWith(".css") || nome.endsWith(".js") || nome.endsWith(".webmanifest");
                })
                .toList();
    }
}