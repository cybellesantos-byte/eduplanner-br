package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.model.ModoDeEstudo;
import br.com.sistemaacademico.model.SessaoEstudo;

import java.sql.Array;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class SessaoEstudoRepositoryJdbc implements SessaoEstudoRepository {

    private static final String COLUNAS = "id, usuario_id, disciplina_id, atividade_id, modo, alvo_min, foco_min, pausa_min, pausa_longa_min, "
            + "iniciada_em, acumulado_seg, retomada_em, finalizada_em, estudado_seg";

    @Override
    public SessaoEstudo salvar(SessaoEstudo sessao) {
        String sql = """
                INSERT INTO sessoes_estudo
                    (usuario_id, disciplina_id, atividade_id, modo, alvo_min, foco_min, pausa_min,
                     iniciada_em, acumulado_seg, retomada_em, pausa_longa_min)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """;

        Long id = JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, sessao.getUsuarioId());
                    definirLongOuNulo(statement, 2, sessao.getDisciplinaId());
                    definirLongOuNulo(statement, 3, sessao.getAtividadeId());
                    statement.setString(4, sessao.getModo().name());
                    definirInteiroOuNulo(statement, 5, sessao.getAlvoMin());
                    definirInteiroOuNulo(statement, 6, sessao.getFocoMin());
                    definirInteiroOuNulo(statement, 7, sessao.getPausaMin());
                    statement.setTimestamp(8, Timestamp.from(sessao.getIniciadaEm()));
                    statement.setInt(9, sessao.getAcumuladoSeg());
                    definirInstanteOuNulo(statement, 10, sessao.getRetomadaEm());
                    definirInteiroOuNulo(statement, 11, sessao.getPausaLongaMin());

                    try (ResultSet resultado = statement.executeQuery()) {
                        if (resultado.next()) {
                            return resultado.getLong("id");
                        }

                        throw new RepositoryException("Nenhum ID foi retornado ao salvar a sessão de estudo.");
                    }
                },
                "Erro ao salvar a sessão de estudo."
        );

        sessao.setId(id);
        return sessao;
    }

    @Override
    public Optional<SessaoEstudo> buscarEmAndamento(Long usuarioId) {
        String sql = "SELECT " + COLUNAS + " FROM sessoes_estudo WHERE usuario_id = ? AND finalizada_em IS NULL";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
                    }
                },
                "Erro ao buscar a sessão de estudo em andamento."
        );
    }

    @Override
    public Optional<SessaoEstudo> buscarPorId(Long id, Long usuarioId) {
        String sql = "SELECT " + COLUNAS + " FROM sessoes_estudo WHERE id = ? AND usuario_id = ?";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
                    }
                },
                "Erro ao buscar a sessão de estudo."
        );
    }

    @Override
    public boolean pausar(Long id, Long usuarioId, Instant agora) {
        // O WHERE só deixa passar a sessão que está RODANDO: dois cliques seguidos não somam duas vezes.
        String sql = """
                UPDATE sessoes_estudo
                SET acumulado_seg = acumulado_seg + GREATEST(0, EXTRACT(EPOCH FROM (?::timestamptz - retomada_em))::integer),
                    retomada_em = NULL
                WHERE id = ? AND usuario_id = ? AND finalizada_em IS NULL AND retomada_em IS NOT NULL
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setTimestamp(1, Timestamp.from(agora));
                    statement.setLong(2, id);
                    statement.setLong(3, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao pausar a sessão de estudo."
        );
    }

    @Override
    public boolean retomar(Long id, Long usuarioId, Instant agora) {
        String sql = """
                UPDATE sessoes_estudo
                SET retomada_em = ?
                WHERE id = ? AND usuario_id = ? AND finalizada_em IS NULL AND retomada_em IS NULL
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setTimestamp(1, Timestamp.from(agora));
                    statement.setLong(2, id);
                    statement.setLong(3, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao retomar a sessão de estudo."
        );
    }

    @Override
    public boolean finalizar(Long id, Long usuarioId, Instant finalizadaEm, long decorridoSeg, long estudadoSeg) {
        String sql = """
                UPDATE sessoes_estudo
                SET finalizada_em = ?, acumulado_seg = ?, retomada_em = NULL, estudado_seg = ?
                WHERE id = ? AND usuario_id = ? AND finalizada_em IS NULL
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setTimestamp(1, Timestamp.from(finalizadaEm));
                    statement.setInt(2, Math.toIntExact(decorridoSeg));
                    statement.setInt(3, Math.toIntExact(estudadoSeg));
                    statement.setLong(4, id);
                    statement.setLong(5, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao encerrar a sessão de estudo."
        );
    }

    @Override
    public boolean corrigir(Long id, Long usuarioId, int estudadoSeg, Long disciplinaId) {
        String sql = "UPDATE sessoes_estudo SET estudado_seg = ?, disciplina_id = ?"
                + " WHERE id = ? AND usuario_id = ? AND finalizada_em IS NOT NULL";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setInt(1, estudadoSeg);
                    if (disciplinaId == null) {
                        statement.setNull(2, java.sql.Types.BIGINT);
                    } else {
                        statement.setLong(2, disciplinaId);
                    }
                    statement.setLong(3, id);
                    statement.setLong(4, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao corrigir a sessão de estudo."
        );
    }

    @Override
    public boolean excluir(Long id, Long usuarioId) {
        String sql = "DELETE FROM sessoes_estudo WHERE id = ? AND usuario_id = ?";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao excluir a sessão de estudo."
        );
    }

    @Override
    public List<SessaoEstudo> listarEncerradas(Long usuarioId, Instant inicio, Instant fim) {
        String sql = "SELECT " + COLUNAS + """
                 FROM sessoes_estudo
                WHERE usuario_id = ? AND finalizada_em IS NOT NULL AND iniciada_em >= ? AND iniciada_em < ?
                ORDER BY iniciada_em, id
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setTimestamp(2, Timestamp.from(inicio));
                    statement.setTimestamp(3, Timestamp.from(fim));

                    List<SessaoEstudo> lista = new ArrayList<>();

                    try (ResultSet resultado = statement.executeQuery()) {
                        while (resultado.next()) {
                            lista.add(mapear(resultado));
                        }
                    }

                    return lista;
                },
                "Erro ao listar as sessões de estudo."
        );
    }

    @Override
    public Map<Long, Long> somarEstudadoPorAtividade(Long usuarioId, Collection<Long> atividadeIds) {
        if (atividadeIds == null || atividadeIds.isEmpty()) {
            return Map.of();
        }

        String sql = """
                SELECT atividade_id, SUM(estudado_seg)::bigint AS total
                FROM sessoes_estudo
                WHERE usuario_id = ? AND atividade_id = ANY (?) AND finalizada_em IS NOT NULL
                GROUP BY atividade_id
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    Array ids = statement.getConnection().createArrayOf("bigint", atividadeIds.toArray());

                    statement.setLong(1, usuarioId);
                    statement.setArray(2, ids);

                    Map<Long, Long> totais = new HashMap<>();

                    try (ResultSet resultado = statement.executeQuery()) {
                        while (resultado.next()) {
                            totais.put(resultado.getLong("atividade_id"), resultado.getLong("total"));
                        }
                    }

                    return totais;
                },
                "Erro ao somar o tempo estudado por atividade."
        );
    }

    // ---------------------------------------------------------------- apoio

    private static void definirLongOuNulo(PreparedStatement statement, int posicao, Long valor) throws SQLException {
        if (valor == null) {
            statement.setNull(posicao, Types.BIGINT);
        } else {
            statement.setLong(posicao, valor);
        }
    }

    private static void definirInteiroOuNulo(PreparedStatement statement, int posicao, Integer valor) throws SQLException {
        if (valor == null) {
            statement.setNull(posicao, Types.INTEGER);
        } else {
            statement.setInt(posicao, valor);
        }
    }

    private static void definirInstanteOuNulo(PreparedStatement statement, int posicao, Instant valor) throws SQLException {
        if (valor == null) {
            statement.setNull(posicao, Types.TIMESTAMP_WITH_TIMEZONE);
        } else {
            statement.setTimestamp(posicao, Timestamp.from(valor));
        }
    }

    private static Instant instanteOuNulo(ResultSet resultado, String coluna) throws SQLException {
        Timestamp valor = resultado.getTimestamp(coluna);

        return valor == null ? null : valor.toInstant();
    }

    private static Integer inteiroOuNulo(ResultSet resultado, String coluna) throws SQLException {
        int valor = resultado.getInt(coluna);

        return resultado.wasNull() ? null : valor;
    }

    private static SessaoEstudo mapear(ResultSet resultado) throws SQLException {
        SessaoEstudo s = new SessaoEstudo();

        s.setId(resultado.getLong("id"));
        s.setUsuarioId(resultado.getLong("usuario_id"));

        long disciplina = resultado.getLong("disciplina_id");
        s.setDisciplinaId(resultado.wasNull() ? null : disciplina);

        long atividade = resultado.getLong("atividade_id");
        s.setAtividadeId(resultado.wasNull() ? null : atividade);

        s.setModo(ModoDeEstudo.valueOf(resultado.getString("modo")));
        s.setAlvoMin(inteiroOuNulo(resultado, "alvo_min"));
        s.setFocoMin(inteiroOuNulo(resultado, "foco_min"));
        s.setPausaMin(inteiroOuNulo(resultado, "pausa_min"));
        s.setPausaLongaMin(inteiroOuNulo(resultado, "pausa_longa_min"));
        s.setIniciadaEm(instanteOuNulo(resultado, "iniciada_em"));
        s.setAcumuladoSeg(resultado.getInt("acumulado_seg"));
        s.setRetomadaEm(instanteOuNulo(resultado, "retomada_em"));
        s.setFinalizadaEm(instanteOuNulo(resultado, "finalizada_em"));
        s.setEstudadoSeg(inteiroOuNulo(resultado, "estudado_seg"));

        return s;
    }
}
