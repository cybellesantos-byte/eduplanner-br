package br.com.sistemaacademico.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * O CI roda código de terceiros (as "actions") com acesso ao repositório. Uma tag como "@v4" pode ser movida por
 * quem controla a action; o SHA do commit, não. E o Dependabot é quem avisa quando uma versão nova (ou uma
 * correção de segurança) sai: sem ele, as dependências envelhecem em silêncio.
 *
 * Este teste lê os arquivos de .github e recusa o que enfraqueceria isso.
 */
@DisplayName("CI: actions fixadas por SHA, Dependabot ligado e sem permissão de escrita")
class CiSeguroTest {

    private static final Path GITHUB = Path.of("..", ".github");

    private static final Pattern USES = Pattern.compile("(?m)^\\s*(?:-\\s*)?uses:\\s*(\\S+)");
    private static final Pattern SHA_COMPLETO = Pattern.compile("^[^@]+@[0-9a-f]{40}$");
    private static final Pattern ECOSSISTEMA = Pattern.compile("(?m)^\\s*-?\\s*package-ecosystem:\\s*(\\S+)");
    private static final Pattern PERMISSAO_DE_ESCRITA = Pattern.compile("(?m)^\\s+[a-z-]+:\\s*write\\s*$");

    private static String ler(Path arquivo) throws IOException {
        assertTrue(Files.exists(arquivo), "não achei " + arquivo.toAbsolutePath().normalize()
                + " (o teste roda na pasta sistema-academico)");

        return Files.readString(arquivo, StandardCharsets.UTF_8);
    }

    private static List<Path> workflows() throws IOException {
        Path pasta = GITHUB.resolve("workflows");
        assertTrue(Files.isDirectory(pasta), "não achei " + pasta.toAbsolutePath().normalize());

        try (Stream<Path> arquivos = Files.list(pasta)) {
            return arquivos.filter(p -> p.toString().endsWith(".yml") || p.toString().endsWith(".yaml")).toList();
        }
    }

    /** As actions de fora usadas no texto (ignora as locais, que começam com "./"). */
    static List<String> actionsDeFora(String yaml) {
        List<String> achadas = new ArrayList<>();
        Matcher m = USES.matcher(yaml);

        while (m.find()) {
            String uso = m.group(1);
            if (!uso.startsWith("./")) {
                achadas.add(uso);
            }
        }

        return achadas;
    }

    static Set<String> ecossistemas(String yaml) {
        Set<String> achados = new TreeSet<>();
        Matcher m = ECOSSISTEMA.matcher(yaml);

        while (m.find()) {
            achados.add(m.group(1));
        }

        return achados;
    }

    @Test
    @DisplayName("Toda action de fora está fixada pelo SHA do commit (e não por uma tag que pode ser movida)")
    void actionsFixadasPorSha() throws IOException {
        int total = 0;

        for (Path workflow : workflows()) {
            for (String uso : actionsDeFora(ler(workflow))) {
                total++;
                assertTrue(SHA_COMPLETO.matcher(uso).matches(),
                        workflow.getFileName() + ": \"" + uso + "\" não está fixada por SHA de 40 caracteres");
            }
        }

        assertTrue(total > 0, "o teste não achou nenhuma action: ele está lendo os arquivos certos?");
    }

    @Test
    @DisplayName("O Dependabot cobre as bibliotecas (maven), as imagens (docker e docker-compose) e as actions")
    void dependabotCobreOsQuatroEcossistemas() throws IOException {
        assertEquals(Set.of("docker", "docker-compose", "github-actions", "maven"),
                ecossistemas(ler(GITHUB.resolve("dependabot.yml"))));
    }

    @Test
    @DisplayName("Os workflows só LEEM o repositório: nenhuma permissão de escrita")
    void semPermissaoDeEscrita() throws IOException {
        for (Path workflow : workflows()) {
            String yaml = ler(workflow);

            assertTrue(yaml.contains("permissions:"), workflow.getFileName() + ": declare as permissões (contents: read)");
            assertFalse(PERMISSAO_DE_ESCRITA.matcher(yaml).find(),
                    workflow.getFileName() + ": tem permissão de escrita (\"write\")");
        }
    }

    // ------------------------------------------------------------------ o próprio leitor

    @Test
    @DisplayName("O leitor enxerga uma action presa a tag e um ecossistema que falta (se não visse, os testes acima nunca falhariam)")
    void leitorEnxergaOsProblemas() {
        List<String> usos = actionsDeFora("""
                steps:
                  - uses: actions/checkout@v4
                  - name: x
                    uses: actions/setup-java@d1374f8ac74474200d16ef8ecee22c7ae7a51880 # v6.3.0
                  - uses: ./.github/acao-local
                """);

        assertEquals(List.of("actions/checkout@v4",
                "actions/setup-java@d1374f8ac74474200d16ef8ecee22c7ae7a51880"), usos);
        assertFalse(SHA_COMPLETO.matcher(usos.get(0)).matches());
        assertTrue(SHA_COMPLETO.matcher(usos.get(1)).matches());

        assertEquals(Set.of("maven"), ecossistemas("updates:\n  - package-ecosystem: maven\n"));
        assertTrue(PERMISSAO_DE_ESCRITA.matcher("permissions:\n  contents: write\n").find());
    }
}
