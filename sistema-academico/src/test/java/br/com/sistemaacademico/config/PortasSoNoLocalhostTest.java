package br.com.sistemaacademico.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Os bancos de desenvolvimento e da demonstração têm senha fraca (postgres/postgres, edu/edu), e o Mailpit mostra
 * os links de redefinição de senha. Se a porta for publicada sem o endereço ("5433:5432"), o Docker a abre para a
 * REDE inteira (Wi-Fi do café, da faculdade...). Só "127.0.0.1:5433:5432" limita ao próprio computador.
 *
 * Este teste lê os arquivos de infraestrutura e recusa qualquer porta aberta à rede.
 */
@DisplayName("Portas do Docker: só no localhost")
class PortasSoNoLocalhostTest {

    private static final String SO_ESTE_COMPUTADOR = "127.0.0.1:";

    private static List<String> linhasDe(String arquivo) throws IOException {
        Path caminho = Path.of(arquivo);
        assertTrue(Files.exists(caminho), "não achei " + caminho.toAbsolutePath()
                + " (o teste roda na pasta sistema-academico)");

        return Files.readAllLines(caminho, StandardCharsets.UTF_8);
    }

    /** As portas publicadas no docker-compose.yml: as linhas "- ..." logo abaixo de cada "ports:". */
    static List<String> portasDoCompose(List<String> linhas) {
        List<String> portas = new ArrayList<>();
        boolean dentroDePorts = false;

        for (String linha : linhas) {
            String texto = linha.strip();

            if (texto.isEmpty() || texto.startsWith("#")) {
                continue;
            }

            if (texto.equals("ports:")) {
                dentroDePorts = true;
            } else if (dentroDePorts && texto.startsWith("- ")) {
                portas.add(texto.substring(2).strip().replace("\"", "").replace("'", ""));
            } else {
                dentroDePorts = false;
            }
        }

        return portas;
    }

    /** As portas dos "docker run ... -p ..." do script da demonstração. */
    static List<String> portasDoScript(List<String> linhas) {
        Matcher achados = Pattern.compile("-p\\s+\"([^\"]+)\"").matcher(String.join("\n", linhas));
        List<String> portas = new ArrayList<>();

        while (achados.find()) {
            portas.add(achados.group(1));
        }

        return portas;
    }

    @Test
    @DisplayName("docker-compose.yml: toda porta publicada (banco e Mailpit) começa com 127.0.0.1")
    void composeSoNoLocalhost() throws IOException {
        List<String> portas = portasDoCompose(linhasDe("docker-compose.yml"));

        assertFalse(portas.isEmpty(), "o teste não achou nenhuma porta no compose: ele está lendo o arquivo certo?");

        for (String porta : portas) {
            assertTrue(porta.startsWith(SO_ESTE_COMPUTADOR),
                    "porta aberta à rede no docker-compose.yml: \"" + porta + "\" (use \"127.0.0.1:" + porta + "\")");
        }
    }

    @Test
    @DisplayName("subir-demo.ps1: o banco da demonstração é publicado só em 127.0.0.1")
    void demoSoNoLocalhost() throws IOException {
        List<String> portas = portasDoScript(linhasDe("subir-demo.ps1"));

        assertFalse(portas.isEmpty(), "o teste não achou nenhum -p no script: ele está lendo o arquivo certo?");

        for (String porta : portas) {
            assertTrue(porta.startsWith(SO_ESTE_COMPUTADOR),
                    "porta aberta à rede no subir-demo.ps1: \"" + porta + "\"");
        }
    }

    // ------------------------------------------------------------------ o próprio leitor

    @Test
    @DisplayName("O leitor enxerga portas abertas à rede (se ele não visse, o teste acima nunca falharia)")
    void leitorEnxergaPortaAberta() {
        List<String> compose = List.of(
                "services:",
                "  postgres:",
                "    ports:",
                "      - \"5433:5432\"",
                "  mailpit:",
                "    ports:",
                "      # comentário",
                "      - \"127.0.0.1:1025:1025\"",
                "    image: x");

        assertEquals(List.of("5433:5432", "127.0.0.1:1025:1025"), portasDoCompose(compose));
        assertEquals(List.of("5498:5432"), portasDoScript(List.of("docker run -p \"5498:5432\" postgres:16")));
    }
}
