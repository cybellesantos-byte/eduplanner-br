package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.dto.NotaResponse;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class NotaRepositoryJdbc implements NotaRepository {

    @Override
    public List<NotaResponse> listar(Long disciplinaId) {
        String sql = "SELECT id, descricao, valor, peso FROM notas WHERE disciplina_id = ? ORDER BY id";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, disciplinaId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        List<NotaResponse> notas = new ArrayList<>();

                        while (resultado.next()) {
                            notas.add(new NotaResponse(
                                    resultado.getLong("id"),
                                    resultado.getString("descricao"),
                                    resultado.getBigDecimal("valor"),
                                    resultado.getBigDecimal("peso")
                            ));
                        }

                        return notas;
                    }
                },
                "Erro ao listar as notas."
        );
    }

    @Override
    public void travarDisciplina(Long disciplinaId) {
        JdbcTemplate.executar(
                "SELECT id FROM disciplinas WHERE id = ? FOR UPDATE",
                statement -> {
                    statement.setLong(1, disciplinaId);
                    statement.executeQuery().close();
                },
                "Erro ao reservar a disciplina."
        );
    }

    @Override
    public void salvar(Long disciplinaId, String descricao, BigDecimal valor, BigDecimal peso) {
        JdbcTemplate.executar(
                "INSERT INTO notas (disciplina_id, descricao, valor, peso) VALUES (?, ?, ?, ?)",
                statement -> {
                    statement.setLong(1, disciplinaId);
                    statement.setString(2, descricao);
                    statement.setBigDecimal(3, valor);
                    statement.setBigDecimal(4, peso);
                    statement.executeUpdate();
                },
                "Erro ao salvar a nota."
        );
    }

    @Override
    public boolean excluir(Long notaId, Long disciplinaId) {
        return JdbcTemplate.executarComRetorno(
                "DELETE FROM notas WHERE id = ? AND disciplina_id = ?",
                statement -> {
                    statement.setLong(1, notaId);
                    statement.setLong(2, disciplinaId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao excluir a nota."
        );
    }

    @Override
    public void recalcularMedia(Long disciplinaId) {
        String sql = """
                UPDATE disciplinas
                SET media = (SELECT ROUND(SUM(valor * peso) / SUM(peso), 2) FROM notas WHERE disciplina_id = ?),
                    data_atualizacao = ?
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setLong(1, disciplinaId);
                    statement.setTimestamp(2, Timestamp.valueOf(Agora.agora()));
                    statement.setLong(3, disciplinaId);
                    statement.executeUpdate();
                },
                "Erro ao calcular a média."
        );
    }
}
