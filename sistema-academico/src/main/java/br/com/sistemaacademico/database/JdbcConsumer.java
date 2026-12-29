package br.com.sistemaacademico.database;

import java.sql.PreparedStatement;
import java.sql.SQLException;

public interface JdbcConsumer {
    void accept(PreparedStatement statement) throws SQLException;
}
