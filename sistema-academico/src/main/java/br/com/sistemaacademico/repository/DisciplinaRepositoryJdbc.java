package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.mapper.DisciplinaRowMapper;
import br.com.sistemaacademico.model.Disciplina;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class DisciplinaRepositoryJdbc implements DisciplinaRepository {

    @Override
    public Disciplina salvar(Disciplina disciplina) {
        LimitePorConta.verificar("disciplinas", disciplina.getUsuarioId(), LimitePorConta.DISCIPLINAS, "disciplinas");
        SemestreRepositoryJdbc.garantirAberto(disciplina.getUsuarioId());

        String sql = """
                INSERT INTO disciplinas
                (
                    nome,
                    professor,
                    carga_horaria,
                    total_aulas,
                    faltas,
                    status,
                    media,
                    faltas_permitidas,
                    usuario_id,
                    data_criacao,
                    data_atualizacao,
                    cor,
                    semestre_id
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                        (SELECT id FROM semestres WHERE usuario_id = ? AND encerrado_em IS NULL))
                RETURNING id
                """;

        Long idGerado = JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    preencherDadosCadastro(statement, disciplina);
                    statement.setLong(13, disciplina.getUsuarioId());

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (resultSet.next()) {
                            return resultSet.getLong("id");
                        }

                        throw new RepositoryException(
                                "Erro ao obter ID da disciplina."
                        );
                    }
                },
                "Erro ao salvar disciplina."
        );

        disciplina.setId(idGerado);

        return disciplina;
    }

    @Override
    public Optional<Disciplina> buscarPorId(Long id) {
        String sql = """
                SELECT *
                FROM disciplinas
                WHERE id = ?
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, id);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (resultSet.next()) {
                            return Optional.of(
                                    DisciplinaRowMapper.mapear(resultSet)
                            );
                        }

                        return Optional.empty();
                    }
                },
                "Erro ao buscar disciplina."
        );
    }

    @Override
    public List<Disciplina> listarPorUsuarioId(Long usuarioId) {
        String sql = """
                SELECT *
                FROM disciplinas
                WHERE usuario_id = ?
                  AND NOT EXISTS (SELECT 1 FROM semestres s
                                  WHERE s.id = disciplinas.semestre_id AND s.encerrado_em IS NOT NULL)
                ORDER BY nome
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        return mapearLista(resultSet);
                    }
                },
                "Erro ao listar disciplinas do usuário."
        );
    }

    @Override
    public void atualizar(Disciplina disciplina) {
        String sql = """
                UPDATE disciplinas
                SET nome = ?,
                    professor = ?,
                    carga_horaria = ?,
                    total_aulas = ?,
                    faltas = ?,
                    status = ?,
                    media = COALESCE(
                        (SELECT ROUND(SUM(valor * peso) / SUM(peso), 2) FROM notas WHERE disciplina_id = disciplinas.id), ?),
                    faltas_permitidas = ?,
                    data_atualizacao = ?,
                    cor = ?
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    preencherDadosAtualizacao(statement, disciplina);
                    statement.executeUpdate();
                },
                "Erro ao atualizar disciplina."
        );
    }

    @Override
    public boolean somarFaltas(Long id, Long usuarioId, int delta) {
        String sql = """
                UPDATE disciplinas
                SET faltas = faltas + ?,
                    data_atualizacao = ?
                WHERE id = ?
                  AND usuario_id = ?
                  AND faltas + ? BETWEEN 0 AND total_aulas
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setInt(1, delta);
                    statement.setTimestamp(2, Timestamp.valueOf(Agora.agora()));
                    statement.setLong(3, id);
                    statement.setLong(4, usuarioId);
                    statement.setInt(5, delta);

                    return statement.executeUpdate() > 0;
                },
                "Erro ao somar faltas da disciplina."
        );
    }

    @Override
    public void excluir(Long id) {
        String sql = """
                DELETE FROM disciplinas
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.executeUpdate();
                },
                "Erro ao excluir disciplina."
        );
    }

    private List<Disciplina> mapearLista(
            ResultSet resultSet
    ) throws SQLException {

        List<Disciplina> disciplinas = new ArrayList<>();

        while (resultSet.next()) {
            disciplinas.add(
                    DisciplinaRowMapper.mapear(resultSet)
            );
        }

        return disciplinas;
    }

    private void preencherDadosCadastro(
            PreparedStatement statement,
            Disciplina disciplina
    ) throws SQLException {

        statement.setString(
                1,
                disciplina.getNome()
        );

        statement.setString(
                2,
                disciplina.getProfessor()
        );

        statement.setInt(
                3,
                disciplina.getCargaHoraria()
        );

        statement.setInt(
                4,
                disciplina.getTotalAulas()
        );

        statement.setInt(
                5,
                disciplina.getFaltas()
        );

        statement.setString(
                6,
                disciplina.getStatus().name()
        );

        definirMedia(
                statement,
                7,
                disciplina
        );

        definirFaltasPermitidas(
                statement,
                8,
                disciplina
        );

        statement.setLong(
                9,
                disciplina.getUsuarioId()
        );

        statement.setTimestamp(
                10,
                Timestamp.valueOf(
                        disciplina.getDataCriacao()
                )
        );

        statement.setTimestamp(
                11,
                Timestamp.valueOf(
                        disciplina.getDataAtualizacao()
                )
        );

        definirCor(statement, 12, disciplina);
    }

    private void preencherDadosAtualizacao(
            PreparedStatement statement,
            Disciplina disciplina
    ) throws SQLException {

        statement.setString(
                1,
                disciplina.getNome()
        );

        statement.setString(
                2,
                disciplina.getProfessor()
        );

        statement.setInt(
                3,
                disciplina.getCargaHoraria()
        );

        statement.setInt(
                4,
                disciplina.getTotalAulas()
        );

        statement.setInt(
                5,
                disciplina.getFaltas()
        );

        statement.setString(
                6,
                disciplina.getStatus().name()
        );

        definirMedia(
                statement,
                7,
                disciplina
        );

        definirFaltasPermitidas(
                statement,
                8,
                disciplina
        );

        statement.setTimestamp(
                9,
                Timestamp.valueOf(
                        disciplina.getDataAtualizacao()
                )
        );

        definirCor(statement, 10, disciplina);

        statement.setLong(
                11,
                disciplina.getId()
        );
    }

    private void definirCor(PreparedStatement statement, int indice, Disciplina disciplina) throws SQLException {
        if (disciplina.getCor() == null) {
            statement.setNull(indice, Types.SMALLINT);
            return;
        }

        statement.setInt(indice, disciplina.getCor());
    }

    private void definirFaltasPermitidas(
            PreparedStatement statement,
            int indice,
            Disciplina disciplina
    ) throws SQLException {

        if (disciplina.getFaltasPermitidas() == null) {
            statement.setNull(
                    indice,
                    Types.INTEGER
            );

            return;
        }

        statement.setInt(
                indice,
                disciplina.getFaltasPermitidas()
        );
    }

    private void definirMedia(
            PreparedStatement statement,
            int indice,
            Disciplina disciplina
    ) throws SQLException {

        if (disciplina.getMedia() == null) {
            statement.setNull(
                    indice,
                    Types.NUMERIC
            );

            return;
        }

        statement.setBigDecimal(
                indice,
                disciplina.getMedia()
        );
    }
}