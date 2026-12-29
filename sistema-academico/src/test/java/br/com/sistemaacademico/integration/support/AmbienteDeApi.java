package br.com.sistemaacademico.integration.support;

import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Sobe, sozinho, o ambiente que os testes de integração (*IT) precisam: um
 * PostgreSQL descartável (Testcontainers) e o SISTEMA DE VERDADE, num processo
 * separado, rodando {@code Application.main} exatamente como em produção.
 *
 * Antes, esses testes só funcionavam se a pessoa ligasse o sistema à mão e
 * passasse -Dapi.base.url; sem isso eles falhavam ou nem rodavam, e ninguém
 * percebia. Agora {@code mvn test} cobre também a API de ponta a ponta.
 *
 * Em outro processo (e não dentro do teste) por dois motivos: o sistema usa
 * peças "únicas" (pool de conexões), que os outros testes de banco fecham e
 * reconfiguram; e assim a partida real do sistema também é testada.
 *
 * Para apontar para um sistema que JÁ está no ar, use -Dapi.base.url=http://...
 * Sem Docker, os testes são ignorados (e não falham).
 */
public final class AmbienteDeApi {

    private static final Object TRAVA = new Object();

    private static boolean iniciou = false;
    private static String urlBase = null;
    private static String motivoDaIndisponibilidade = null;

    private static volatile PostgreSQLContainer bancoDoAmbiente;

    /**
     * Conexão com o banco do sistema de teste, para preparar o que a tela não consegue criar
     * (ex.: uma sessão de estudo de várias horas atrás). Chame depois de {@link #urlBase()}.
     */
    public static java.sql.Connection conectarAoBanco() throws java.sql.SQLException {
        return java.sql.DriverManager.getConnection(bancoDoAmbiente.getJdbcUrl(),
                bancoDoAmbiente.getUsername(), bancoDoAmbiente.getPassword());
    }

    private AmbienteDeApi() {
    }

    /** Há ambiente utilizável? (sistema indicado, ou Docker para subir um.) */
    public static boolean disponivel() {
        iniciarSeNecessario();
        return urlBase != null;
    }

    public static String motivoDaIndisponibilidade() {
        iniciarSeNecessario();
        return motivoDaIndisponibilidade;
    }

    public static String urlBase() {
        iniciarSeNecessario();

        if (urlBase == null) {
            throw new IllegalStateException(
                    "Ambiente de integração indisponível: " + motivoDaIndisponibilidade
            );
        }

        return urlBase;
    }

    private static void iniciarSeNecessario() {
        synchronized (TRAVA) {
            if (iniciou) {
                return;
            }
            iniciou = true;

            String indicada = System.getProperty("api.base.url");

            if (indicada != null && !indicada.isBlank()) {
                urlBase = indicada;
                return;
            }

            if (!dockerDisponivel()) {
                motivoDaIndisponibilidade = "Docker não está ligado";
                return;
            }

            try {
                urlBase = subirAmbiente(java.util.Map.of());

            } catch (Exception e) {
                // Falha de verdade (e não "sem Docker"): o teste tem de falhar e dizer por quê.
                throw new IllegalStateException(
                        "Não foi possível subir o ambiente de integração: " + e.getMessage(), e
                );
            }
        }
    }

    private static boolean dockerDisponivel() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable e) {
            return false;
        }
    }

    /** Outro sistema, com o seu próprio banco, ligado com as variáveis a mais informadas. */
    public static String subirComVariaveis(java.util.Map<String, String> variaveis) throws Exception {
        return subirAmbiente(variaveis);
    }

    private static String subirAmbiente(java.util.Map<String, String> variaveis) throws Exception {
        PostgreSQLContainer banco =
                new PostgreSQLContainer(DockerImageName.parse("postgres:16"));
        banco.start();
        if (variaveis.isEmpty()) {
            bancoDoAmbiente = banco;
        }

        int porta = portaLivre();
        Path log = Path.of("target", variaveis.isEmpty() ? "api-de-integracao.log" : "api-com-variaveis.log");
        Files.createDirectories(log.getParent());

        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();

        ProcessBuilder processo = new ProcessBuilder(
                java,
                "-cp", System.getProperty("java.class.path"),
                "br.com.sistemaacademico.Application"
        );
        processo.environment().put("PORT", String.valueOf(porta));
        processo.environment().put("DB_URL", banco.getJdbcUrl());
        processo.environment().put("DB_USER", banco.getUsername());
        processo.environment().put("DB_PASSWORD", banco.getPassword());
        processo.environment().put("JWT_SECRET", UUID.randomUUID() + "-" + UUID.randomUUID());
        // os testes criam dezenas de contas do mesmo computador: o freio de cadastro (20 por janela) não pode travá-los
        processo.environment().put("LIMITE_CADASTRO_POR_ORIGEM", "100000");
        processo.environment().putAll(variaveis);
        processo.redirectErrorStream(true);
        processo.redirectOutput(log.toFile());

        Process sistema = processo.start();

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            sistema.destroy();
            banco.stop();
        }, "encerra-ambiente-de-integracao"));

        String url = "http://localhost:" + porta;
        esperarFicarPronto(url, sistema, log);

        return url;
    }

    private static void esperarFicarPronto(String url, Process sistema, Path log) throws Exception {
        HttpClient cliente = HttpClient.newHttpClient();
        HttpRequest pedido = HttpRequest.newBuilder(URI.create(url + "/saude"))
                .timeout(Duration.ofSeconds(3))
                .GET()
                .build();

        long limite = System.currentTimeMillis() + 90_000;

        while (System.currentTimeMillis() < limite) {
            if (!sistema.isAlive()) {
                throw new IllegalStateException(
                        "o sistema encerrou ao ligar. Fim do log:\n" + fimDoLog(log)
                );
            }

            try {
                if (cliente.send(pedido, HttpResponse.BodyHandlers.discarding()).statusCode() == 200) {
                    return;
                }
            } catch (IOException ainda) {
                // ainda subindo
            }

            Thread.sleep(500);
        }

        sistema.destroy();
        throw new IllegalStateException("o sistema não ficou pronto em 90 s. Fim do log:\n" + fimDoLog(log));
    }

    private static String fimDoLog(Path log) {
        try {
            List<String> linhas = Files.readAllLines(log);
            return String.join("\n", linhas.subList(Math.max(0, linhas.size() - 15), linhas.size()));
        } catch (IOException e) {
            return "(log ilegível)";
        }
    }

    private static int portaLivre() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }
}