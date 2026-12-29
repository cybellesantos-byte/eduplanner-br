package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.model.EtapaAtividade;

import java.sql.Array;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class EtapaAtividadeRepositoryJdbc implements EtapaAtividadeRepository {

    private static final String COLUNAS = "id, usuario_id, atividade_id, titulo, concluida";

    @Override
    public EtapaAtividade salvar(EtapaAtividade etapa) {
        // A nova etapa vai para o fim da lista da atividade.
        String sql = """
                INSERT INTO atividade_etapas (usuario_id, atividade_id, titulo, ordem)
                VALUES (?, ?, ?,
                    COALESCE((SELECT MAX(ordem) + 1 FROM atividade_etapas WHERE atividade_id = ?), 0))
                RETURNING id
                """;

        Long id = JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, etapa.getUsuarioId());
                    statement.setLong(2, etapa.getAtividadeId());
                    statement.setString(3, etapa.getTitulo());
                    statement.setLong(4, etapa.getAtividadeId());

                    try (ResultSet resultado = statement.executeQuery()) {
                        if (resultado.next()) {
                            return resultado.getLong("id");
                        }

                        throw new RepositoryException("Nenhum ID foi retornado ao salvar a etapa.");
                    }
                },
                "Erro ao salvar a etapa da atividade."
        );

        etapa.setId(id);
        return etapa;
    }

    @Override
    public Optional<EtapaAtividade> buscarPorId(Long id, Long usuarioId) {
        String sql = "SELECT " + COLUNAS + " FROM atividade_etapas WHERE id = ? AND usuario_id = ?";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
                    }
                },
                "Erro ao buscar a etapa da atividade."
        );
    }

    @Override
    public List<EtapaAtividade> listarPorAtividades(Long usuarioId, List<Long> atividadeIds) {
        if (atividadeIds == null || atividadeIds.isEmpty()) {
            return List.of();
        }

        String sql = "SELECT " + COLUNAS + """
                 FROM atividade_etapas
                WHERE usuario_id = ? AND atividade_id = ANY (?)
                ORDER BY atividade_id, ordem, id
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    Array ids = statement.getConnection().createArrayOf("bigint", atividadeIds.toArray());

                    statement.setLong(1, usuarioId);
                    statement.setArray(2, ids);

                    List<EtapaAtividade> lista = new ArrayList<>();

                    try (ResultSet resultado = statement.executeQuery()) {
                        while (resultado.next()) {
                            lista.add(mapear(resultado));
                        }
                    }

                    return lista;
                },
                "Erro ao listar as etapas das atividades."
        );
    }

    @Override
    public int contarDaAtividade(Long atividadeId, Long usuarioId) {
        String sql = "SELECT count(*) FROM atividade_etapas WHERE atividade_id = ? AND usuario_id = ?";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, atividadeId);
                    statement.setLong(2, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        resultado.next();
                        return resultado.getInt(1);
                    }
                },
                "Erro ao contar as etapas da atividade."
        );
    }

    @Override
    public boolean marcarConcluida(Long id, Long usuarioId, boolean concluida) {
        String sql = "UPDATE atividade_etapas SET concluida = ? WHERE id = ? AND usuario_id = ?";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setBoolean(1, concluida);
                    statement.setLong(2, id);
                    statement.setLong(3, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao marcar a etapa da atividade."
        );
    }

    @Override
    public boolean excluir(Long id, Long usuarioId) {
        String sql = "DELETE FROM atividade_etapas WHERE id = ? AND usuario_id = ?";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao excluir a etapa da atividade."
        );
    }

    private static EtapaAtividade mapear(ResultSet resultado) throws java.sql.SQLException {
        EtapaAtividade e = new EtapaAtividade();

        e.setId(resultado.getLong("id"));
        e.setUsuarioId(resultado.getLong("usuario_id"));
        e.setAtividadeId(resultado.getLong("atividade_id"));
        e.setTitulo(resultado.getString("titulo"));
        e.setConcluida(resultado.getBoolean("concluida"));

        return e;
    }
}
