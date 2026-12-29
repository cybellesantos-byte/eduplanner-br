package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.model.Disciplina;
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
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PostgreSQL de verdade: o dono, a meta única por disciplina e os limites moram no banco. Sem Docker, é ignorado. */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Faltas permitidas da disciplina (no banco real)")
class DisciplinaFaltasPermitidasRepositoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private final DisciplinaRepository repositorio = new DisciplinaRepositoryJdbc();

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

    @Test
    @DisplayName("Salva e lê o limite; sem limite volta nulo (e não zero)")
    void salvaELe() {
        Disciplina comLimite = repositorio.salvar(disciplina("Com limite", 15));
        Disciplina semLimite = repositorio.salvar(disciplina("Sem limite", null));

        assertEquals(15, repositorio.buscarPorId(comLimite.getId()).orElseThrow().getFaltasPermitidas());
        assertNull(repositorio.buscarPorId(semLimite.getId()).orElseThrow().getFaltasPermitidas());
    }

    @Test
    @DisplayName("Atualizar troca e remove o limite; lançar falta (que regrava a linha) não o perde")
    void atualiza() {
        Disciplina d = repositorio.salvar(disciplina("Cálculo", 15));

        d.setFaltasPermitidas(20);
        repositorio.atualizar(d);
        assertEquals(20, repositorio.buscarPorId(d.getId()).orElseThrow().getFaltasPermitidas());

        Disciplina lida = repositorio.buscarPorId(d.getId()).orElseThrow();
        lida.setFaltas(3);
        repositorio.atualizar(lida);
        assertEquals(20, repositorio.buscarPorId(d.getId()).orElseThrow().getFaltasPermitidas());

        lida.setFaltasPermitidas(null);
        repositorio.atualizar(lida);
        assertNull(repositorio.buscarPorId(d.getId()).orElseThrow().getFaltasPermitidas());
    }

    @Test
    @DisplayName("O banco recusa limite negativo ou acima do total de aulas, e aceita 0 e o total")
    void regrasNoBanco() throws SQLException {
        Disciplina d = repositorio.salvar(disciplina("Cálculo", null));

        assertThrows(SQLException.class, () -> executar("UPDATE disciplinas SET faltas_permitidas = -1 WHERE id = " + d.getId()));
        assertThrows(SQLException.class, () -> executar("UPDATE disciplinas SET faltas_permitidas = 31 WHERE id = " + d.getId()));

        executar("UPDATE disciplinas SET faltas_permitidas = 0 WHERE id = " + d.getId());
        executar("UPDATE disciplinas SET faltas_permitidas = 30 WHERE id = " + d.getId());
    }

    @Test
    @DisplayName("O banco não deixa reduzir o total de aulas abaixo do limite")
    void totalNaoFicaAbaixoDoLimite() {
        Disciplina d = repositorio.salvar(disciplina("Cálculo", 20));

        assertThrows(SQLException.class, () -> executar("UPDATE disciplinas SET total_aulas = 10 WHERE id = " + d.getId()));
    }

    private Disciplina disciplina(String nome, Integer permitidas) {
        LocalDateTime agora = LocalDateTime.of(2026, 11, 18, 9, 0);
        Disciplina d = new Disciplina(null, nome, "Prof. A", 60, 30, 0, ana, agora, agora);
        d.setFaltasPermitidas(permitidas);
        return d;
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
