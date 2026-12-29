package br.com.sistemaacademico.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

public final class DatabaseConnection {

    private static final Logger logger =
            LoggerFactory.getLogger(DatabaseConnection.class);

    private static final String SENHA_PADRAO_DE_DESENVOLVIMENTO = "postgres";

    private static HikariDataSource dataSource;

    private DatabaseConnection() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static synchronized DataSource getDataSource() {
        if (dataSource == null || dataSource.isClosed()) {
            inicializarDataSource();
        }

        return dataSource;
    }

    /**
     * Fecha o pool de conexões. Usado ao desligar o sistema e nos testes, que
     * precisam apontar o pool para outro banco.
     */
    public static synchronized void fechar() {
        if (dataSource != null) {
            dataSource.close();
            dataSource = null;
        }
    }

    /**
     * O banco está respondendo? Usado pelo endereço /saude. Nunca lança exceção:
     * qualquer falha (banco fora do ar, pool sem conexão livre) é "não".
     */
    public static boolean bancoResponde() {
        try (Connection conexao = getConnection()) {
            return conexao.isValid(2);

        } catch (Exception e) {
            return false;
        }
    }

    public static Connection getConnection() throws SQLException {
        Connection daTransacao = Transacao.conexaoDaTransacao();

        if (daTransacao != null) {
            return daTransacao;
        }

        return abrirConexaoDoPool();
    }

    /** Uma conexão nova do pool, sem olhar transações. Quem pede é responsável por fechá-la. */
    static Connection abrirConexaoDoPool() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            inicializarDataSource();
        }

        return dataSource.getConnection();
    }

    private static synchronized void inicializarDataSource() {

        if (dataSource != null && !dataSource.isClosed()) {
            return;
        }

        String url = getConfig(
                "DB_URL",
                "jdbc:postgresql://localhost:5433/eduplanner_test");

        String user = getConfig(
                "DB_USER",
                "postgres"
        );

        String password = getConfig(
                "DB_PASSWORD",
                SENHA_PADRAO_DE_DESENVOLVIMENTO
        );

        if (SENHA_PADRAO_DE_DESENVOLVIMENTO.equals(password)) {
            logger.warn(
                    "DB_PASSWORD não definida (ou igual à padrão): usando a senha de "
                            + "DESENVOLVIMENTO. Em produção, defina DB_PASSWORD."
            );
        }

        HikariConfig config = new HikariConfig();

        config.setJdbcUrl(url);
        config.setUsername(user);
        config.setPassword(password);
        config.setDriverClassName("org.postgresql.Driver");

        config.setMaximumPoolSize(5);

        // Se o banco cair, o pedido espera no máximo 10 s por uma conexão e responde
        // erro, em vez de deixar a pessoa olhando a tela por 30 s.
        config.setConnectionTimeout(10_000);
        config.setIdleTimeout(600_000);
        config.setMaxLifetime(1_800_000);

        dataSource = new HikariDataSource(config);
    }

    private static String getConfig(String nomeVariavel, String valorPadrao) {

        String valor = System.getProperty(nomeVariavel);

        if (valor == null || valor.isBlank()) {
            valor = System.getenv(nomeVariavel);
        }

        if (valor == null || valor.isBlank()) {
            return valorPadrao;
        }

        return valor;
    }

    public static synchronized void reset() {

        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }

        dataSource = null;
    }
}