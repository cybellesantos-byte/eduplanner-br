package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.dto.Aula;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class AulaRepositoryJdbc implements AulaRepository {

    @Override
    public List<Aula> listar(Long usuarioId) {
        String sql = """
                SELECT a.id, a.disciplina_id, d.nome, d.professor, d.cor, a.dia_semana, a.inicio, a.fim, a.sala
                FROM aulas a
                JOIN disciplinas d ON d.id = a.disciplina_id
                WHERE d.usuario_id = ?
                  AND NOT EXISTS (SELECT 1 FROM semestres s
                                  WHERE s.id = d.semestre_id AND s.encerrado_em IS NOT NULL)
                ORDER BY a.dia_semana, a.inicio, a.fim, d.nome
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        List<Aula> aulas = new ArrayList<>();

                        while (resultado.next()) {
                            aulas.add(new Aula(
                                    resultado.getLong("id"),
                                    resultado.getLong("disciplina_id"),
                                    resultado.getString("nome"),
                                    resultado.getString("professor"),
                                    resultado.getObject("cor", Integer.class),
                                    resultado.getInt("dia_semana"),
                                    resultado.getObject("inicio", LocalTime.class),
                                    resultado.getObject("fim", LocalTime.class),
                                    resultado.getString("sala"),
                                    false
                            ));
                        }

                        return aulas;
                    }
                },
                "Erro ao listar as aulas."
        );
    }

    @Override
    public void salvar(Long disciplinaId, int diaSemana, LocalTime inicio, LocalTime fim, String sala) {
        JdbcTemplate.executar(
                "INSERT INTO aulas (disciplina_id, dia_semana, inicio, fim, sala) VALUES (?, ?, ?, ?, ?)",
                statement -> {
                    preencher(statement, disciplinaId, diaSemana, inicio, fim, sala);
                    statement.executeUpdate();
                },
                "Erro ao salvar a aula."
        );
    }

    @Override
    public boolean atualizar(Long id, Long usuarioId, Long disciplinaId, int diaSemana, LocalTime inicio,
                             LocalTime fim, String sala) {
        String sql = """
                UPDATE aulas
                SET disciplina_id = ?, dia_semana = ?, inicio = ?, fim = ?, sala = ?
                WHERE id = ? AND disciplina_id IN (SELECT id FROM disciplinas WHERE usuario_id = ?)
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    preencher(statement, disciplinaId, diaSemana, inicio, fim, sala);
                    statement.setLong(6, id);
                    statement.setLong(7, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao atualizar a aula."
        );
    }

    @Override
    public boolean excluir(Long id, Long usuarioId) {
        String sql = """
                DELETE FROM aulas
                WHERE id = ? AND disciplina_id IN (SELECT id FROM disciplinas WHERE usuario_id = ?)
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao excluir a aula."
        );
    }

    private static void preencher(PreparedStatement statement, Long disciplinaId, int diaSemana, LocalTime inicio,
                                  LocalTime fim, String sala) throws SQLException {
        statement.setLong(1, disciplinaId);
        statement.setInt(2, diaSemana);
        statement.setObject(3, inicio);
        statement.setObject(4, fim);
        statement.setString(5, sala);
    }
}
