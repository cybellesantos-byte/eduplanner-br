package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.model.MetaDeQuantidade;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PostgreSQL de verdade: o dono, a soma atômica e os limites moram no banco. Sem Docker, é ignorado. */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("MetaDeQuantidadeRepositoryJdbc (no banco real)")
class MetaDeQuantidadeRepositoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private final MetaDeQuantidadeRepository repositorio = new MetaDeQuantidadeRepositoryJdbc();

    private Long ana;
    private Long bia;
    private Long calculo;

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

        executar("INSERT INTO disciplinas (nome, carga_horaria, total_aulas, usuario_id, data_criacao, data_atualizacao) "
                + "VALUES ('Cálculo', 60, 30, " + ana + ", now(), now())");
        calculo = Long.valueOf(consultar("SELECT id FROM disciplinas WHERE usuario_id = " + ana));
    }

    private MetaDeQuantidade nova(Long usuario, String titulo, int alvo, LocalDate prazo, Long disciplina) {
        return repositorio.salvar(new MetaDeQuantidade(null, usuario, titulo, "páginas", alvo, 0, prazo, disciplina));
    }

    @Test
    @DisplayName("Salva e lê de volta, com prazo e disciplina vazios voltando como nulos; lista na ordem de criação")
    void salvaELista() {
        MetaDeQuantidade simples = nova(ana, "Ler o livro", 100, null, null);
        MetaDeQuantidade completa = nova(ana, "Exercícios", 50, LocalDate.of(2030, 5, 7), calculo);

        MetaDeQuantidade lida = repositorio.buscarPorId(simples.getId(), ana).orElseThrow();
        assertEquals("Ler o livro", lida.getTitulo());
        assertEquals("páginas", lida.getUnidade());
        assertEquals(100, lida.getAlvo());
        assertEquals(0, lida.getAtual());
        assertNull(lida.getPrazo());
        assertNull(lida.getDisciplinaId());

        MetaDeQuantidade outra = repositorio.buscarPorId(completa.getId(), ana).orElseThrow();
        assertEquals(LocalDate.of(2030, 5, 7), outra.getPrazo());
        assertEquals(calculo, outra.getDisciplinaId());

        assertEquals(List.of("Ler o livro", "Exercícios"),
                repositorio.listarPorUsuario(ana).stream().map(MetaDeQuantidade::getTitulo).toList());
    }

    @Test
    @DisplayName("Soma e subtrai no banco, nunca abaixo de zero nem acima do teto, e sem mexer em meta de outra pessoa")
    void somaComLimites() {
        MetaDeQuantidade meta = nova(ana, "Ler", 100, null, null);

        assertEquals(20, repositorio.somar(meta.getId(), ana, 20).orElseThrow().getAtual());
        assertEquals(15, repositorio.somar(meta.getId(), ana, -5).orElseThrow().getAtual());
        assertEquals(0, repositorio.somar(meta.getId(), ana, -999).orElseThrow().getAtual(), "não fica negativo");
        assertEquals(150, repositorio.somar(meta.getId(), ana, 150).orElseThrow().getAtual(), "passar da meta é permitido");
        assertEquals(MetaDeQuantidadeRepository.TETO_DO_FEITO, somarAteOTeto(meta.getId()), "chega ao teto e para nele");

        assertTrue(repositorio.somar(meta.getId(), bia, 5).isEmpty(), "meta de outra pessoa");
        assertTrue(repositorio.somar(-1L, ana, 5).isEmpty());
    }

    private int somarAteOTeto(Long id) {
        int atual = 0;
        for (int i = 0; i < 12; i++) {
            atual = repositorio.somar(id, ana, 1_000_000).orElseThrow().getAtual();
        }
        return atual;
    }

    @Test
    @DisplayName("Dois cliques ao mesmo tempo não se perdem (a soma é uma instrução só no banco)")
    void somasSimultaneas() throws Exception {
        MetaDeQuantidade meta = nova(ana, "Ler", 1000, null, null);

        int clientes = 8;
        int cliquesPorCliente = 25;
        ExecutorService pool = Executors.newFixedThreadPool(clientes);
        CountDownLatch largada = new CountDownLatch(1);

        for (int i = 0; i < clientes; i++) {
            pool.submit(() -> {
                largada.await();
                for (int j = 0; j < cliquesPorCliente; j++) {
                    repositorio.somar(meta.getId(), ana, 1);
                }
                return null;
            });
        }

        largada.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(60, java.util.concurrent.TimeUnit.SECONDS));

        assertEquals(clientes * cliquesPorCliente, repositorio.buscarPorId(meta.getId(), ana).orElseThrow().getAtual());
    }

    @Test
    @DisplayName("Atualiza título, unidade, alvo, prazo e disciplina sem mexer no feito; de outra pessoa não atualiza")
    void atualiza() {
        MetaDeQuantidade meta = nova(ana, "Ler", 100, null, null);
        repositorio.somar(meta.getId(), ana, 30);

        meta.setTitulo("Ler tudo");
        meta.setUnidade("capítulos");
        meta.setAlvo(12);
        meta.setPrazo(LocalDate.of(2031, 1, 2));
        meta.setDisciplinaId(calculo);
        assertTrue(repositorio.atualizar(meta));

        MetaDeQuantidade lida = repositorio.buscarPorId(meta.getId(), ana).orElseThrow();
        assertEquals("Ler tudo", lida.getTitulo());
        assertEquals("capítulos", lida.getUnidade());
        assertEquals(12, lida.getAlvo());
        assertEquals(30, lida.getAtual());
        assertEquals(LocalDate.of(2031, 1, 2), lida.getPrazo());
        assertEquals(calculo, lida.getDisciplinaId());

        meta.setPrazo(null);
        meta.setDisciplinaId(null);
        assertTrue(repositorio.atualizar(meta));
        lida = repositorio.buscarPorId(meta.getId(), ana).orElseThrow();
        assertNull(lida.getPrazo());
        assertNull(lida.getDisciplinaId());

        meta.setUsuarioId(bia);
        assertFalse(repositorio.atualizar(meta), "meta de outra pessoa");
    }

    @Test
    @DisplayName("Uma pessoa não vê, não busca e não exclui a meta da outra")
    void isolamentoEExclusao() {
        MetaDeQuantidade meta = nova(ana, "Ler", 100, null, null);

        assertTrue(repositorio.buscarPorId(meta.getId(), bia).isEmpty());
        assertTrue(repositorio.listarPorUsuario(bia).isEmpty());
        assertFalse(repositorio.excluir(meta.getId(), bia));
        assertTrue(repositorio.excluir(meta.getId(), ana));
        assertTrue(repositorio.buscarPorId(meta.getId(), ana).isEmpty());
    }

    @Test
    @DisplayName("Apagar a disciplina NÃO apaga a meta: ela fica sem disciplina. Apagar a conta apaga as metas")
    void apagarDisciplinaMantemAMeta() throws SQLException {
        MetaDeQuantidade meta = nova(ana, "Exercícios", 50, null, calculo);

        executar("DELETE FROM disciplinas WHERE id = " + calculo);

        MetaDeQuantidade lida = repositorio.buscarPorId(meta.getId(), ana).orElseThrow();
        assertNull(lida.getDisciplinaId());

        executar("DELETE FROM usuarios WHERE id = " + ana);
        assertEquals("0", consultar("SELECT count(*) FROM metas_de_quantidade WHERE usuario_id = " + ana));
    }

    @Test
    @DisplayName("O banco recusa quantidade fora de 1 a 1.000.000 mesmo que o serviço falhe")
    void bancoRecusaLimites() {
        assertThrows(RepositoryException.class, () -> nova(ana, "Zero", 0, null, null));
        assertThrows(RepositoryException.class, () -> nova(ana, "Enorme", 1_000_001, null, null));
        assertThrows(RepositoryException.class, () -> repositorio.salvar(
                new MetaDeQuantidade(null, ana, "Negativa", "p", 10, -1, null, null)));
    }

    // ------------------------------------------------------------ apoio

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
