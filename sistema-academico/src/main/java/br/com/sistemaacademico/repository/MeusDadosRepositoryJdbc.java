package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;

import java.sql.ResultSet;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tudo o que o sistema guarda de UMA pessoa, para ela baixar (direito de acesso da LGPD).
 *
 * <p>Cada consulta devolve a lista pronta em JSON (o próprio PostgreSQL monta) e TODA consulta filtra pelo dono.
 * Ficam de fora, de propósito: a senha (mesmo embaralhada), os tokens de login e de recuperação, as chaves das
 * notificações e o conteúdo dos PDFs (que a pessoa baixa na própria matéria).</p>
 *
 * <p>Tabela nova com dados de pessoas precisa entrar aqui: {@code MeusDadosTest} cobra isso.</p>
 */
public class MeusDadosRepositoryJdbc {

    private static final String DAS_MINHAS_MATERIAS =
            " WHERE disciplina_id IN (SELECT id FROM disciplinas WHERE usuario_id = ?)";

    private static final String DO_DONO = " WHERE usuario_id = ?";

    /** Nome da seção no arquivo, e a consulta (com um "?" para o número da conta). */
    static final Map<String, String> SECOES = new LinkedHashMap<>();

    static {
        SECOES.put("conta", "SELECT nome, email, data_criacao, data_atualizacao, tema_cor, tema_modo,"
                + " notif_tarefas, notif_eventos, notif_resumo FROM usuarios WHERE id = ?");
        SECOES.put("semestres", "SELECT * FROM semestres" + DO_DONO);
        SECOES.put("disciplinas", "SELECT * FROM disciplinas" + DO_DONO);
        SECOES.put("notas", "SELECT * FROM notas" + DAS_MINHAS_MATERIAS);
        SECOES.put("aulas", "SELECT * FROM aulas" + DAS_MINHAS_MATERIAS);
        SECOES.put("cartoes", "SELECT * FROM cartoes" + DAS_MINHAS_MATERIAS);
        SECOES.put("materiais", "SELECT id, disciplina_id, titulo, url, tamanho, criado_em FROM materiais"
                + DAS_MINHAS_MATERIAS);
        SECOES.put("tarefas", "SELECT * FROM tarefas" + DO_DONO);
        SECOES.put("eventos", "SELECT * FROM eventos" + DO_DONO);
        SECOES.put("anotacoes", "SELECT * FROM anotacoes" + DO_DONO);
        SECOES.put("atividades_planejadas", "SELECT * FROM atividades_planejadas" + DO_DONO);
        SECOES.put("atividade_etapas", "SELECT * FROM atividade_etapas" + DO_DONO);
        SECOES.put("metas", "SELECT * FROM metas" + DO_DONO);
        SECOES.put("metas_de_quantidade", "SELECT * FROM metas_de_quantidade" + DO_DONO);
        SECOES.put("metas_de_tempo", "SELECT * FROM metas_de_tempo" + DO_DONO);
        SECOES.put("sessoes_estudo", "SELECT * FROM sessoes_estudo" + DO_DONO);
        SECOES.put("relatos", "SELECT * FROM relatos" + DO_DONO);
        SECOES.put("aparelhos_com_notificacao", "SELECT criada_em FROM push_assinaturas" + DO_DONO);
    }

    /** O arquivo inteiro, em JSON. */
    public String exportar(Long usuarioId) {
        StringBuilder json = new StringBuilder("{");

        SECOES.forEach((nome, consulta) -> {
            if (json.length() > 1) {
                json.append(',');
            }
            json.append('\n').append('"').append(nome).append("\": ").append(listar(consulta, usuarioId));
        });

        return json.append("\n}\n").toString();
    }

    private String listar(String consulta, Long usuarioId) {
        String sql = "SELECT COALESCE(json_agg(t), '[]')::text FROM (" + consulta + ") t";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);
                    try (ResultSet resultado = statement.executeQuery()) {
                        resultado.next();
                        return resultado.getString(1);
                    }
                },
                "Erro ao reunir os dados da conta."
        );
    }
}
