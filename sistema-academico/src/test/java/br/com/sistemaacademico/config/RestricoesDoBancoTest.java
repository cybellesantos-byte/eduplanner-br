package br.com.sistemaacademico.config;

import org.flywaydb.core.api.FlywayException;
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
 * Prova que o banco recusa, sozinho, valores que o Java nunca gravaria. É a
 * "última barreira": se um bug ou uma alteração manual tentar gravar um valor
 * inválido, o PostgreSQL diz não (código 23514, violação de CHECK).
 */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Restrições de integridade do banco (V4)")
class RestricoesDoBancoTest {

    private static final String CHECK_VIOLATION = "23514";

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

        executar("DROP SCHEMA public CASCADE");
        executar("CREATE SCHEMA public");
    }

    private void bancoMigrado() throws SQLException {
        MigracaoBanco.executar(dataSource);

        executar(
                "INSERT INTO usuarios (nome, email, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', 'hash', now(), now())"
        );
    }

    private String disciplina(String colunasEValores) {
        // colunasEValores: pares "coluna=valor" que sobrescrevem o valor padrão válido.
        String nome = "'Banco de Dados'";
        String carga = "60", aulas = "30", faltas = "0", status = "'EM_ANDAMENTO'", media = "NULL";

        for (String par : colunasEValores.split(";")) {
            if (par.isBlank()) continue;
            String[] p = par.split("=", 2);
            switch (p[0]) {
                case "carga" -> carga = p[1];
                case "aulas" -> aulas = p[1];
                case "faltas" -> faltas = p[1];
                case "status" -> status = p[1];
                case "media" -> media = p[1];
                default -> throw new IllegalArgumentException(p[0]);
            }
        }

        return "INSERT INTO disciplinas (nome, carga_horaria, total_aulas, faltas, status, media, "
                + "usuario_id, data_criacao, data_atualizacao) VALUES ("
                + nome + ", " + carga + ", " + aulas + ", " + faltas + ", " + status + ", " + media
                + ", (SELECT id FROM usuarios LIMIT 1), now(), now())";
    }

    private String tarefa(String prioridade, String status) {
        return "INSERT INTO tarefas (titulo, data_entrega, prioridade, status, usuario_id, "
                + "data_criacao, data_atualizacao) VALUES ('Entregar', current_date, "
                + prioridade + ", " + status + ", (SELECT id FROM usuarios LIMIT 1), now(), now())";
    }

    private String evento(String categoria) {
        return "INSERT INTO eventos (usuario_id, titulo, categoria, data_evento) VALUES "
                + "((SELECT id FROM usuarios LIMIT 1), 'Prova', " + categoria + ", now())";
    }

    private void recusa(String sql, String restricaoEsperada) {
        SQLException erro = assertThrows(SQLException.class, () -> executar(sql));

        assertEquals(CHECK_VIOLATION, erro.getSQLState(), erro.getMessage());
        assertTrue(
                erro.getMessage().contains(restricaoEsperada),
                "esperava a restrição " + restricaoEsperada + " mas veio: " + erro.getMessage()
        );
    }

    // ---------------------------------------------------------------- cor do tema (V7)

    @Test
    @DisplayName("Cor do tema: as seis cores são aceitas; qualquer outra é recusada pelo banco")
    void corDoTema() throws SQLException {
        bancoMigrado();

        for (String cor : List.of("ameixa", "azul", "verde-azulado", "terracota", "verde-musgo", "rosa")) {
            executar("UPDATE usuarios SET tema_cor = '" + cor + "'");
        }

        for (String ruim : List.of("roxo", "AZUL", "", "azul ")) {
            recusa("UPDATE usuarios SET tema_cor = '" + ruim + "'", "ck_usuarios_tema_cor");
        }

        // Sem cor nenhuma (NULL) também não: violação de NOT NULL (23502).
        SQLException semCor = assertThrows(
                SQLException.class,
                () -> executar("UPDATE usuarios SET tema_cor = NULL")
        );
        assertEquals("23502", semCor.getSQLState());
    }

    // ---------------------------------------------------------------- modo do tema (V8)

    @Test
    @DisplayName("Modo do tema: os três modos são aceitos; qualquer outro é recusado pelo banco")
    void modoDoTema() throws SQLException {
        bancoMigrado();

        for (String modo : List.of("automatico", "claro", "escuro")) {
            executar("UPDATE usuarios SET tema_modo = '" + modo + "'");
        }

        for (String ruim : List.of("noturno", "ESCURO", "", "claro ")) {
            recusa("UPDATE usuarios SET tema_modo = '" + ruim + "'", "ck_usuarios_tema_modo");
        }

        SQLException semModo = assertThrows(
                SQLException.class,
                () -> executar("UPDATE usuarios SET tema_modo = NULL")
        );
        assertEquals("23502", semModo.getSQLState());
    }

    // ---------------------------------------------------------------- disciplinas

    @Test
    @DisplayName("Disciplina válida é aceita (controle: as regras não bloqueiam o que é correto)")
    void disciplinaValidaEAceita() throws SQLException {
        bancoMigrado();

        executar(disciplina(""));
        executar(disciplina("media=10;faltas=5;carga=500;aulas=300"));
        executar(disciplina("media=0;carga=1;aulas=1"));

        assertEquals("3", consultar("SELECT count(*) FROM disciplinas").get(0));
    }

    @Test
    @DisplayName("Disciplina com status desconhecido é recusada")
    void disciplinaStatusInvalido() throws SQLException {
        bancoMigrado();
        recusa(disciplina("status='ARQUIVADA'"), "ck_disciplinas_status");
    }

    @Test
    @DisplayName("Disciplina com média fora de 0 a 10 é recusada")
    void disciplinaMediaForaDaFaixa() throws SQLException {
        bancoMigrado();
        recusa(disciplina("media=10.01"), "ck_disciplinas_media");
        recusa(disciplina("media=-0.5"), "ck_disciplinas_media");
    }

    @Test
    @DisplayName("Disciplina com carga horária fora de 1 a 500 é recusada")
    void disciplinaCargaHorariaForaDaFaixa() throws SQLException {
        bancoMigrado();
        recusa(disciplina("carga=0"), "ck_disciplinas_carga_horaria");
        recusa(disciplina("carga=501"), "ck_disciplinas_carga_horaria");
        recusa(disciplina("carga=-60"), "ck_disciplinas_carga_horaria");
    }

    @Test
    @DisplayName("Disciplina com total de aulas fora de 1 a 300 é recusada")
    void disciplinaTotalDeAulasForaDaFaixa() throws SQLException {
        bancoMigrado();
        recusa(disciplina("aulas=0"), "ck_disciplinas_total_aulas");
        recusa(disciplina("aulas=301"), "ck_disciplinas_total_aulas");
        // Com aulas negativas, o PostgreSQL pode apontar mais de uma regra violada\n        // (esta e "faltas ate o total"); basta que alguma ck_disciplinas recuse.\n        recusa(disciplina("aulas=-30"), "ck_disciplinas");
    }

    @Test
    @DisplayName("Disciplina com faltas negativas é recusada")
    void disciplinaFaltasNegativas() throws SQLException {
        bancoMigrado();
        recusa(disciplina("faltas=-1"), "ck_disciplinas_faltas");
    }

    @Test
    @DisplayName("V5: disciplina com mais faltas do que aulas é recusada")
    void disciplinaFaltasAcimaDoTotalDeAulas() throws SQLException {
        bancoMigrado();

        recusa(disciplina("aulas=10;faltas=11"), "ck_disciplinas_faltas_ate_total");
        recusa(disciplina("aulas=30;faltas=200"), "ck_disciplinas_faltas_ate_total");
    }

    @Test
    @DisplayName("V5: faltas iguais ao total de aulas é aceito (limite)")
    void disciplinaFaltasIguaisAoTotalEAceito() throws SQLException {
        bancoMigrado();

        executar(disciplina("aulas=10;faltas=10"));
        executar(disciplina("aulas=10;faltas=0"));

        assertEquals("2", consultar("SELECT count(*) FROM disciplinas").get(0));
    }

    @Test
    @DisplayName("V5: reduzir o total de aulas abaixo das faltas, direto no banco, é recusado")
    void atualizarAulasAbaixoDasFaltasNoBanco() throws SQLException {
        bancoMigrado();
        executar(disciplina("aulas=30;faltas=20"));

        recusa("UPDATE disciplinas SET total_aulas = 10", "ck_disciplinas_faltas_ate_total");

        assertEquals("30", consultar("SELECT total_aulas FROM disciplinas").get(0));
    }

    // -------------------------------------------------------------------- tarefas

    @Test
    @DisplayName("Tarefa válida é aceita, com todos os valores permitidos")
    void tarefaValidaEAceita() throws SQLException {
        bancoMigrado();

        for (String prioridade : List.of("'BAIXA'", "'MEDIA'", "'ALTA'")) {
            for (String status : List.of("'PENDENTE'", "'EM_ANDAMENTO'", "'CONCLUIDA'")) {
                executar(tarefa(prioridade, status));
            }
        }

        assertEquals("9", consultar("SELECT count(*) FROM tarefas").get(0));
    }

    @Test
    @DisplayName("Tarefa com prioridade inexistente é recusada (o defeito que derrubava a lista toda)")
    void tarefaPrioridadeInvalida() throws SQLException {
        bancoMigrado();
        recusa(tarefa("'URGENTE'", "'PENDENTE'"), "ck_tarefas_prioridade");
        recusa(tarefa("'alta'", "'PENDENTE'"), "ck_tarefas_prioridade");
    }

    @Test
    @DisplayName("Tarefa com status inexistente é recusada")
    void tarefaStatusInvalido() throws SQLException {
        bancoMigrado();
        recusa(tarefa("'ALTA'", "'INVALIDO'"), "ck_tarefas_status");
        recusa(tarefa("'ALTA'", "'concluida'"), "ck_tarefas_status");
    }

    @Test
    @DisplayName("V6: ATRASADA não pode mais ser gravada (é calculada pela data de entrega)")
    void atrasadaNaoEGravada() throws SQLException {
        bancoMigrado();
        recusa(tarefa("'ALTA'", "'ATRASADA'"), "ck_tarefas_status");

        executar(tarefa("'ALTA'", "'PENDENTE'"));
        recusa("UPDATE tarefas SET status = 'ATRASADA'", "ck_tarefas_status");
    }

    @Test
    @DisplayName("Mudar uma tarefa existente para um valor inválido também é recusado")
    void atualizarTarefaParaValorInvalido() throws SQLException {
        bancoMigrado();
        executar(tarefa("'ALTA'", "'PENDENTE'"));

        recusa("UPDATE tarefas SET status = 'QUALQUER'", "ck_tarefas_status");

        assertEquals("PENDENTE", consultar("SELECT status FROM tarefas").get(0));
    }

    // -------------------------------------------------------------------- eventos

    @Test
    @DisplayName("Evento com categoria conhecida é aceito; sem categoria também (a coluna aceita NULL)")
    void eventoValido() throws SQLException {
        bancoMigrado();

        for (String c : List.of("PROVA", "TRABALHO", "SEMINARIO", "ENTREGA", "LEMBRETE", "OUTRO")) {
            executar(evento("'" + c + "'"));
        }
        executar(evento("NULL"));

        assertEquals("7", consultar("SELECT count(*) FROM eventos").get(0));
    }

    @Test
    @DisplayName("Evento com categoria desconhecida ou fora do padrão é recusado")
    void eventoCategoriaInvalida() throws SQLException {
        bancoMigrado();
        recusa(evento("'QUALQUER'"), "ck_eventos_categoria");
        recusa(evento("'prova'"), "ck_eventos_categoria");
    }

    // ---------------------------------------------------- bancos antigos (upgrade)

    @Test
    @DisplayName("Banco antigo que já tinha as restrições do schema.sql antigo aceita a V4")
    void bancoComRestricoesDoSchemaAntigoAceitaAV4() throws Exception {
        executar(lerMigracao("V1__estrutura_inicial.sql"));
        executar("ALTER TABLE disciplinas ADD CONSTRAINT ck_disciplinas_status "
                + "CHECK (status IN ('EM_ANDAMENTO', 'CONCLUIDA'))");
        executar("ALTER TABLE disciplinas ADD CONSTRAINT ck_disciplinas_media "
                + "CHECK (media IS NULL OR (media >= 0 AND media <= 10))");

        MigracaoBanco.executar(dataSource);

        executar(
                "INSERT INTO usuarios (nome, email, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', 'hash', now(), now())"
        );
        recusa(disciplina("status='ARQUIVADA'"), "ck_disciplinas_status");
        recusa(disciplina("carga=0"), "ck_disciplinas_carga_horaria");
    }

    @Test
    @DisplayName("Banco antigo com uma linha inválida NÃO sobe: falha clara, e nada é alterado")
    void bancoComLinhaInvalidaFalhaEmVozAlta() throws Exception {
        executar(lerMigracao("V1__estrutura_inicial.sql"));
        executar(
                "INSERT INTO usuarios (nome, email, cpf, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', '52998224725', 'hash', now(), now())"
        );
        executar(tarefa("'URGENTISSIMA'", "'PENDENTE'"));

        assertThrows(FlywayException.class, () -> MigracaoBanco.executar(dataSource));

        // A linha continua lá, intacta, e a restrição não foi aplicada pela metade.
        assertEquals("URGENTISSIMA", consultar("SELECT prioridade FROM tarefas").get(0));
        assertEquals(
                "0",
                consultar("SELECT count(*) FROM pg_constraint WHERE conname = 'ck_tarefas_prioridade'").get(0)
        );
    }

    @Test
    @DisplayName("Banco antigo com disciplina de faltas acima das aulas NÃO sobe na V5, e a linha fica intacta")
    void bancoComFaltasAcimaDoTotalFalhaEmVozAlta() throws Exception {
        executar(lerMigracao("V1__estrutura_inicial.sql"));
        executar(
                "INSERT INTO usuarios (nome, email, cpf, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', '52998224725', 'hash', now(), now())"
        );
        executar(disciplina("aulas=10;faltas=20"));

        assertThrows(FlywayException.class, () -> MigracaoBanco.executar(dataSource));

        assertEquals("20", consultar("SELECT faltas FROM disciplinas").get(0));
        assertEquals(
                "0",
                consultar("SELECT count(*) FROM pg_constraint WHERE conname = 'ck_disciplinas_faltas_ate_total'").get(0)
        );
    }

    // ------------------------------------------------------------------

    private void executar(String sql) throws SQLException {
        try (Connection conexao = dataSource.getConnection();
             Statement comando = conexao.createStatement()) {
            comando.execute(sql);
        }
    }

    private List<String> consultar(String sql) throws SQLException {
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

    private String lerMigracao(String nome) throws IOException {
        try (InputStream entrada = getClass().getResourceAsStream("/db/migration/" + nome)) {
            assertTrue(entrada != null, nome + " não encontrada no classpath");
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
