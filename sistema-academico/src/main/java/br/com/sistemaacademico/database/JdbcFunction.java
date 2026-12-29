package br.com.sistemaacademico.database;

import java.sql.PreparedStatement;
import java.sql.SQLException;
@FunctionalInterface
public interface JdbcFunction<T> {
    T apply(PreparedStatement statement) throws SQLException;
}
