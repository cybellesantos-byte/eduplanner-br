package br.com.sistemaacademico.mapper;

import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.model.Tarefa;

import java.sql.ResultSet;
import java.sql.SQLException;

public class TarefaRowMapper {
    private TarefaRowMapper() {
        throw new UnsupportedOperationException("Classe utilitária não pode ser instanciada.");
    }

    public static Tarefa mapear(ResultSet resultSet) throws SQLException {
        return new Tarefa(
                resultSet.getLong("id"),
                resultSet.getString("titulo"),
                resultSet.getString("descricao"),
                resultSet.getDate("data_entrega").toLocalDate(),
                PrioridadeTarefa.valueOf(resultSet.getString("prioridade")),
                StatusTarefa.valueOf(resultSet.getString("status")),
                resultSet.getLong("usuario_id"),
                getDisciplinaId(resultSet),
                resultSet.getTimestamp("data_criacao").toLocalDateTime(),
                resultSet.getTimestamp("data_atualizacao").toLocalDateTime());
    }

    private static Long getDisciplinaId(ResultSet resultSet) throws SQLException {
        Long disciplinaId = resultSet.getLong("disciplina_id");

        if (resultSet.wasNull()) {
            return null;
        }

        return disciplinaId;
    }
}
