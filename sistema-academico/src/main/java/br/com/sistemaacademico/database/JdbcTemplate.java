package br.com.sistemaacademico.database;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.exception.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

public final class JdbcTemplate {
    private JdbcTemplate() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void executar(
            String sql,
            JdbcConsumer acao,
            String mensagemErro
    ) {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            acao.accept(statement);

        } catch (SQLException e) {
            throw new RepositoryException(mensagemErro, e);
        }
    }

    public static <T> T executarComRetorno(
            String sql,
            JdbcFunction<T> acao,
            String mensagemErro
    ) {
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            return acao.apply(statement);

        } catch (SQLException e) {
            throw new RepositoryException(mensagemErro, e);
        }
    }
}
