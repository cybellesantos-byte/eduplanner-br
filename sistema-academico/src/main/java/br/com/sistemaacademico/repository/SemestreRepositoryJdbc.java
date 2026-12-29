package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.dto.SemestreArquivado;

import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Semestres da pessoa. Cada uma tem no máximo UM aberto (o banco garante); ele nasce sozinho quando ela cadastra
 * a primeira disciplina, com o nome do semestre de hoje (ex.: 2026.2).
 */
public class SemestreRepositoryJdbc {

    /** "2026.1" até junho, "2026.2" depois. */
    static String nomeDeHoje() {
        LocalDate hoje = Agora.hoje();
        return hoje.getYear() + "." + (hoje.getMonthValue() >= 7 ? 2 : 1);
    }

    /** Se a pessoa não tem semestre aberto, abre um. Pedidos ao mesmo tempo não criam dois. */
    static void garantirAberto(Long usuarioId) {
        JdbcTemplate.executar(
                "INSERT INTO semestres (usuario_id, nome) SELECT ?, ? WHERE NOT EXISTS ("
                        + "SELECT 1 FROM semestres WHERE usuario_id = ? AND encerrado_em IS NULL) ON CONFLICT DO NOTHING",
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setString(2, nomeDeHoje());
                    statement.setLong(3, usuarioId);
                    statement.executeUpdate();
                },
                "Erro ao abrir o semestre."
        );
    }

    /**
     * Disciplinas sem semestre (por exemplo, criadas direto no banco) entram no semestre aberto, que é criado se
     * for preciso. Sem isto, "Encerrar semestre" não alcançaria essas disciplinas.
     */
    private void adotarSemSemestre(Long usuarioId) {
        JdbcTemplate.executar(
                "INSERT INTO semestres (usuario_id, nome) SELECT ?, ? WHERE EXISTS ("
                        + "SELECT 1 FROM disciplinas WHERE usuario_id = ? AND semestre_id IS NULL) AND NOT EXISTS ("
                        + "SELECT 1 FROM semestres WHERE usuario_id = ? AND encerrado_em IS NULL) ON CONFLICT DO NOTHING",
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setString(2, nomeDeHoje());
                    statement.setLong(3, usuarioId);
                    statement.setLong(4, usuarioId);
                    statement.executeUpdate();
                },
                "Erro ao abrir o semestre."
        );

        JdbcTemplate.executar(
                "UPDATE disciplinas SET semestre_id = (SELECT id FROM semestres WHERE usuario_id = ? "
                        + "AND encerrado_em IS NULL) WHERE usuario_id = ? AND semestre_id IS NULL AND EXISTS ("
                        + "SELECT 1 FROM semestres WHERE usuario_id = ? AND encerrado_em IS NULL)",
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setLong(2, usuarioId);
                    statement.setLong(3, usuarioId);
                    statement.executeUpdate();
                },
                "Erro ao organizar as disciplinas no semestre."
        );
    }

    /** O nome do semestre aberto, se houver. */
    public Optional<String> nomeDoAberto(Long usuarioId) {
        adotarSemSemestre(usuarioId);

        return JdbcTemplate.executarComRetorno(
                "SELECT nome FROM semestres WHERE usuario_id = ? AND encerrado_em IS NULL",
                statement -> {
                    statement.setLong(1, usuarioId);
                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next() ? Optional.of(resultado.getString(1)) : Optional.empty();
                    }
                },
                "Erro ao buscar o semestre."
        );
    }

    /** Encerra o semestre aberto, dando o nome escolhido. {@code false} se não havia nenhum aberto. */
    public boolean encerrar(Long usuarioId, String nome) {
        adotarSemSemestre(usuarioId);

        return JdbcTemplate.executarComRetorno(
                "UPDATE semestres SET nome = ?, encerrado_em = now() WHERE usuario_id = ? AND encerrado_em IS NULL",
                statement -> {
                    statement.setString(1, nome);
                    statement.setLong(2, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao encerrar o semestre."
        );
    }

    /**
     * Volta um semestre encerrado a ser o atual. Só dá se a pessoa não tiver outro aberto com disciplinas
     * (um aberto vazio, que sobrou depois de ela apagar tudo, é descartado).
     */
    public boolean reabrir(Long usuarioId, Long semestreId) {
        JdbcTemplate.executar(
                "DELETE FROM semestres WHERE usuario_id = ? AND encerrado_em IS NULL "
                        + "AND NOT EXISTS (SELECT 1 FROM disciplinas WHERE semestre_id = semestres.id)",
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.executeUpdate();
                },
                "Erro ao limpar o semestre vazio."
        );

        return JdbcTemplate.executarComRetorno(
                "UPDATE semestres SET encerrado_em = NULL WHERE id = ? AND usuario_id = ? AND encerrado_em IS NOT NULL "
                        + "AND NOT EXISTS (SELECT 1 FROM semestres WHERE usuario_id = ? AND encerrado_em IS NULL)",
                statement -> {
                    statement.setLong(1, semestreId);
                    statement.setLong(2, usuarioId);
                    statement.setLong(3, usuarioId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao reabrir o semestre."
        );
    }

    /** Semestres encerrados, o mais recente primeiro, cada um com as suas disciplinas. */
    public List<SemestreArquivado> historico(Long usuarioId) {
        String sql = """
                SELECT s.id AS semestre_id, s.nome AS semestre_nome, s.encerrado_em,
                       d.id, d.nome, d.professor, d.media, d.faltas, d.faltas_permitidas, d.status
                FROM semestres s
                LEFT JOIN disciplinas d ON d.semestre_id = s.id
                WHERE s.usuario_id = ? AND s.encerrado_em IS NOT NULL
                ORDER BY s.encerrado_em DESC, s.id DESC, d.nome
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);

                    Map<Long, String> nomes = new LinkedHashMap<>();
                    Map<Long, LocalDate> datas = new LinkedHashMap<>();
                    Map<Long, List<SemestreArquivado.Materia>> materias = new LinkedHashMap<>();

                    try (ResultSet r = statement.executeQuery()) {
                        while (r.next()) {
                            long semestre = r.getLong("semestre_id");
                            nomes.putIfAbsent(semestre, r.getString("semestre_nome"));
                            datas.putIfAbsent(semestre, r.getTimestamp("encerrado_em").toLocalDateTime().toLocalDate());
                            List<SemestreArquivado.Materia> lista =
                                    materias.computeIfAbsent(semestre, chave -> new ArrayList<>());

                            long disciplina = r.getLong("id");
                            if (!r.wasNull()) {
                                lista.add(new SemestreArquivado.Materia(
                                        disciplina,
                                        r.getString("nome"),
                                        r.getString("professor"),
                                        r.getBigDecimal("media"),
                                        r.getInt("faltas"),
                                        permitidas(r),
                                        "CONCLUIDA".equals(r.getString("status"))
                                ));
                            }
                        }
                    }

                    List<SemestreArquivado> resultado = new ArrayList<>();
                    nomes.forEach((id, nome) -> resultado.add(
                            new SemestreArquivado(id, nome, datas.get(id), materias.get(id))));
                    return resultado;
                },
                "Erro ao listar o histórico."
        );
    }

    private static Integer permitidas(ResultSet r) throws java.sql.SQLException {
        int valor = r.getInt("faltas_permitidas");
        return r.wasNull() ? null : valor;
    }
}
