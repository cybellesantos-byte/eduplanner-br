package br.com.sistemaacademico.mapper;

import br.com.sistemaacademico.model.Evento;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

public class EventoRowMapper {

    public Evento mapear(ResultSet rs)
            throws SQLException {

        Evento evento = new Evento();

        evento.setId(
                rs.getLong("id")
        );

        evento.setUsuarioId(
                rs.getLong("usuario_id")
        );

        evento.setTitulo(
                rs.getString("titulo")
        );

        evento.setDescricao(
                rs.getString("descricao")
        );

        evento.setCategoria(
                rs.getString("categoria")
        );

        Timestamp timestamp =
                rs.getTimestamp("data_evento");

        if (timestamp != null) {

            evento.setDataEvento(
                    timestamp.toLocalDateTime()
            );
        }

        long disciplina = rs.getLong("disciplina_id");
        evento.setDisciplinaId(rs.wasNull() ? null : disciplina);

        return evento;
    }
}