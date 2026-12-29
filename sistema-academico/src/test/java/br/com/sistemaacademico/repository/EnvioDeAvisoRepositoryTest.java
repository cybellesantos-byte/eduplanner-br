package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.model.AssinaturaPush;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PostgreSQL de verdade: a regra "uma vez por dia" mora no banco. Sem Docker, é ignorado. */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("EnvioDeAvisoRepositoryJdbc (reserva diária, no banco real)")
class EnvioDeAvisoRepositoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private static final LocalDate DIA = LocalDate.of(2026, 11, 17);

    private final EnvioDeAvisoRepository envios = new EnvioDeAvisoRepositoryJdbc();
    private final AssinaturaPushRepository assinaturas = new AssinaturaPushRepositoryJdbc();

    private Long ana;
    private Long bia;

    @BeforeAll
    static void apontarParaOBancoDeTeste() {
        System.setProperty("DB_URL", POSTGRES.getJdbcUrl());
        System.setProperty("DB_USER", POSTGRES.getUsername());
        System.setProperty("DB_PASSWORD", POSTGRES.getPassword());

        DatabaseConnection.fechar();
        MigracaoBanco.executar();
    }

    @AfterAll
    static void restaurar() {
        DatabaseConnection.fechar();

        System.clearProperty("DB_URL");
        System.clearProperty("DB_USER");
        System.clearProperty("DB_PASSWORD");
    }

    @BeforeEach
    void prepararContas() throws SQLException {
        executar("DELETE FROM usuarios");
        executar("INSERT INTO usuarios (nome, email, senha, ativo, data_criacao, data_atualizacao) VALUES "
                + "('Ana', 'ana@exemplo.com', 'hash', true, now(), now()), "
                + "('Bia', 'bia@exemplo.com', 'hash', true, now(), now())");

        ana = Long.valueOf(consultar("SELECT id FROM usuarios WHERE email = 'ana@exemplo.com'"));
        bia = Long.valueOf(consultar("SELECT id FROM usuarios WHERE email = 'bia@exemplo.com'"));
    }

    @Test
    @DisplayName("Depois de entregue, o dia está fechado para aquela pessoa")
    void entregueFechaODia() {
        assertTrue(envios.reservar(ana, DIA, 3));

        envios.marcarEntregue(ana, DIA);

        assertFalse(envios.reservar(ana, DIA, 3), "não pode mandar o aviso do dia duas vezes");
        assertFalse(envios.reservar(ana, DIA, 3));
    }

    @Test
    @DisplayName("Sem entrega, permite exatamente 3 tentativas no dia e depois para")
    void limiteDeTentativas() {
        assertTrue(envios.reservar(ana, DIA, 3));
        assertTrue(envios.reservar(ana, DIA, 3));
        assertTrue(envios.reservar(ana, DIA, 3));
        assertFalse(envios.reservar(ana, DIA, 3), "a quarta tentativa tem de ser negada");
    }

    @Test
    @DisplayName("Cada pessoa e cada dia têm a sua própria vez")
    void independentePorPessoaEPorDia() {
        envios.reservar(ana, DIA, 3);
        envios.marcarEntregue(ana, DIA);

        assertTrue(envios.reservar(bia, DIA, 3), "a Bia não é afetada pela Ana");
        assertTrue(envios.reservar(ana, DIA.plusDays(1), 3), "o dia seguinte é novo");
    }

    @Test
    @DisplayName("Dois agendamentos ao mesmo tempo: só UM consegue entregar o aviso do dia (reserva atômica)")
    void reservaEhAtomica() throws Exception {
        envios.reservar(ana, DIA, 1); // limite 1: a primeira cria a linha; as outras devem ser negadas

        ExecutorService pool = Executors.newFixedThreadPool(8);
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<Boolean>> resultados = new java.util.ArrayList<>();

        for (int i = 0; i < 8; i++) {
            Callable<Boolean> tarefa = () -> {
                largada.await();
                return envios.reservar(ana, DIA, 1);
            };
            resultados.add(pool.submit(tarefa));
        }

        largada.countDown();

        long permitidas = 0;
        for (Future<Boolean> r : resultados) {
            if (r.get()) {
                permitidas++;
            }
        }
        pool.shutdown();

        assertEquals(0, permitidas, "com o limite já usado, nenhuma tentativa simultânea pode passar");
    }

    @Test
    @DisplayName("Apaga só os registros mais antigos que a data dada")
    void apagaOsAntigos() throws SQLException {
        envios.reservar(ana, DIA.minusDays(10), 3);
        envios.reservar(ana, DIA, 3);

        envios.apagarAnterioresA(DIA.minusDays(7));

        assertEquals("1", consultar("SELECT count(*) FROM push_envios"));
    }

    @Test
    @DisplayName("Apagar a conta apaga os registros dela (ON DELETE CASCADE)")
    void cascata() throws SQLException {
        envios.reservar(ana, DIA, 3);

        executar("DELETE FROM usuarios WHERE id = " + ana);

        assertEquals("0", consultar("SELECT count(*) FROM push_envios"));
    }

    @Test
    @DisplayName("Lista só as contas ATIVAS que têm aparelho inscrito")
    void listaContasComAparelho() throws SQLException {
        assinaturas.salvar(new AssinaturaPush(null, ana, "https://fcm.googleapis.com/fcm/send/a", "chave-1234567890123", "autenticacao-1234567"));
        assinaturas.salvar(new AssinaturaPush(null, ana, "https://fcm.googleapis.com/fcm/send/b", "chave-1234567890123", "autenticacao-1234567"));
        assinaturas.salvar(new AssinaturaPush(null, bia, "https://fcm.googleapis.com/fcm/send/c", "chave-1234567890123", "autenticacao-1234567"));

        assertEquals(List.of(ana, bia), assinaturas.listarUsuariosComAssinatura(), "sem repetir quem tem dois aparelhos");

        executar("UPDATE usuarios SET ativo = false WHERE id = " + bia);

        assertEquals(List.of(ana), assinaturas.listarUsuariosComAssinatura(), "conta desativada não recebe aviso");
    }

    // ------------------------------------------------------------------ apoio

    private static String consultar(String sql) throws SQLException {
        try (Connection c = abrir(); Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getString(1);
        }
    }

    private static void executar(String sql) throws SQLException {
        try (Connection c = abrir(); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private static Connection abrir() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
