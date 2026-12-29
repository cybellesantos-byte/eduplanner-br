package br.com.sistemaacademico;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.config.AppConfig;
import br.com.sistemaacademico.config.ConfiguracaoServidor;
import br.com.sistemaacademico.config.ConfiguracaoDeSessao;
import br.com.sistemaacademico.config.MapeadorJson;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.controller.LandingController;
import br.com.sistemaacademico.security.GeradorTokenJwt;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import br.com.sistemaacademico.config.DatabaseConnection;
import io.javalin.Javalin;
import io.javalin.json.JavalinJackson;
import io.javalin.http.staticfiles.Location;
import io.javalin.rendering.template.JavalinThymeleaf;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.time.Duration;

public class Application {

    /** Na hospedagem, a primeira conexão às vezes cai ("Broken pipe") e a seguinte funciona. */
    private static final int TENTATIVAS_DE_LIGAR_O_BANCO = 5;
    private static final Duration ESPERA_ENTRE_TENTATIVAS = Duration.ofSeconds(5);

    /**
     * Liga o banco e aplica as migrações, tentando algumas vezes. Se o banco estiver fora do ar ou a
     * configuração estiver errada, escreve UMA mensagem clara e encerra, em vez de
     * despejar a pilha de erros do Flyway/Hikari e deixar o sistema pela metade.
     */
    private static void prepararBancoOuEncerrar() {
        try {
            tentarVariasVezes(MigracaoBanco::executar, TENTATIVAS_DE_LIGAR_O_BANCO, ESPERA_ENTRE_TENTATIVAS);

        } catch (RuntimeException e) {
            logger.error(
                    "Não foi possível preparar o banco de dados. Confira se o PostgreSQL "
                            + "está ligado e se DB_URL, DB_USER e DB_PASSWORD estão corretos. "
                            + "Motivo: {}",
                    motivoDaFalha(e)
            );
            DatabaseConnection.fechar();
            System.exit(1);
        }
    }

    /**
     * Roda a tarefa até dar certo, no máximo {@code tentativas} vezes. Entre uma e outra, fecha o pool
     * (para a próxima abrir conexões novas) e espera. Se todas falharem, lança o último erro.
     */
    public static void tentarVariasVezes(Runnable tarefa, int tentativas, Duration espera) {
        for (int tentativa = 1; ; tentativa++) {
            try {
                tarefa.run();
                return;

            } catch (RuntimeException e) {
                if (tentativa >= tentativas) {
                    throw e;
                }

                logger.warn("Banco ainda não respondeu (tentativa {} de {}). Motivo: {}",
                        tentativa, tentativas, motivoDaFalha(e));
                DatabaseConnection.fechar();

                try {
                    Thread.sleep(espera);
                } catch (InterruptedException interrompido) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    /** A primeira linha da causa mais profunda (sem pilha, sem senha). */
    public static String motivoDaFalha(Throwable erro) {
        Throwable raiz = erro;

        while (raiz.getCause() != null && raiz.getCause() != raiz) {
            raiz = raiz.getCause();
        }

        String mensagem = raiz.getMessage() != null
                ? raiz.getMessage()
                : raiz.getClass().getSimpleName();

        return mensagem.lines().findFirst().orElse(mensagem);
    }

    private static final Logger logger =
            LoggerFactory.getLogger(Application.class);

    public static void main(String[] args) {

        // Fuso inválido derruba a partida (melhor que errar o dia em silêncio).
        Agora.validarConfiguracao();

        GeradorTokenJwt.validarConfiguracao();

        prepararBancoOuEncerrar();

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        // Datas em texto ISO ("2027-03-15", "2027-03-20T14:00:00") e não em lista
        // de números ([2027, 3, 15]), que é o padrão do Jackson e ruim para quem
        // consome a API.
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        Javalin app = Javalin.create(config -> {

            config.jsonMapper(new MapeadorJson(new JavalinJackson(objectMapper, false)));

            config.staticFiles.add(arquivos -> {
                arquivos.directory = "/static";
                arquivos.location = Location.CLASSPATH;
                // CSS, JS e imagens ficam 10 min no aparelho, sem perguntar de novo a cada tela.
                arquivos.headers = Map.of("Cache-Control", "max-age=600");
            });

            config.fileRenderer(new JavalinThymeleaf());

            // Sessão só por cookie, HttpOnly e SameSite=Lax (ver ConfiguracaoDeSessao).
            config.jetty.modifyServletContextHandler(ConfiguracaoDeSessao::aplicar);
            // teto para envio de arquivo (PDF de até 5 MB, mais a folga do formulário)
            config.jetty.multipartConfig.maxFileSize(6, io.javalin.config.SizeUnit.MB);
            config.jetty.multipartConfig.maxTotalRequestSize(7, io.javalin.config.SizeUnit.MB);

            // no Javalin 7 as rotas são registradas aqui, antes de o sistema ligar
            config.routes.get("/", new LandingController()::index);
            AppConfig.configurar(config.routes);
        });


        // Ao desligar (Ctrl+C, "docker stop"): para de aceitar pedidos, deixa os que
        // estão em andamento terminarem e só então fecha o banco. Sem isto, o
        // processo era cortado no meio de gravações.
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("Desligando o sistema...");
            app.stop();
            DatabaseConnection.fechar();
            logger.info("Sistema desligado.");
        }, "desligamento"));

        app.start(ConfiguracaoServidor.lerPorta());
    }
}