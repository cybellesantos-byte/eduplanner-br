package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;

import java.sql.ResultSet;

public class ConfirmacaoDeEmailRepositoryJdbc implements ConfirmacaoDeEmailRepository {

    @Override
    public void marcarComoPendente(Long usuarioId) {
        JdbcTemplate.executar(
                "UPDATE usuarios SET email_confirmado = FALSE WHERE id = ?",
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.executeUpdate();
                },
                "Erro ao marcar o e-mail como pendente."
        );
    }

    @Override
    public boolean pendente(Long usuarioId) {
        return existe("SELECT 1 FROM usuarios WHERE id = ? AND NOT email_confirmado",
                statement -> statement.setLong(1, usuarioId));
    }

    @Override
    public long criadosNoUltimoDia(Long usuarioId) {
        return JdbcTemplate.executarComRetorno(
                // cada link vale 24 horas: os que ainda não venceram foram criados no último dia
                "SELECT count(*) FROM tokens_confirmacao_email WHERE usuario_id = ? AND expira_em > now()",
                statement -> {
                    statement.setLong(1, usuarioId);
                    try (ResultSet resultado = statement.executeQuery()) {
                        resultado.next();
                        return resultado.getLong(1);
                    }
                },
                "Erro ao contar os links de confirmação."
        );
    }

    @Override
    public void guardarToken(Long usuarioId, String tokenHash) {
        JdbcTemplate.executar(
                "INSERT INTO tokens_confirmacao_email (token_hash, usuario_id, expira_em) "
                        + "VALUES (?, ?, now() + interval '24 hours')",
                statement -> {
                    statement.setString(1, tokenHash);
                    statement.setLong(2, usuarioId);
                    statement.executeUpdate();
                },
                "Erro ao guardar o link de confirmação."
        );
    }

    @Override
    public boolean tokenValido(String tokenHash) {
        return existe("SELECT 1 FROM tokens_confirmacao_email WHERE token_hash = ? AND expira_em > now()",
                statement -> statement.setString(1, tokenHash));
    }

    @Override
    public boolean confirmar(String tokenHash) {
        boolean valido = JdbcTemplate.executarComRetorno(
                "UPDATE usuarios SET email_confirmado = TRUE WHERE id = "
                        + "(SELECT usuario_id FROM tokens_confirmacao_email WHERE token_hash = ? AND expira_em > now())",
                statement -> {
                    statement.setString(1, tokenHash);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao confirmar o e-mail."
        );

        if (valido) {
            JdbcTemplate.executar(
                    "DELETE FROM tokens_confirmacao_email WHERE usuario_id = "
                            + "(SELECT usuario_id FROM tokens_confirmacao_email WHERE token_hash = ?)",
                    statement -> {
                        statement.setString(1, tokenHash);
                        statement.executeUpdate();
                    },
                    "Erro ao apagar os links de confirmação."
            );
        }

        return valido;
    }

    /*
     * O pedido vale se: não venceu, a conta está ativa, a senha não mudou depois dele (trocar a senha cancela o
     * pedido de quem tivesse entrado na conta) e ninguém passou a usar o endereço nesse meio tempo.
     */
    private static final String TROCA_QUE_VALE =
            "t.token_hash = ? AND t.expira_em > now() AND u.id = t.usuario_id AND u.ativo "
                    + "AND t.criado_em > u.senha_alterada_em "
                    + "AND NOT EXISTS (SELECT 1 FROM usuarios o WHERE o.email = t.email_novo)";

    @Override
    public void guardarTroca(Long usuarioId, String novoEmail, String tokenHash) {
        descartarTroca(usuarioId);
        JdbcTemplate.executar(
                "INSERT INTO tokens_troca_email (token_hash, usuario_id, email_novo, expira_em) "
                        + "VALUES (?, ?, ?, now() + interval '24 hours')",
                statement -> {
                    statement.setString(1, tokenHash);
                    statement.setLong(2, usuarioId);
                    statement.setString(3, novoEmail);
                    statement.executeUpdate();
                },
                "Erro ao guardar o pedido de troca de e-mail."
        );
    }

    @Override
    public void descartarTroca(Long usuarioId) {
        JdbcTemplate.executar(
                "DELETE FROM tokens_troca_email WHERE usuario_id = ?",
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.executeUpdate();
                },
                "Erro ao apagar o pedido de troca de e-mail."
        );
    }

    @Override
    public boolean trocaValida(String tokenHash) {
        return existe("SELECT 1 FROM tokens_troca_email t, usuarios u WHERE " + TROCA_QUE_VALE,
                statement -> statement.setString(1, tokenHash));
    }

    @Override
    public boolean trocar(String tokenHash) {
        // Tudo num comando só: ou o e-mail muda, o pedido é gasto e os links de senha mandados ao endereço
        // antigo deixam de valer, ou nada acontece.
        String sql = "WITH pedido AS ("
                + "DELETE FROM tokens_troca_email t USING usuarios u WHERE " + TROCA_QUE_VALE
                + " RETURNING t.usuario_id, t.email_novo), "
                + "links AS (UPDATE tokens_recuperacao_senha SET usado_em = now() "
                + "WHERE usado_em IS NULL AND usuario_id IN (SELECT usuario_id FROM pedido)) "
                + "UPDATE usuarios SET email = pedido.email_novo, email_confirmado = TRUE, "
                + "data_atualizacao = LOCALTIMESTAMP FROM pedido WHERE usuarios.id = pedido.usuario_id";

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setString(1, tokenHash);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao trocar o e-mail."
        );
    }

    private static boolean existe(String sql, Preparo preparo) {
        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    preparo.preencher(statement);
                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next();
                    }
                },
                "Erro ao consultar a confirmação de e-mail."
        );
    }

    private interface Preparo {
        void preencher(java.sql.PreparedStatement statement) throws java.sql.SQLException;
    }
}
