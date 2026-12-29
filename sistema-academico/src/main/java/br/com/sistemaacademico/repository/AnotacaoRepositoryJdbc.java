package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.mapper.AnotacaoRowMapper;
import br.com.sistemaacademico.model.Anotacao;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AnotacaoRepositoryJdbc implements AnotacaoRepository{
    @Override
    public Anotacao salvar(Anotacao anotacao) {
        LimitePorConta.verificar("anotacoes", anotacao.getUsuarioId(), LimitePorConta.ANOTACOES, "anotações");

        String sql = """
                INSERT INTO anotacoes
                (
                    titulo,
                    conteudo,
                    usuario_id,
                    disciplina_id,
                    data_criacao,
                    data_atualizacao
                )
                VALUES (?, ?, ?, ?, ?, ?)
                RETURNING id
                """;

        Long idGerado = JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    preencherDadosCadastro(statement, anotacao);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (resultSet.next()) {
                            return resultSet.getLong("id");
                        }

                        throw new RepositoryException("Erro ao obter ID da anotação.");
                    }
                }, "Erro ao salvar anotação.");

        anotacao.setId(idGerado);
        return anotacao;
    }

    @Override
    public Optional<Anotacao> buscarPorId(Long id) {
        String sql = """
                SELECT *
                FROM anotacoes
                WHERE id = ?
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (resultSet.next()) {
                            return Optional.of(
                                    AnotacaoRowMapper.mapear(resultSet));
                        }

                        return Optional.empty();
                    }
                }, "Erro ao buscar anotação.");
    }

    @Override
    public List<Anotacao> listarPorUsuarioId(Long usuarioId) {
        String sql = """
                SELECT *
                FROM anotacoes
                WHERE usuario_id = ?
                ORDER BY data_criacao DESC
                """;

        return listarPorLong(
                sql,
                usuarioId,
                "Erro ao listar anotações do usuário.");
    }

    @Override
    public List<Anotacao> listarPorDisciplinaId(Long disciplinaId) {
        String sql = """
                SELECT *
                FROM anotacoes
                WHERE disciplina_id = ?
                ORDER BY data_criacao DESC
                """;

        return listarPorLong(
                sql,
                disciplinaId,
                "Erro ao listar anotações da disciplina.");
    }

    @Override
    public void atualizar(Anotacao anotacao) {
        String sql = """
                UPDATE anotacoes
                SET titulo = ?,
                    conteudo = ?,
                    disciplina_id = ?,
                    data_atualizacao = ?
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    preencherDadosAtualizacao(statement, anotacao);
                    statement.executeUpdate();
                }, "Erro ao atualizar anotação.");
    }

    @Override
    public void excluir(Long id) {
        String sql = """
                DELETE FROM anotacoes
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.executeUpdate();
                }, "Erro ao excluir anotação.");
    }

    private List<Anotacao> listarPorLong(
            String sql,
            Long parametro,
            String mensagemErro) {
        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, parametro);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        return mapearLista(resultSet);
                    }}, mensagemErro);
    }

    private List<Anotacao> mapearLista(ResultSet resultSet)
            throws SQLException {

        List<Anotacao> anotacoes = new ArrayList<>();

        while (resultSet.next()) {
            anotacoes.add(AnotacaoRowMapper.mapear(resultSet));
        }

        return anotacoes;
    }

    private void preencherDadosCadastro(
            PreparedStatement statement,
            Anotacao anotacao
    ) throws SQLException {

        statement.setString(1, anotacao.getTitulo());
        statement.setString(2, anotacao.getConteudo());
        statement.setLong(3, anotacao.getUsuarioId());
        preencherDisciplinaId(statement, 4, anotacao.getDisciplinaId());
        statement.setTimestamp(5, Timestamp.valueOf(anotacao.getDataCriacao()));
        statement.setTimestamp(6, Timestamp.valueOf(anotacao.getDataAtualizacao()));
    }

    private void preencherDadosAtualizacao(
            PreparedStatement statement,
            Anotacao anotacao
    ) throws SQLException {

        statement.setString(1, anotacao.getTitulo());
        statement.setString(2, anotacao.getConteudo());
        preencherDisciplinaId(statement, 3, anotacao.getDisciplinaId());
        statement.setTimestamp(4, Timestamp.valueOf(anotacao.getDataAtualizacao()));
        statement.setLong(5, anotacao.getId());
    }

    private void preencherDisciplinaId(
            PreparedStatement statement,
            int index,
            Long disciplinaId
    ) throws SQLException {

        if (disciplinaId == null) {
            statement.setNull(index, Types.BIGINT);
            return;
        }

        statement.setLong(index, disciplinaId);
    }
}
