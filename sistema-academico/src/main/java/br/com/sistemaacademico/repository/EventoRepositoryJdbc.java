package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.mapper.EventoRowMapper;
import br.com.sistemaacademico.model.Evento;
import br.com.sistemaacademico.repository.EventoRepository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EventoRepositoryJdbc implements EventoRepository {

    private final EventoRowMapper rowMapper = new EventoRowMapper();

    @Override
    public Evento salvar(Evento evento) {
        LimitePorConta.verificar("eventos", evento.getUsuarioId(), LimitePorConta.EVENTOS, "eventos");

        String sql = """
                INSERT INTO eventos
                (
                    usuario_id,
                    titulo,
                    descricao,
                    categoria,
                    data_evento,
                    disciplina_id
                )
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id
                """;

        Long idGerado = JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, evento.getUsuarioId());
                    statement.setString(2, evento.getTitulo());
                    statement.setString(3, evento.getDescricao());
                    statement.setString(4, evento.getCategoria());
                    statement.setTimestamp(5, Timestamp.valueOf(evento.getDataEvento()));
                    preencherDisciplina(statement, 6, evento);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (resultSet.next()) {
                            return resultSet.getLong("id");
                        }

                        throw new RepositoryException("Erro ao obter ID do evento.");
                    }
                },
                "Erro ao salvar evento."
        );

        evento.setId(idGerado);
        return evento;
    }

    @Override
    public Evento atualizar(Evento evento) {
        String sql = """
                UPDATE eventos
                SET
                    titulo = ?,
                    descricao = ?,
                    categoria = ?,
                    data_evento = ?,
                    disciplina_id = ?
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setString(1, evento.getTitulo());
                    statement.setString(2, evento.getDescricao());
                    statement.setString(3, evento.getCategoria());
                    statement.setTimestamp(4, Timestamp.valueOf(evento.getDataEvento()));
                    preencherDisciplina(statement, 5, evento);
                    statement.setLong(6, evento.getId());
                    statement.executeUpdate();
                },
                "Erro ao atualizar evento."
        );

        return evento;
    }

    @Override
    public void excluir(Long id) {
        String sql = """
                DELETE FROM eventos
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.executeUpdate();
                },
                "Erro ao excluir evento."
        );
    }

    @Override
    public Optional<Evento> buscarPorId(Long id) {
        String sql = """
                SELECT *
                FROM eventos
                WHERE id = ?
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (resultSet.next()) {
                            return Optional.of(rowMapper.mapear(resultSet));
                        }

                        return Optional.empty();
                    }
                },
                "Erro ao buscar evento por id."
        );
    }

    @Override
    public List<Evento> listarTodos() {
        String sql = """
                SELECT *
                FROM eventos
                ORDER BY data_evento ASC
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    try (ResultSet resultSet = statement.executeQuery()) {
                        return mapearLista(resultSet);
                    }
                },
                "Erro ao listar eventos."
        );
    }

    @Override
    public List<Evento> listarPorUsuario(Long usuarioId) {
        String sql = """
                SELECT *
                FROM eventos
                WHERE usuario_id = ?
                ORDER BY data_evento ASC
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        return mapearLista(resultSet);
                    }
                },
                "Erro ao listar eventos do usuário."
        );
    }

    private static void preencherDisciplina(java.sql.PreparedStatement statement, int posicao, Evento evento)
            throws SQLException {
        if (evento.getDisciplinaId() == null) {
            statement.setNull(posicao, java.sql.Types.BIGINT);
        } else {
            statement.setLong(posicao, evento.getDisciplinaId());
        }
    }

    private List<Evento> mapearLista(ResultSet resultSet) throws SQLException {
        List<Evento> eventos = new ArrayList<>();

        while (resultSet.next()) {
            eventos.add(rowMapper.mapear(resultSet));
        }

        return eventos;
    }
    @Override
    public List<Evento> eventosDaSemana(
            Long usuarioId
    ) {
        String sql = """
            SELECT *
            FROM eventos
            WHERE usuario_id = ?
              AND data_evento >= date_trunc('week', CURRENT_TIMESTAMP)
              AND data_evento < date_trunc('week', CURRENT_TIMESTAMP)
                  + INTERVAL '1 week'
            ORDER BY data_evento ASC
            LIMIT 5
            """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(
                            1,
                            usuarioId
                    );

                    try (ResultSet resultSet =
                                 statement.executeQuery()) {

                        return mapearLista(
                                resultSet
                        );
                    }
                },
                "Erro ao listar eventos da semana."
        );
    }

}
