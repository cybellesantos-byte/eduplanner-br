package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.config.Transacao;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.model.EtapaAtividade;
import br.com.sistemaacademico.service.CronometroService;
import br.com.sistemaacademico.service.DisciplinaService;
import br.com.sistemaacademico.service.PlanejamentoService;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.spy;

/**
 * PostgreSQL de verdade: "tudo ou nada" só se prova com um banco que desfaz de verdade.
 * Sem Docker, é ignorado.
 */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Transação e soma de faltas (no banco real)")
class TransacaoNoBancoTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private final DisciplinaRepository disciplinas = new DisciplinaRepositoryJdbc();
    private final AtividadePlanejadaRepository atividades = new AtividadePlanejadaRepositoryJdbc();
    private final EtapaAtividadeRepository etapas = new EtapaAtividadeRepositoryJdbc();
    private final SessaoEstudoRepository sessoes = new SessaoEstudoRepositoryJdbc();

    private Long ana;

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
    void prepararConta() throws SQLException {
        executar("DELETE FROM usuarios");
        executar("INSERT INTO usuarios (nome, email, senha, ativo, data_criacao, data_atualizacao) VALUES "
                + "('Ana', 'ana@exemplo.com', 'hash', true, now(), now())");

        ana = Long.valueOf(consultar("SELECT id FROM usuarios WHERE email = 'ana@exemplo.com'"));
    }

    // ------------------------------------------------------------------ a Transacao em si

    @Test
    @DisplayName("Se um passo falha, os passos anteriores são desfeitos")
    void falhaDesfazTudo() throws SQLException {
        assertThrows(IllegalStateException.class, () -> Transacao.executar(() -> {
            disciplinas.salvar(disciplina("Cálculo"));
            disciplinas.salvar(disciplina("Física"));

            throw new IllegalStateException("falhou no meio");
        }));

        assertEquals("0", consultar("SELECT count(*) FROM disciplinas"));
    }

    @Test
    @DisplayName("Se tudo dá certo, tudo é gravado de uma vez")
    void sucessoGravaTudo() throws SQLException {
        Transacao.executar(() -> {
            disciplinas.salvar(disciplina("Cálculo"));
            disciplinas.salvar(disciplina("Física"));
        });

        assertEquals("2", consultar("SELECT count(*) FROM disciplinas"));
    }

    @Test
    @DisplayName("Dentro da transação todos os passos usam a mesma conexão; fora, cada um usa a sua")
    void mesmaConexaoSoDentro() throws SQLException {
        Connection[] dentro = new Connection[2];

        Transacao.executar(() -> {
            try (Connection a = DatabaseConnection.getConnection();
                 Connection b = DatabaseConnection.getConnection()) {
                dentro[0] = a;
                dentro[1] = b;

                assertTrue(!a.isClosed(), "close() dentro da transação não pode fechar a conexão");
            } catch (SQLException e) {
                throw new RepositoryException("falha no teste", e);
            }
        });

        assertSame(dentro[0], dentro[1]);

        try (Connection x = DatabaseConnection.getConnection();
             Connection y = DatabaseConnection.getConnection()) {
            assertTrue(x != y, "fora da transação cada pedido recebe uma conexão própria");
        }
    }

    @Test
    @DisplayName("Uma transação dentro de outra participa da primeira (se a de fora falha, tudo é desfeito)")
    void transacaoAninhadaParticipa() throws SQLException {
        assertThrows(IllegalStateException.class, () -> Transacao.executar(() -> {
            Transacao.executar(() -> disciplinas.salvar(disciplina("Cálculo")));

            throw new IllegalStateException("falhou depois do bloco interno");
        }));

        assertEquals("0", consultar("SELECT count(*) FROM disciplinas"));
    }

    @Test
    @DisplayName("Depois de uma falha, a conexão volta ao normal: o próximo gravar funciona e fica gravado")
    void depoisDaFalhaTudoVoltaAoNormal() throws SQLException {
        assertThrows(IllegalStateException.class, () -> Transacao.executar(() -> {
            disciplinas.salvar(disciplina("Descartada"));
            throw new IllegalStateException("falhou");
        }));

        disciplinas.salvar(disciplina("Gravada"));

        assertEquals("1", consultar("SELECT count(*) FROM disciplinas"));
    }

    // ------------------------------------------------------------------ copiar semana

    @Test
    @DisplayName("Copiar semana: se copiar uma etapa falha, nenhuma atividade da cópia fica gravada")
    void copiarSemanaDesfazTudo() throws SQLException {
        LocalDate hoje = Agora.hoje();

        AtividadePlanejada original = new AtividadePlanejada();
        original.setUsuarioId(ana);
        original.setDia(hoje);
        original.setTitulo("Estudar limites");
        original = atividades.salvar(original);

        EtapaAtividade etapa = new EtapaAtividade();
        etapa.setUsuarioId(ana);
        etapa.setAtividadeId(original.getId());
        etapa.setTitulo("Ler capítulo 1");
        etapas.salvar(etapa);

        EtapaAtividadeRepository etapasQueFalham = new EtapaAtividadeRepositoryJdbc() {
            @Override
            public EtapaAtividade salvar(EtapaAtividade nova) {
                throw new RepositoryException("falha simulada ao copiar a etapa");
            }
        };

        PlanejamentoService servico = new PlanejamentoService(
                atividades, etapasQueFalham, sessoes, new TarefaRepositoryJdbc(),
                new DisciplinaService(disciplinas), new EventoRepositoryJdbc());

        assertThrows(RepositoryException.class, () -> servico.copiarSemanaAnterior(ana, hoje.plusWeeks(1)));

        assertEquals("1", consultar("SELECT count(*) FROM atividades_planejadas"),
                "só a original pode existir: a cópia da atividade tem de ter sido desfeita");
    }

    // ------------------------------------------------------------------ encerrar cronômetro

    @Test
    @DisplayName("Encerrar cronômetro: se concluir a atividade falha, a sessão continua em andamento")
    void encerrarCronometroDesfazTudo() throws SQLException {
        AtividadePlanejada atividade = new AtividadePlanejada();
        atividade.setUsuarioId(ana);
        atividade.setDia(Agora.hoje());
        atividade.setTitulo("Estudar limites");
        atividade = atividades.salvar(atividade);

        executar("INSERT INTO sessoes_estudo (usuario_id, modo, iniciada_em, retomada_em, atividade_id) "
                + "VALUES (" + ana + ", 'LIVRE', now() - interval '10 minutes', now() - interval '10 minutes', "
                + atividade.getId() + ")");

        AtividadePlanejadaRepository atividadesQueFalham = spy(atividades);
        doThrow(new RepositoryException("falha simulada ao concluir a atividade"))
                .when(atividadesQueFalham).marcarConcluida(anyLong(), anyLong(), anyBoolean());

        CronometroService servico = new CronometroService(
                sessoes, atividadesQueFalham, new DisciplinaService(disciplinas));

        assertThrows(RepositoryException.class, () -> servico.finalizar(ana, true));

        assertEquals("1", consultar("SELECT count(*) FROM sessoes_estudo WHERE finalizada_em IS NULL"),
                "a sessão não pode ter ficado encerrada se a atividade não foi concluída");
    }

    // ------------------------------------------------------------------ soma de faltas

    @Test
    @DisplayName("Somar faltas: respeita a faixa de 0 até o total de aulas e só mexe no que é da pessoa")
    void somarFaltasRespeitaAFaixa() {
        Disciplina d = disciplinas.salvar(disciplina("Cálculo"));
        Long outra = d.getId();

        assertTrue(disciplinas.somarFaltas(outra, ana, 30), "chegar exatamente em 30 de 30 vale");
        assertEquals(30, disciplinas.buscarPorId(outra).orElseThrow().getFaltas());

        assertTrue(!disciplinas.somarFaltas(outra, ana, 1), "passar do total de aulas não vale");
        assertEquals(30, disciplinas.buscarPorId(outra).orElseThrow().getFaltas());

        assertTrue(disciplinas.somarFaltas(outra, ana, -30));
        assertTrue(!disciplinas.somarFaltas(outra, ana, -1), "ficar abaixo de zero não vale");
        assertEquals(0, disciplinas.buscarPorId(outra).orElseThrow().getFaltas());

        assertTrue(!disciplinas.somarFaltas(outra, ana + 999, 1), "disciplina de outra pessoa não é alterada");
        assertEquals(0, disciplinas.buscarPorId(outra).orElseThrow().getFaltas());
    }

    @Test
    @DisplayName("Somar faltas ao mesmo tempo: 2 pessoas clicando 10 vezes cada contam 20, nenhuma se perde")
    void somarFaltasAoMesmoTempo() throws Exception {
        Disciplina d = disciplinas.salvar(disciplina("Cálculo"));

        int clicksPorThread = 10;
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch largada = new CountDownLatch(1);

        try {
            List<Future<Integer>> futuros = List.of(
                    pool.submit(() -> clicar(d.getId(), largada, clicksPorThread)),
                    pool.submit(() -> clicar(d.getId(), largada, clicksPorThread)));

            largada.countDown();

            for (Future<Integer> futuro : futuros) {
                assertEquals(clicksPorThread, futuro.get(), "todos os cliques cabem na faixa e devem valer");
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(2 * clicksPorThread, disciplinas.buscarPorId(d.getId()).orElseThrow().getFaltas());
    }

    private int clicar(Long disciplinaId, CountDownLatch largada, int vezes) throws InterruptedException {
        largada.await();

        int validos = 0;
        for (int i = 0; i < vezes; i++) {
            if (disciplinas.somarFaltas(disciplinaId, ana, 1)) {
                validos++;
            }
        }

        return validos;
    }

    // ------------------------------------------------------------------ apoio

    private Disciplina disciplina(String nome) {
        LocalDateTime agora = LocalDateTime.of(2026, 11, 18, 9, 0);

        return new Disciplina(null, nome, "Prof. A", 60, 30, 0, ana, agora, agora);
    }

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
