package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.exception.RepositoryException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class TokenRecuperacaoSenhaRepositoryJdbc
        implements TokenRecuperacaoSenhaRepository {

    @Override
    public void criar(
            Long usuarioId,
            String tokenHash,
            long validadeEmSegundos
    ) {
        try (Connection conexao = DatabaseConnection.getConnection()) {

            conexao.setAutoCommit(false);

            try {
                invalidarPendentes(conexao, usuarioId);
                inserir(conexao, usuarioId, tokenHash, validadeEmSegundos);

                conexao.commit();

            } catch (SQLException | RuntimeException e) {
                conexao.rollback();
                throw e;
            }

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Erro ao criar token de recuperação de senha.",
                    e
            );
        }
    }

    @Override
    public long contarCriadosNosUltimosSegundos(
            Long usuarioId,
            long segundos
    ) {
        String sql = """
                SELECT count(*)
                FROM tokens_recuperacao_senha
                WHERE usuario_id = ?
                  AND criado_em > now() - (? * INTERVAL '1 second')
                """;

        try (Connection conexao = DatabaseConnection.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {

            comando.setLong(1, usuarioId);
            comando.setLong(2, segundos);

            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getLong(1);
            }

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Erro ao contar tokens de recuperação de senha.",
                    e
            );
        }
    }

    @Override
    public boolean estaValido(String tokenHash) {
        String sql = """
                SELECT EXISTS (
                    SELECT 1
                    FROM tokens_recuperacao_senha t
                    JOIN usuarios u ON u.id = t.usuario_id
                    WHERE t.token_hash = ?
                      AND t.usado_em IS NULL
                      AND t.expira_em > now()
                )
                """;

        try (Connection conexao = DatabaseConnection.getConnection();
             PreparedStatement comando = conexao.prepareStatement(sql)) {

            comando.setString(1, tokenHash);

            try (ResultSet resultado = comando.executeQuery()) {
                resultado.next();
                return resultado.getBoolean(1);
            }

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Erro ao validar token de recuperação de senha.",
                    e
            );
        }
    }

    @Override
    public boolean redefinirSenha(
            String tokenHash,
            String novaSenhaHash
    ) {
        try (Connection conexao = DatabaseConnection.getConnection()) {

            conexao.setAutoCommit(false);

            try {
                Long usuarioId = consumirToken(conexao, tokenHash);

                if (usuarioId == null) {
                    conexao.rollback();
                    return false;
                }

                gravarSenha(conexao, usuarioId, novaSenhaHash);
                invalidarPendentes(conexao, usuarioId);

                conexao.commit();
                return true;

            } catch (SQLException | RuntimeException e) {
                conexao.rollback();
                throw e;
            }

        } catch (SQLException e) {
            throw new RepositoryException(
                    "Erro ao redefinir a senha.",
                    e
            );
        }
    }

    /**
     * Um único UPDATE confere tudo (existe, não usado, não vencido) e marca como
     * usado. Se dois pedidos chegarem juntos com o mesmo token, o banco deixa só
     * um deles passar. A conta pode estar desativada: é assim que ela volta.
     */
    private Long consumirToken(
            Connection conexao,
            String tokenHash
    ) throws SQLException {

        String sql = """
                UPDATE tokens_recuperacao_senha t
                SET usado_em = now()
                FROM usuarios u
                WHERE t.token_hash = ?
                  AND t.usado_em IS NULL
                  AND t.expira_em > now()
                  AND u.id = t.usuario_id
                RETURNING t.usuario_id
                """;

        try (PreparedStatement comando = conexao.prepareStatement(sql)) {

            comando.setString(1, tokenHash);

            try (ResultSet resultado = comando.executeQuery()) {
                return resultado.next()
                        ? resultado.getLong(1)
                        : null;
            }
        }
    }

    private void gravarSenha(
            Connection conexao,
            Long usuarioId,
            String novaSenhaHash
    ) throws SQLException {

        String sql = """
                UPDATE usuarios
                SET email_confirmado = TRUE, senha = ?,
                    ativo = TRUE,
                    senha_alterada_em = now(),
                    data_atualizacao = now()
                WHERE id = ?
                """;

        try (PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setString(1, novaSenhaHash);
            comando.setLong(2, usuarioId);
            comando.executeUpdate();
        }
    }

    private void invalidarPendentes(
            Connection conexao,
            Long usuarioId
    ) throws SQLException {

        String sql = """
                UPDATE tokens_recuperacao_senha
                SET usado_em = now()
                WHERE usuario_id = ?
                  AND usado_em IS NULL
                """;

        try (PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, usuarioId);
            comando.executeUpdate();
        }
    }

    private void inserir(
            Connection conexao,
            Long usuarioId,
            String tokenHash,
            long validadeEmSegundos
    ) throws SQLException {

        String sql = """
                INSERT INTO tokens_recuperacao_senha
                    (usuario_id, token_hash, criado_em, expira_em)
                VALUES
                    (?, ?, now(),
                     now() + (? * INTERVAL '1 second'))
                """;

        try (PreparedStatement comando = conexao.prepareStatement(sql)) {
            comando.setLong(1, usuarioId);
            comando.setString(2, tokenHash);
            comando.setLong(3, validadeEmSegundos);
            comando.executeUpdate();
        }
    }
}
