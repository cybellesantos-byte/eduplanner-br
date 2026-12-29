package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.model.AssinaturaPush;

import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class AssinaturaPushRepositoryJdbc implements AssinaturaPushRepository {

    @Override
    public void salvar(AssinaturaPush assinatura) {
        String sql = """
                INSERT INTO push_assinaturas (usuario_id, endpoint, chave_p256dh, chave_auth)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (endpoint) DO UPDATE
                SET usuario_id = EXCLUDED.usuario_id,
                    chave_p256dh = EXCLUDED.chave_p256dh,
                    chave_auth = EXCLUDED.chave_auth,
                    criada_em = now()
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setLong(1, assinatura.usuarioId());
                    statement.setString(2, assinatura.endpoint());
                    statement.setString(3, assinatura.chaveP256dh());
                    statement.setString(4, assinatura.chaveAuth());
                    statement.executeUpdate();
                },
                "Erro ao salvar a assinatura de push."
        );
    }

    @Override
    public List<AssinaturaPush> listarPorUsuario(Long usuarioId) {
        String sql = """
                SELECT id, usuario_id, endpoint, chave_p256dh, chave_auth
                FROM push_assinaturas
                WHERE usuario_id = ?
                ORDER BY id
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);

                    List<AssinaturaPush> lista = new ArrayList<>();

                    try (ResultSet resultado = statement.executeQuery()) {
                        while (resultado.next()) {
                            lista.add(new AssinaturaPush(
                                    resultado.getLong("id"),
                                    resultado.getLong("usuario_id"),
                                    resultado.getString("endpoint"),
                                    resultado.getString("chave_p256dh"),
                                    resultado.getString("chave_auth")
                            ));
                        }
                    }

                    return lista;
                },
                "Erro ao listar as assinaturas de push."
        );
    }

    @Override
    public List<Long> listarUsuariosComAssinatura() {
        String sql = """
                SELECT DISTINCT a.usuario_id
                FROM push_assinaturas a
                JOIN usuarios u ON u.id = a.usuario_id
                WHERE u.ativo = TRUE
                ORDER BY a.usuario_id
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    List<Long> ids = new ArrayList<>();

                    try (ResultSet resultado = statement.executeQuery()) {
                        while (resultado.next()) {
                            ids.add(resultado.getLong("usuario_id"));
                        }
                    }

                    return ids;
                },
                "Erro ao listar as contas com aparelhos inscritos."
        );
    }

    @Override
    public boolean excluirDoUsuario(Long usuarioId, String endpoint) {
        String sql = """
                DELETE FROM push_assinaturas
                WHERE usuario_id = ? AND endpoint = ?
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setString(2, endpoint);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao excluir a assinatura de push."
        );
    }

    @Override
    public void excluirPorEndpoint(String endpoint) {
        String sql = "DELETE FROM push_assinaturas WHERE endpoint = ?";

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setString(1, endpoint);
                    statement.executeUpdate();
                },
                "Erro ao excluir a assinatura de push."
        );
    }
}
