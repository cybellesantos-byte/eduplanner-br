package br.com.sistemaacademico.mapper;

import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.enums.StatusDisciplina;

import java.sql.ResultSet;
import java.sql.SQLException;

public final class DisciplinaRowMapper {

    private DisciplinaRowMapper() {
    }

    public static Disciplina mapear(
            ResultSet resultSet
    ) throws SQLException {

        Disciplina disciplina = new Disciplina(
                resultSet.getLong("id"),
                resultSet.getString("nome"),
                resultSet.getString("professor"),
                resultSet.getInt("carga_horaria"),
                resultSet.getInt("total_aulas"),
                resultSet.getInt("faltas"),
                StatusDisciplina.valueOf(
                        resultSet.getString("status")
                ),
                resultSet.getBigDecimal("media"),
                resultSet.getLong("usuario_id"),
                resultSet.getTimestamp("data_criacao")
                        .toLocalDateTime(),
                resultSet.getTimestamp("data_atualizacao")
                        .toLocalDateTime()
        );

        // wasNull() vale para a ÚLTIMA coluna lida: por isso é conferido logo depois de ler esta.
        int permitidas = resultSet.getInt("faltas_permitidas");
        disciplina.setFaltasPermitidas(resultSet.wasNull() ? null : permitidas);

        int cor = resultSet.getInt("cor");
        disciplina.setCor(resultSet.wasNull() ? null : cor);

        return disciplina;
    }
}