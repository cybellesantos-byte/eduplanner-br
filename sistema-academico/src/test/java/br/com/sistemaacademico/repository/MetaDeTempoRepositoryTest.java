package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.model.MetaDeTempo;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PostgreSQL de verdade: o dono, a meta única por disciplina e os limites moram no banco. Sem Docker, é ignorado. */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("MetaDeTempoRepositoryJdbc (no banco real)")
class MetaDeTempoRepositoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private final MetaDeTempoRepository repositorio = new MetaDeTempoRepositoryJdbc();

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

    @Test
    @DisplayName("Salva, lista (a geral primeiro), atualiza e exclui; a disciplina vazia volta como nula")
    void cicloCompleto() {
        MetaDeTempo deCalculo = repositorio.salvar(new MetaDeTempo(null, ana, calculo, 240));
        MetaDeTempo geral = repositorio.salvar(new MetaDeTempo(null, ana, null, 600));

        List<MetaDeTempo> lista = repositorio.listarPorUsuario(ana);
        assertEquals(List.of(geral.getId(), deCalculo.getId()), lista.stream().map(MetaDeTempo::getId).toList());
        assertNull(lista.get(0).getDisciplinaId());
        assertEquals(calculo, lista.get(1).getDisciplinaId());

        geral.setMinutosPorSemana(720);
        assertTrue(repositorio.atualizar(geral));
        assertEquals(720, repositorio.buscarPorId(geral.getId(), ana).orElseThrow().getMinutosPorSemana());

        assertTrue(repositorio.excluir(geral.getId(), ana));
        assertTrue(repositorio.buscarPorId(geral.getId(), ana).isEmpty());
    }

    @Test
    @DisplayName("O que é de outra pessoa não é encontrado, nem alterado, nem excluído")
    void donoNoBanco() {
        MetaDeTempo daAna = repositorio.salvar(new MetaDeTempo(null, ana, null, 600));

        assertTrue(repositorio.buscarPorId(daAna.getId(), bia).isEmpty());
        assertTrue(repositorio.listarPorUsuario(bia).isEmpty());

        MetaDeTempo invasao = new MetaDeTempo(daAna.getId(), bia, null, 30);
        assertFalse(repositorio.atualizar(invasao));
        assertFalse(repositorio.excluir(daAna.getId(), bia));
        assertEquals(600, repositorio.buscarPorId(daAna.getId(), ana).orElseThrow().getMinutosPorSemana());
    }

    @Test
    @DisplayName("O banco recusa uma segunda meta geral ou uma segunda meta da mesma disciplina")
    void umaMetaPorDisciplina() {
        repositorio.salvar(new MetaDeTempo(null, ana, null, 600));
        repositorio.salvar(new MetaDeTempo(null, ana, calculo, 240));

        assertThrows(RepositoryException.class, () -> repositorio.salvar(new MetaDeTempo(null, ana, null, 60)));
        assertThrows(RepositoryException.class, () -> repositorio.salvar(new MetaDeTempo(null, ana, calculo, 60)));

        // outra pessoa pode ter a sua própria meta geral
        repositorio.salvar(new MetaDeTempo(null, bia, null, 60));
    }

    @Test
    @DisplayName("O banco recusa menos de 30 minutos ou mais de 168 horas por semana")
    void limitesNoBanco() {
        assertThrows(RepositoryException.class, () -> repositorio.salvar(new MetaDeTempo(null, ana, null, 29)));
        assertThrows(RepositoryException.class, () -> repositorio.salvar(new MetaDeTempo(null, ana, null, 10081)));

        repositorio.salvar(new MetaDeTempo(null, ana, null, 30));
        repositorio.salvar(new MetaDeTempo(null, ana, calculo, 10080));
    }

    @Test
    @DisplayName("Apagar a disciplina apaga a meta dela")
    void cascataDaDisciplina() throws SQLException {
        MetaDeTempo deCalculo = repositorio.salvar(new MetaDeTempo(null, ana, calculo, 240));

        executar("DELETE FROM disciplinas WHERE id = " + calculo);

        assertTrue(repositorio.buscarPorId(deCalculo.getId(), ana).isEmpty());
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
