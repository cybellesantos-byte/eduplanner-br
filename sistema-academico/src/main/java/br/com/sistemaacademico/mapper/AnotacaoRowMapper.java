package br.com.sistemaacademico.mapper;

import br.com.sistemaacademico.model.Anotacao;

import java.sql.ResultSet;
import java.sql.SQLException;

public class AnotacaoRowMapper {

    private AnotacaoRowMapper() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada.");
    }

    public static Anotacao mapear(
            ResultSet resultSet
    ) throws SQLException {

        return new Anotacao(
                resultSet.getLong("id"),
                resultSet.getString("titulo"),
                resultSet.getString("conteudo"),
                resultSet.getLong("usuario_id"),
                resultSet.getObject(
                        "disciplina_id", Long.class),
                resultSet.getTimestamp("data_criacao")
                        .toLocalDateTime(),
                resultSet.getTimestamp("data_atualizacao")
                        .toLocalDateTime());
    }
}
