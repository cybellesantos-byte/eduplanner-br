package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.model.MetaDeTempo;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MetaDeTempoRepositoryJdbc implements MetaDeTempoRepository {

    private static final String COLUNAS = "id, usuario_id, disciplina_id, minutos_por_semana";

    @Override
    public MetaDeTempo salvar(MetaDeTempo meta) {
        String sql = """
                INSERT INTO metas_de_tempo (usuario_id, disciplina_id, minutos_por_semana)
                VALUES (?, ?, ?)
                RETURNING id
                """;

        Long id = JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, meta.getUsuarioId());
                    preencherDisciplina(statement, 2, meta.getDisciplinaId());
                    statement.setInt(3, meta.getMinutosPorSemana());

                    try (ResultSet resultado = statement.executeQuery()) {
                        if (resultado.next()) {
                            return resultado.getLong("id");
                        }

                        throw new RepositoryException("Nenhum ID foi retornado ao salvar a meta de tempo.");
                    }
                },
                "Erro ao salvar a meta de tempo."
        );

        meta.setId(id);
        return meta;
    }

    @Override
    public boolean atualizar(MetaDeTempo meta) {
        String sql = """
                UPDATE metas_de_tempo
                SET disciplina_id = ?, minutos_por_semana = ?, atualizada_em = now()
                WHERE id = ? AND usuario_id = ?
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    preencherDisciplina(statement, 1, meta.getDisciplinaId());
                    statement.setInt(2, meta.getMinutosPorSemana());
                    statement.setLong(3, meta.getId());
                    statement.setLong(4, meta.getUsuarioId());
                    return statement.executeUpdate() > 0;
                },
                "Erro ao atualizar a meta de tempo."
        );
    }

    @Override
    public boolean excluir(Long id, Long usuarioId) {
        return JdbcTemplate.executarComRetorno(
                "DELETE FROM metas_de_tempo WHERE id = ? AND usuario_id = ?",
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao excluir a meta de tempo."
        );
    }

    @Override
    public Optional<MetaDeTempo> buscarPorId(Long id, Long usuarioId) {
        return JdbcTemplate.executarComRetorno(
                "SELECT " + COLUNAS + " FROM metas_de_tempo WHERE id = ? AND usuario_id = ?",
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
                    }
                },
                "Erro ao buscar a meta de tempo."
        );
    }

    @Override
    public List<MetaDeTempo> listarPorUsuario(Long usuarioId) {
        return JdbcTemplate.executarComRetorno(
                "SELECT " + COLUNAS + " FROM metas_de_tempo WHERE usuario_id = ?"
                        + " ORDER BY disciplina_id IS NOT NULL, id",
                statement -> {
                    statement.setLong(1, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        List<MetaDeTempo> lista = new ArrayList<>();
                        while (resultado.next()) {
                            lista.add(mapear(resultado));
                        }
                        return lista;
                    }
                },
                "Erro ao listar as metas de tempo."
        );
    }

    private static void preencherDisciplina(PreparedStatement statement, int posicao, Long disciplinaId)
            throws SQLException {
        if (disciplinaId == null) {
            statement.setNull(posicao, Types.BIGINT);
        } else {
            statement.setLong(posicao, disciplinaId);
        }
    }

    private static MetaDeTempo mapear(ResultSet resultado) throws SQLException {
        // wasNull() fala da ÚLTIMA coluna lida: por isso é conferido logo depois de ler a disciplina.
        long lida = resultado.getLong("disciplina_id");
        Long disciplinaId = resultado.wasNull() ? null : lida;

        return new MetaDeTempo(
                resultado.getLong("id"),
                resultado.getLong("usuario_id"),
                disciplinaId,
                resultado.getInt("minutos_por_semana")
        );
    }
}
