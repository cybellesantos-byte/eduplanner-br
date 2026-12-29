package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.ValidationException;

import java.sql.ResultSet;

/**
 * Teto de itens que uma conta guarda. Bem acima do uso normal; existe para uma conta sozinha não encher o banco.
 */
final class LimitePorConta {

    static final int DISCIPLINAS = 300; // todos os semestres juntos, com o histórico
    static final int TAREFAS = 1000;
    static final int EVENTOS = 1000;
    static final int ANOTACOES = 1000;
    static final int ATIVIDADES = 2000;
    static final int METAS = 200;

    private LimitePorConta() {
    }

    /** {@code tabela} vem sempre do código, nunca de quem usa o sistema. */
    static void verificar(String tabela, Long usuarioId, int maximo, String nome) {
        long total = JdbcTemplate.executarComRetorno(
                "SELECT count(*) FROM " + tabela + " WHERE usuario_id = ?",
                statement -> {
                    statement.setLong(1, usuarioId);
                    try (ResultSet resultado = statement.executeQuery()) {
                        resultado.next();
                        return resultado.getLong(1);
                    }
                },
                "Erro ao conferir o limite da conta."
        );

        if (total >= maximo) {
            throw new ValidationException("Você chegou ao limite de " + maximo + " " + nome
                    + ". Exclua o que não usa mais para criar outro.");
        }
    }
}
