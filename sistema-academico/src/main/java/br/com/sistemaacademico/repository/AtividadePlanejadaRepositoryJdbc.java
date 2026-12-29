package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.model.AtividadePlanejada;

import java.sql.Array;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Types;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class AtividadePlanejadaRepositoryJdbc implements AtividadePlanejadaRepository {

    private static final String COLUNAS =
            "id, usuario_id, disciplina_id, tarefa_id, dia, titulo, hora_inicio, duracao_min, concluida";

    @Override
    public AtividadePlanejada salvar(AtividadePlanejada atividade) {
        LimitePorConta.verificar("atividades_planejadas", atividade.getUsuarioId(), LimitePorConta.ATIVIDADES, "atividades no planejamento");

        String sql = """
                INSERT INTO atividades_planejadas
                    (usuario_id, disciplina_id, tarefa_id, dia, titulo, hora_inicio, duracao_min, ordem)
                VALUES (?, ?, ?, ?, ?, ?, ?,
                    COALESCE((SELECT MAX(ordem) + 1 FROM atividades_planejadas WHERE usuario_id = ? AND dia = ?), 0))
                RETURNING id
                """;

        Long id = JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    preencherDados(statement, atividade, 1);
                    statement.setLong(8, atividade.getUsuarioId());
                    statement.setDate(9, Date.valueOf(atividade.getDia()));

                    try (ResultSet resultado = statement.executeQuery()) {
                        if (resultado.next()) {
                            return resultado.getLong("id");
                        }

                        throw new RepositoryException("Nenhum ID foi retornado ao salvar a atividade.");
                    }
                },
                "Erro ao salvar a atividade planejada."
        );

        atividade.setId(id);
        return atividade;
    }

    @Override
    public boolean atualizar(AtividadePlanejada atividade) {
        String sql = """
                UPDATE atividades_planejadas
                SET disciplina_id = ?, tarefa_id = ?, dia = ?, titulo = ?, hora_inicio = ?, duracao_min = ?,
                    atualizada_em = now()
                WHERE id = ? AND usuario_id = ?
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    preencherDadosSemUsuario(statement, atividade);
                    statement.setLong(7, atividade.getId());
                    statement.setLong(8, atividade.getUsuarioId());
                    return statement.executeUpdate() > 0;
                },
                "Erro ao atualizar a atividade planejada."
        );
    }

    @Override
    public Optional<AtividadePlanejada> buscarPorId(Long id, Long usuarioId) {
        String sql = "SELECT " + COLUNAS + " FROM atividades_planejadas WHERE id = ? AND usuario_id = ?";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
                    }
                },
                "Erro ao buscar a atividade planejada."
        );
    }

    @Override
    public List<AtividadePlanejada> listarPorPeriodo(Long usuarioId, LocalDate inicio, LocalDate fim) {
        String sql = "SELECT " + COLUNAS + """
                 FROM atividades_planejadas
                WHERE usuario_id = ? AND dia BETWEEN ? AND ?
                ORDER BY dia, hora_inicio NULLS LAST, ordem, id
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setDate(2, Date.valueOf(inicio));
                    statement.setDate(3, Date.valueOf(fim));

                    List<AtividadePlanejada> lista = new ArrayList<>();

                    try (ResultSet resultado = statement.executeQuery()) {
                        while (resultado.next()) {
                            lista.add(mapear(resultado));
                        }
                    }

                    return lista;
                },
                "Erro ao listar as atividades planejadas."
        );
    }

    @Override
    public boolean existeAlguma(Long usuarioId) {
        return JdbcTemplate.executarComRetorno(
                "SELECT EXISTS (SELECT 1 FROM atividades_planejadas WHERE usuario_id = ?)",
                statement -> {
                    statement.setLong(1, usuarioId);

                    try (java.sql.ResultSet resultado = statement.executeQuery()) {
                        return resultado.next() && resultado.getBoolean(1);
                    }
                },
                "Erro ao verificar se há atividades planejadas."
        );
    }

    @Override
    public boolean excluir(Long id, Long usuarioId) {
        String sql = "DELETE FROM atividades_planejadas WHERE id = ? AND usuario_id = ?";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao excluir a atividade planejada."
        );
    }

    @Override
    public boolean marcarConcluida(Long id, Long usuarioId, boolean concluida) {
        String sql = """
                UPDATE atividades_planejadas
                SET concluida = ?,
                    concluida_em = CASE WHEN ? THEN now() ELSE NULL END,
                    atualizada_em = now()
                WHERE id = ? AND usuario_id = ?
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setBoolean(1, concluida);
                    statement.setBoolean(2, concluida);
                    statement.setLong(3, id);
                    statement.setLong(4, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao marcar a atividade planejada."
        );
    }

    @Override
    public void definirOrdem(Long usuarioId, List<Long> idsNaNovaOrdem) {
        if (idsNaNovaOrdem == null || idsNaNovaOrdem.isEmpty()) {
            return;
        }

        // Um UPDATE só: o banco empareja cada id com a sua posição na lista (WITH ORDINALITY).
        String sql = """
                UPDATE atividades_planejadas a
                SET ordem = (nova.posicao - 1)::integer, atualizada_em = now()
                FROM unnest(?::bigint[]) WITH ORDINALITY AS nova (id, posicao)
                WHERE a.id = nova.id AND a.usuario_id = ?
                """;

        JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setArray(1, statement.getConnection().createArrayOf("bigint", idsNaNovaOrdem.toArray()));
                    statement.setLong(2, usuarioId);
                    return statement.executeUpdate();
                },
                "Erro ao reordenar as atividades planejadas."
        );
    }

    @Override
    public Map<Long, LocalDate> proximoDiaPorTarefa(Long usuarioId, Collection<Long> tarefaIds) {
        if (tarefaIds == null || tarefaIds.isEmpty()) {
            return Map.of();
        }

        String sql = """
                SELECT tarefa_id, MIN(dia) AS proximo
                FROM atividades_planejadas
                WHERE usuario_id = ? AND tarefa_id = ANY (?) AND concluida = FALSE
                GROUP BY tarefa_id
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    Array ids = statement.getConnection().createArrayOf("bigint", tarefaIds.toArray());

                    statement.setLong(1, usuarioId);
                    statement.setArray(2, ids);

                    Map<Long, LocalDate> dias = new HashMap<>();

                    try (ResultSet resultado = statement.executeQuery()) {
                        while (resultado.next()) {
                            dias.put(resultado.getLong("tarefa_id"), resultado.getDate("proximo").toLocalDate());
                        }
                    }

                    return dias;
                },
                "Erro ao buscar o próximo dia planejado das tarefas."
        );
    }

    // ---------------------------------------------------------------- apoio

    /** Parâmetros 1..7 do INSERT: usuário, disciplina, tarefa, dia, título, horário, duração. */
    private static void preencherDados(java.sql.PreparedStatement statement, AtividadePlanejada a, int primeiro)
            throws SQLException {
        statement.setLong(primeiro, a.getUsuarioId());
        definirLongOuNulo(statement, primeiro + 1, a.getDisciplinaId());
        definirLongOuNulo(statement, primeiro + 2, a.getTarefaId());
        statement.setDate(primeiro + 3, Date.valueOf(a.getDia()));
        statement.setString(primeiro + 4, a.getTitulo());
        definirHoraOuNulo(statement, primeiro + 5, a);
        definirDuracaoOuNulo(statement, primeiro + 6, a);
    }

    /** Parâmetros 1..6 do UPDATE: disciplina, tarefa, dia, título, horário, duração. */
    private static void preencherDadosSemUsuario(java.sql.PreparedStatement statement, AtividadePlanejada a)
            throws SQLException {
        definirLongOuNulo(statement, 1, a.getDisciplinaId());
        definirLongOuNulo(statement, 2, a.getTarefaId());
        statement.setDate(3, Date.valueOf(a.getDia()));
        statement.setString(4, a.getTitulo());
        definirHoraOuNulo(statement, 5, a);
        definirDuracaoOuNulo(statement, 6, a);
    }

    private static void definirLongOuNulo(java.sql.PreparedStatement statement, int posicao, Long valor)
            throws SQLException {
        if (valor == null) {
            statement.setNull(posicao, Types.BIGINT);
        } else {
            statement.setLong(posicao, valor);
        }
    }

    private static void definirHoraOuNulo(java.sql.PreparedStatement statement, int posicao, AtividadePlanejada a)
            throws SQLException {
        if (a.getHoraInicio() == null) {
            statement.setNull(posicao, Types.TIME);
        } else {
            statement.setTime(posicao, Time.valueOf(a.getHoraInicio()));
        }
    }

    private static void definirDuracaoOuNulo(java.sql.PreparedStatement statement, int posicao, AtividadePlanejada a)
            throws SQLException {
        if (a.getDuracaoMin() == null) {
            statement.setNull(posicao, Types.INTEGER);
        } else {
            statement.setInt(posicao, a.getDuracaoMin());
        }
    }

    private static AtividadePlanejada mapear(ResultSet resultado) throws SQLException {
        AtividadePlanejada a = new AtividadePlanejada();

        a.setId(resultado.getLong("id"));
        a.setUsuarioId(resultado.getLong("usuario_id"));

        long disciplina = resultado.getLong("disciplina_id");
        a.setDisciplinaId(resultado.wasNull() ? null : disciplina);

        long tarefa = resultado.getLong("tarefa_id");
        a.setTarefaId(resultado.wasNull() ? null : tarefa);

        a.setDia(resultado.getDate("dia").toLocalDate());
        a.setTitulo(resultado.getString("titulo"));

        Time hora = resultado.getTime("hora_inicio");
        a.setHoraInicio(hora == null ? null : hora.toLocalTime());

        int duracao = resultado.getInt("duracao_min");
        a.setDuracaoMin(resultado.wasNull() ? null : duracao);

        a.setConcluida(resultado.getBoolean("concluida"));

        return a;
    }
}
