package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.mapper.TarefaRowMapper;
import br.com.sistemaacademico.model.Tarefa;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TarefaRepositoryJdbc implements TarefaRepository{

    @Override
    public Tarefa salvar(Tarefa tarefa) {
        LimitePorConta.verificar("tarefas", tarefa.getUsuarioId(), LimitePorConta.TAREFAS, "tarefas");

        String sql = """
                INSERT INTO tarefas
                (titulo, descricao, data_entrega, prioridade, status,
                 usuario_id, disciplina_id, data_criacao, data_atualizacao)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """;

        Long idGerado = JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    preencherDadosCadastro(statement, tarefa);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (resultSet.next()) {
                            return resultSet.getLong("id");
                        }

                        throw new RepositoryException(
                                "Nenhum ID foi retornado ao salvar tarefa."
                        );
                    }
                },
                "Erro ao salvar tarefa."
        );

        tarefa.setId(idGerado);
        return tarefa;
    }

    @Override
    public Optional<Tarefa> buscarPorId(Long id) {
        String sql = """
                SELECT *
                FROM tarefas
                WHERE id = ?
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (resultSet.next()) {
                            return Optional.of(TarefaRowMapper.mapear(resultSet));
                        }

                        return Optional.empty();
                    }
                },
                "Erro ao buscar tarefa por ID."
        );
    }

    @Override
    public List<Tarefa> listarPorUsuarioId(Long usuarioId) {
        String sql = """
                SELECT *
                FROM tarefas
                WHERE usuario_id = ?
                ORDER BY data_entrega ASC
                """;

        return listarPorLong(sql, usuarioId, "Erro ao listar tarefas do usuário.");
    }

    @Override
    public List<Tarefa> listarPorDisciplinaId(Long disciplinaId) {
        String sql = """
                SELECT *
                FROM tarefas
                WHERE disciplina_id = ?
                ORDER BY data_entrega ASC
                """;

        return listarPorLong(sql, disciplinaId, "Erro ao listar tarefas da disciplina.");
    }

    @Override
    public void atualizar(Tarefa tarefa) {
        String sql = """
                UPDATE tarefas
                SET titulo = ?,
                    descricao = ?,
                    data_entrega = ?,
                    prioridade = ?,
                    status = ?,
                    disciplina_id = ?,
                    data_atualizacao = ?
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    preencherDadosAtualizacao(statement, tarefa);
                    statement.executeUpdate();
                },
                "Erro ao atualizar tarefa."
        );
    }

    @Override
    public void excluir(Long id) {
        String sql = """
                DELETE FROM tarefas
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.executeUpdate();
                },
                "Erro ao excluir tarefa."
        );
    }

    private List<Tarefa> listarPorLong(
            String sql,
            Long parametro,
            String mensagemErro
    ) {
        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, parametro);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        return mapearLista(resultSet);
                    }
                },
                mensagemErro
        );
    }

    private List<Tarefa> mapearLista(ResultSet resultSet)
            throws SQLException {

        List<Tarefa> tarefas = new ArrayList<>();

        while (resultSet.next()) {
            tarefas.add(TarefaRowMapper.mapear(resultSet));
        }

        return tarefas;
    }

    private void preencherDadosCadastro(
            java.sql.PreparedStatement statement,
            Tarefa tarefa
    ) throws SQLException {

        statement.setString(1, tarefa.getTitulo());
        statement.setString(2, tarefa.getDescricao());
        statement.setDate(3, Date.valueOf(tarefa.getDataEntrega()));
        statement.setString(4, tarefa.getPrioridade().name());
        statement.setString(5, tarefa.getStatus().name());
        statement.setLong(6, tarefa.getUsuarioId());
        preencherDisciplinaId(statement, 7, tarefa.getDisciplinaId());
        statement.setTimestamp(8, Timestamp.valueOf(tarefa.getDataCriacao()));
        statement.setTimestamp(9, Timestamp.valueOf(tarefa.getDataAtualizacao()));
    }

    private void preencherDadosAtualizacao(
            java.sql.PreparedStatement statement,
            Tarefa tarefa
    ) throws SQLException {

        statement.setString(1, tarefa.getTitulo());
        statement.setString(2, tarefa.getDescricao());
        statement.setDate(3, Date.valueOf(tarefa.getDataEntrega()));
        statement.setString(4, tarefa.getPrioridade().name());
        statement.setString(5, tarefa.getStatus().name());
        preencherDisciplinaId(statement, 6, tarefa.getDisciplinaId());
        statement.setTimestamp(7, Timestamp.valueOf(tarefa.getDataAtualizacao()));
        statement.setLong(8, tarefa.getId());
    }

    private void preencherDisciplinaId(
            java.sql.PreparedStatement statement,
            int index,
            Long disciplinaId
    ) throws SQLException {

        if (disciplinaId == null) {
            statement.setNull(index, Types.BIGINT);
            return;
        }

        statement.setLong(index, disciplinaId);
    }

    @Override
    public List<Tarefa> proximasTarefas(Long usuarioId) {

        String sql = """
            SELECT *
            FROM tarefas
            WHERE usuario_id = ?
              AND status <> 'CONCLUIDA'
            ORDER BY data_entrega ASC
            LIMIT 5
            """;

        return listarPorLong(
                sql,
                usuarioId,
                "Erro ao listar próximas tarefas."
        );
    }
}
