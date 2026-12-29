package br.com.sistemaacademico.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Usa um PostgreSQL de verdade (em um contêiner descartável), e não um banco
 * de mentira, porque o que se quer provar é o comportamento do Flyway no
 * PostgreSQL. Se o Docker não estiver ligado, estes testes são ignorados.
 */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("MigracaoBanco")
class MigracaoBancoTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private PGSimpleDataSource dataSource;

    @BeforeEach
    void esvaziarOBanco() throws SQLException {
        dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());

        executarSql("DROP SCHEMA public CASCADE");
        executarSql("CREATE SCHEMA public");
    }

    @Test
    @DisplayName("Banco vazio recebe todas as tabelas, inclusive metas")
    void bancoVazioRecebeTodasAsTabelas() throws SQLException {
        MigracaoBanco.executar(dataSource);

        List<String> tabelas = consultarLista(
                "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_schema = 'public' ORDER BY table_name"
        );

        assertEquals(
                List.of(
                        "anotacoes", "atividade_etapas", "atividades_planejadas", "aulas", "cartoes", "disciplinas", "eventos",
                        "flyway_schema_history", "materiais", "metas", "metas_de_quantidade", "metas_de_tempo", "notas", "push_assinaturas", "push_envios", "relatos", "semestres", "sessoes_estudo", "tarefas",
                        "tokens_confirmacao_email", "tokens_recuperacao_senha", "tokens_revogados", "tokens_troca_email", "usuarios"
                ),
                tabelas
        );
    }

    @Test
    @DisplayName("Banco novo consegue gravar uma meta")
    void bancoNovoGravaMeta() throws SQLException {
        MigracaoBanco.executar(dataSource);

        executarSql(
                "INSERT INTO usuarios (nome, email, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', 'hash', now(), now())"
        );
        executarSql(
                "INSERT INTO metas (titulo, prazo, usuario_id, data_criacao, data_atualizacao) "
                        + "SELECT 'Ler', current_date, id, now(), now() FROM usuarios"
        );

        assertEquals(
                "1",
                consultarLista("SELECT count(*) FROM metas").get(0)
        );
    }

    @Test
    @DisplayName("Banco antigo, sem Flyway, recebe a linha de base, sobe para a versão atual e não perde dados")
    void bancoAntigoRecebeSoALinhaDeBase() throws Exception {
        // Simula um banco que já existia: tabelas criadas sem passar pelo Flyway.
        executarSql(lerMigracaoV1());
        executarSql(
                "INSERT INTO usuarios (nome, email, cpf, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Antiga', 'antiga@exemplo.com', '11144477735', 'hash', now(), now())"
        );

        MigracaoBanco.executar(dataSource);

        List<String> historico = consultarLista(
                "SELECT type || ' v' || version FROM flyway_schema_history"
        );

        // A V1 já existia (linha de base); só as migrações seguintes são executadas.
        assertEquals(List.of("BASELINE v1", "SQL v2", "SQL v3", "SQL v4", "SQL v5", "SQL v6", "SQL v7", "SQL v8", "SQL v9", "SQL v10", "SQL v11", "SQL v12", "SQL v13", "SQL v14", "SQL v15", "SQL v16", "SQL v17", "SQL v18", "SQL v19", "SQL v20", "SQL v21", "SQL v22", "SQL v23", "SQL v24", "SQL v25", "SQL v26", "SQL v27", "SQL v28", "SQL v29", "SQL v30", "SQL v31", "SQL v32", "SQL v33"), historico);
        assertEquals(
                "1",
                consultarLista("SELECT count(*) FROM usuarios").get(0)
        );
        // V22: a conta antiga continua, mas o CPF dela sai do banco junto com a coluna.
        assertEquals("antiga@exemplo.com", consultarLista("SELECT email FROM usuarios").get(0));
        assertEquals("0", consultarLista("SELECT count(*) FROM information_schema.columns "
                + "WHERE table_name = 'usuarios' AND column_name = 'cpf'").get(0));
    }

    @Test
    @DisplayName("Rodar duas vezes não repete a migração")
    void rodarDuasVezesNaoRepete() throws SQLException {
        MigracaoBanco.executar(dataSource);
        MigracaoBanco.executar(dataSource);

        List<String> historico = consultarLista(
                "SELECT type || ' v' || version FROM flyway_schema_history"
        );

        assertEquals(List.of("SQL v1", "SQL v2", "SQL v3", "SQL v4", "SQL v5", "SQL v6", "SQL v7", "SQL v8", "SQL v9", "SQL v10", "SQL v11", "SQL v12", "SQL v13", "SQL v14", "SQL v15", "SQL v16", "SQL v17", "SQL v18", "SQL v19", "SQL v20", "SQL v21", "SQL v22", "SQL v23", "SQL v24", "SQL v25", "SQL v26", "SQL v27", "SQL v28", "SQL v29", "SQL v30", "SQL v31", "SQL v32", "SQL v33"), historico);
    }

    @Test
    @DisplayName("V18: as metas antigas (% manual) viram metas de quantidade em %, e a tabela antiga fica intacta")
    void v18CopiaAsMetasAntigas() throws SQLException {
        org.flywaydb.core.Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .target("17")
                .load()
                .migrate();

        executarSql(
                "INSERT INTO usuarios (nome, email, cpf, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', '52998224725', 'hash', now(), now())"
        );
        executarSql(
                "INSERT INTO metas (titulo, progresso, prazo, usuario_id, data_criacao, data_atualizacao) "
                        + "SELECT 'Ler 3 livros', 40, DATE '2030-01-10', id, now(), now() FROM usuarios"
        );
        executarSql(
                "INSERT INTO metas (titulo, progresso, prazo, usuario_id, data_criacao, data_atualizacao) "
                        + "SELECT 'Comecei agora', 0, DATE '2031-02-03', id, now(), now() FROM usuarios"
        );

        MigracaoBanco.executar(dataSource);

        assertEquals(
                List.of("Ler 3 livros|%|100|40|2030-01-10", "Comecei agora|%|100|0|2031-02-03"),
                consultarLista("SELECT titulo || '|' || unidade || '|' || alvo || '|' || atual || '|' "
                        + "|| COALESCE(prazo::text, '') FROM metas_de_quantidade ORDER BY id")
        );
        assertEquals("2", consultarLista("SELECT count(*) FROM metas").get(0), "a tabela antiga tem de ficar intacta");
    }

    @Test
    @DisplayName("V6: tarefas gravadas como ATRASADA voltam a PENDENTE; as demais ficam como estavam")
    void v6ConverteAtrasadaEmPendente() throws SQLException {
        // Banco na versão 5, que ainda aceitava ATRASADA.
        org.flywaydb.core.Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .target("5")
                .load()
                .migrate();

        executarSql(
                "INSERT INTO usuarios (nome, email, cpf, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', '52998224725', 'hash', now(), now())"
        );
        for (String status : List.of("ATRASADA", "ATRASADA", "PENDENTE", "EM_ANDAMENTO", "CONCLUIDA")) {
            executarSql(
                    "INSERT INTO tarefas (titulo, data_entrega, prioridade, status, usuario_id, "
                            + "data_criacao, data_atualizacao) SELECT 'T', current_date - 5, 'ALTA', '"
                            + status + "', id, now(), now() FROM usuarios"
            );
        }

        MigracaoBanco.executar(dataSource);

        assertEquals(
                List.of("CONCLUIDA:1", "EM_ANDAMENTO:1", "PENDENTE:3"),
                consultarLista(
                        "SELECT status || ':' || count(*) FROM tarefas GROUP BY status ORDER BY status"
                )
        );
        assertEquals(
                "5",
                consultarLista("SELECT count(*) FROM tarefas").get(0)
        );
    }

    @Test
    @DisplayName("V7: contas que já existiam ficam com a cor azul e o banco só aceita as seis cores")
    void v7ContasAntigasFicamAzuis() throws SQLException {
        org.flywaydb.core.Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .target("6")
                .load()
                .migrate();

        executarSql(
                "INSERT INTO usuarios (nome, email, cpf, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', '52998224725', 'hash', now(), now())"
        );

        MigracaoBanco.executar(dataSource);

        assertEquals(List.of("azul"), consultarLista("SELECT tema_cor FROM usuarios"));

        assertThrows(
                SQLException.class,
                () -> executarSql("UPDATE usuarios SET tema_cor = 'roxo'")
        );
    }

    @Test
    @DisplayName("V8: contas que já existiam ficam em modo automático e o banco só aceita os três modos")
    void v8ContasAntigasFicamAutomaticas() throws SQLException {
        org.flywaydb.core.Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .target("7")
                .load()
                .migrate();

        executarSql(
                "INSERT INTO usuarios (nome, email, cpf, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', '52998224725', 'hash', now(), now())"
        );

        MigracaoBanco.executar(dataSource);

        assertEquals(List.of("automatico"), consultarLista("SELECT tema_modo FROM usuarios"));

        assertThrows(
                SQLException.class,
                () -> executarSql("UPDATE usuarios SET tema_modo = 'noturno'")
        );
    }

    @Test
    @DisplayName("V9: contas que já existiam começam com os três avisos ligados")
    void v9ContasAntigasComAvisosLigados() throws SQLException {
        org.flywaydb.core.Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/migration")
                .target("8")
                .load()
                .migrate();

        executarSql(
                "INSERT INTO usuarios (nome, email, cpf, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', '52998224725', 'hash', now(), now())"
        );

        MigracaoBanco.executar(dataSource);

        assertEquals(
                List.of("true|true|true"),
                consultarLista("SELECT notif_tarefas || '|' || notif_eventos || '|' || notif_resumo FROM usuarios")
        );
    }

    @Test
    @DisplayName("A migração V1 está no caminho esperado")
    void migracaoV1Existe() throws IOException {
        assertTrue(lerMigracaoV1().contains("CREATE TABLE metas"));
    }

    // ------------------------------------------------------------------

    private void executarSql(String sql) throws SQLException {
        try (Connection conexao = dataSource.getConnection();
             Statement comando = conexao.createStatement()) {
            comando.execute(sql);
        }
    }

    private List<String> consultarLista(String sql) throws SQLException {
        List<String> valores = new ArrayList<>();

        try (Connection conexao = dataSource.getConnection();
             Statement comando = conexao.createStatement();
             ResultSet resultado = comando.executeQuery(sql)) {

            while (resultado.next()) {
                valores.add(resultado.getString(1));
            }
        }

        return valores;
    }

    private String lerMigracaoV1() throws IOException {
        try (InputStream entrada = getClass().getResourceAsStream(
                "/db/migration/V1__estrutura_inicial.sql")) {

            assertTrue(entrada != null, "V1 não encontrada no classpath");
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
