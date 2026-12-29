package br.com.sistemaacademico.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Segunda tranca do banco (RLS)")
class TrancaDoBancoTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    @Test
    @DisplayName("O dono do sistema lê e grava; outro acesso ao banco não vê nada; nenhuma tabela fica de fora")
    void trancada() throws SQLException {
        // como na hospedagem: o sistema é dono das tabelas, mas não é o administrador do banco
        executar(POSTGRES.getUsername(), POSTGRES.getPassword(),
                "CREATE ROLE dono LOGIN PASSWORD 'x'",
                "CREATE ROLE de_fora LOGIN PASSWORD 'x'",
                "ALTER SCHEMA public OWNER TO dono",
                "GRANT USAGE ON SCHEMA public TO de_fora");

        MigracaoBanco.executar(fonte("dono", "x"));

        executar("dono", "x",
                "INSERT INTO usuarios (nome, email, senha, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', 'hash', now(), now())",
                "GRANT ALL ON ALL TABLES IN SCHEMA public TO de_fora");

        assertEquals(List.of("1"), consultar("dono", "SELECT count(*) FROM usuarios"));
        assertEquals(List.of("0"), consultar("de_fora", "SELECT count(*) FROM usuarios"));
        assertEquals(List.of(), consultar("dono",
                        "SELECT c.relname FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace "
                                + "WHERE n.nspname = 'public' AND c.relkind = 'r' AND NOT c.relrowsecurity"),
                "tabela nova sem ENABLE ROW LEVEL SECURITY na migração");
    }

    private static PGSimpleDataSource fonte(String usuario, String senha) {
        PGSimpleDataSource fonte = new PGSimpleDataSource();
        fonte.setUrl(POSTGRES.getJdbcUrl());
        fonte.setUser(usuario);
        fonte.setPassword(senha);
        return fonte;
    }

    private static void executar(String usuario, String senha, String... comandos) throws SQLException {
        try (Connection conexao = fonte(usuario, senha).getConnection();
             Statement statement = conexao.createStatement()) {
            for (String comando : comandos) {
                statement.execute(comando);
            }
        }
    }

    private static List<String> consultar(String usuario, String sql) throws SQLException {
        try (Connection conexao = fonte(usuario, "x").getConnection();
             Statement statement = conexao.createStatement();
             ResultSet resultado = statement.executeQuery(sql)) {
            List<String> linhas = new ArrayList<>();
            while (resultado.next()) {
                linhas.add(resultado.getString(1));
            }
            return linhas;
        }
    }
}
