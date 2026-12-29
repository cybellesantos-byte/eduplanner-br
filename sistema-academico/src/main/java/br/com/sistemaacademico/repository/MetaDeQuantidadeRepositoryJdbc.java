package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.model.MetaDeQuantidade;

import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MetaDeQuantidadeRepositoryJdbc implements MetaDeQuantidadeRepository {

    private static final String COLUNAS = "id, usuario_id, titulo, unidade, alvo, atual, prazo, disciplina_id";

    @Override
    public MetaDeQuantidade salvar(MetaDeQuantidade meta) {
        LimitePorConta.verificar("metas_de_quantidade", meta.getUsuarioId(), LimitePorConta.METAS, "metas");

        String sql = """
                INSERT INTO metas_de_quantidade (usuario_id, titulo, unidade, alvo, atual, prazo, disciplina_id)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """;

        Long id = JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, meta.getUsuarioId());
                    statement.setString(2, meta.getTitulo());
                    statement.setString(3, meta.getUnidade());
                    statement.setInt(4, meta.getAlvo());
                    statement.setInt(5, meta.getAtual());
                    preencherPrazo(statement, 6, meta);
                    preencherDisciplina(statement, 7, meta);

                    try (ResultSet resultado = statement.executeQuery()) {
                        if (resultado.next()) {
                            return resultado.getLong("id");
                        }

                        throw new RepositoryException("Nenhum ID foi retornado ao salvar a meta de quantidade.");
                    }
                },
                "Erro ao salvar a meta de quantidade."
        );

        meta.setId(id);
        return meta;
    }

    @Override
    public boolean atualizar(MetaDeQuantidade meta) {
        String sql = """
                UPDATE metas_de_quantidade
                SET titulo = ?, unidade = ?, alvo = ?, prazo = ?, disciplina_id = ?, atualizada_em = now()
                WHERE id = ? AND usuario_id = ?
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setString(1, meta.getTitulo());
                    statement.setString(2, meta.getUnidade());
                    statement.setInt(3, meta.getAlvo());
                    preencherPrazo(statement, 4, meta);
                    preencherDisciplina(statement, 5, meta);
                    statement.setLong(6, meta.getId());
                    statement.setLong(7, meta.getUsuarioId());
                    return statement.executeUpdate() > 0;
                },
                "Erro ao atualizar a meta de quantidade."
        );
    }

    @Override
    public Optional<MetaDeQuantidade> somar(Long id, Long usuarioId, int delta) {
        String sql = "UPDATE metas_de_quantidade"
                + " SET atual = LEAST(?, GREATEST(0, atual + ?)), atualizada_em = now()"
                + " WHERE id = ? AND usuario_id = ?"
                + " RETURNING " + COLUNAS;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setInt(1, TETO_DO_FEITO);
                    statement.setInt(2, delta);
                    statement.setLong(3, id);
                    statement.setLong(4, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
                    }
                },
                "Erro ao somar na meta de quantidade."
        );
    }

    @Override
    public boolean excluir(Long id, Long usuarioId) {
        return JdbcTemplate.executarComRetorno(
                "DELETE FROM metas_de_quantidade WHERE id = ? AND usuario_id = ?",
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao excluir a meta de quantidade."
        );
    }

    @Override
    public Optional<MetaDeQuantidade> buscarPorId(Long id, Long usuarioId) {
        return JdbcTemplate.executarComRetorno(
                "SELECT " + COLUNAS + " FROM metas_de_quantidade WHERE id = ? AND usuario_id = ?",
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
                    }
                },
                "Erro ao buscar a meta de quantidade."
        );
    }

    @Override
    public List<MetaDeQuantidade> listarPorUsuario(Long usuarioId) {
        return JdbcTemplate.executarComRetorno(
                "SELECT " + COLUNAS + " FROM metas_de_quantidade WHERE usuario_id = ? ORDER BY id",
                statement -> {
                    statement.setLong(1, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        List<MetaDeQuantidade> lista = new ArrayList<>();
                        while (resultado.next()) {
                            lista.add(mapear(resultado));
                        }
                        return lista;
                    }
                },
                "Erro ao listar as metas de quantidade."
        );
    }

    private static void preencherPrazo(PreparedStatement statement, int posicao, MetaDeQuantidade meta)
            throws SQLException {
        if (meta.getPrazo() == null) {
            statement.setNull(posicao, Types.DATE);
        } else {
            statement.setDate(posicao, Date.valueOf(meta.getPrazo()));
        }
    }

    private static void preencherDisciplina(PreparedStatement statement, int posicao, MetaDeQuantidade meta)
            throws SQLException {
        if (meta.getDisciplinaId() == null) {
            statement.setNull(posicao, Types.BIGINT);
        } else {
            statement.setLong(posicao, meta.getDisciplinaId());
        }
    }

    private static MetaDeQuantidade mapear(ResultSet resultado) throws SQLException {
        Date prazo = resultado.getDate("prazo");
        long disciplina = resultado.getLong("disciplina_id");
        Long disciplinaId = resultado.wasNull() ? null : disciplina;

        return new MetaDeQuantidade(
                resultado.getLong("id"),
                resultado.getLong("usuario_id"),
                resultado.getString("titulo"),
                resultado.getString("unidade"),
                resultado.getInt("alvo"),
                resultado.getInt("atual"),
                prazo == null ? null : prazo.toLocalDate(),
                disciplinaId
        );
    }
}
