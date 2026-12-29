package br.com.sistemaacademico.repository;


import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.exception.ConflictException;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.mapper.UsuarioRowMapper;
import br.com.sistemaacademico.model.SituacaoDeAcesso;
import br.com.sistemaacademico.model.Usuario;

import org.postgresql.util.PSQLException;

import java.sql.*;
import java.time.OffsetDateTime;
import java.util.Optional;

// AINDA VAI MUDAR MUITA COISA
public class UsuarioRepositoryJdbc implements UsuarioRepository{

    @Override
    public Usuario salvar(Usuario usuario) {
        try {
            return inserir(usuario);

        } catch (RepositoryException erro) {
            throw traduzirViolacaoDeUnicidade(erro);
        }
    }

    private Usuario inserir(Usuario usuario) {
        String sql = """
                INSERT INTO usuarios
                (nome, email, senha, ativo, data_criacao, data_atualizacao, tema_cor, tema_modo)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING id
                """;

        Long idGerado = JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    preencherDadosCadastro(statement, usuario);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (resultSet.next()) {
                            return resultSet.getLong("id");
                        }

                        throw new RepositoryException(
                                "Nenhum ID foi retornado ao salvar usuário."
                        );
                    }
                },
                "Erro ao salvar usuário."
        );

        usuario.setId(idGerado);
        return usuario;
    }

    @Override
    public Optional<Usuario> buscarPorId(Long id) {
        String sql = """
                SELECT *
                FROM usuarios
                WHERE id = ?
                """;

        return buscarPorLong(sql, id, "Erro ao buscar usuário por ID.");
    }

    @Override
    public Optional<Usuario> buscarPorEmail(String email) {
        String sql = """
                SELECT *
                FROM usuarios
                WHERE email = ?
                """;

        return buscarPorString(sql, email, "Erro ao buscar usuário por email.");
    }

    @Override
    public boolean existePorEmail(String email) {
        String sql = """
                SELECT EXISTS (
                    SELECT 1
                    FROM usuarios
                    WHERE email = ?
                )
                """;

        return existePorString(sql, email, "Erro ao verificar email existente.");
    }

    @Override
    public void atualizar(Usuario usuario) {
        try {
            gravarAtualizacao(usuario);

        } catch (RepositoryException erro) {
            throw traduzirViolacaoDeUnicidade(erro);
        }
    }

    /**
     * O serviço confere "esse e-mail já existe?" antes de gravar, mas entre
     * a conferência e a gravação outro pedido pode passar na frente. Quem decide
     * de verdade é a restrição UNIQUE do banco. Quando ela recusa (código 23505
     * do PostgreSQL), isto vira um conflito (409) com a mensagem certa, e não um
     * erro interno (500).
     */
    private RuntimeException traduzirViolacaoDeUnicidade(RepositoryException erro) {
        if (!(erro.getCause() instanceof PSQLException psql)
                || !"23505".equals(psql.getSQLState())) {

            return erro;
        }

        String restricao = psql.getServerErrorMessage() == null
                ? null
                : psql.getServerErrorMessage().getConstraint();

        if ("usuarios_email_key".equals(restricao)) {
            return new ConflictException("Email já cadastrado.");
        }

        return new ConflictException("Já existe um cadastro com estes dados.");
    }

    private void gravarAtualizacao(Usuario usuario) {
        String sql = """
                UPDATE usuarios
                SET nome = ?,
                    email = ?,
                    senha = ?,
                    ativo = ?,
                    data_atualizacao = ?
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    preencherDadosAtualizacao(statement, usuario);
                    statement.executeUpdate();
                },
                "Erro ao atualizar usuário."
        );
    }

    @Override
    public void desativar(Long id) {
        String sql = """
                UPDATE usuarios
                SET ativo = false,
                    data_atualizacao = NOW()
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setLong(1, id);
                    statement.executeUpdate();
                },
                "Erro ao desativar usuário."
        );
    }

    @Override
    public void excluir(Long id) {
        JdbcTemplate.executar(
                "DELETE FROM usuarios WHERE id = ?",
                statement -> {
                    statement.setLong(1, id);
                    statement.executeUpdate();
                },
                "Erro ao excluir a conta."
        );
    }

    @Override
    public void atualizarSenha(Long id, String novaSenhaHash) {
        String sql = """
                UPDATE usuarios
                SET senha = ?,
                    senha_alterada_em = now(),
                    data_atualizacao = LOCALTIMESTAMP
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setString(1, novaSenhaHash);
                    statement.setLong(2, id);
                    statement.executeUpdate();
                },
                "Erro ao atualizar a senha do usuário."
        );
    }

    @Override
    public void atualizarHash(Long id, String hashAntigo, String hashNovo) {
        String sql = """
                UPDATE usuarios
                SET senha = ?
                WHERE id = ? AND senha = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setString(1, hashNovo);
                    statement.setLong(2, id);
                    statement.setString(3, hashAntigo);
                    statement.executeUpdate();
                },
                "Erro ao atualizar o hash da senha."
        );
    }

    @Override
    public void atualizarTemaCor(Long id, String temaCor) {
        String sql = """
                UPDATE usuarios
                SET tema_cor = ?,
                    data_atualizacao = LOCALTIMESTAMP
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setString(1, temaCor);
                    statement.setLong(2, id);
                    statement.executeUpdate();
                },
                "Erro ao atualizar a cor do tema do usuário."
        );
    }

    @Override
    public void atualizarPreferenciasDeNotificacao(Long id, boolean tarefas, boolean eventos, boolean resumo) {
        String sql = """
                UPDATE usuarios
                SET notif_tarefas = ?,
                    notif_eventos = ?,
                    notif_resumo = ?,
                    data_atualizacao = LOCALTIMESTAMP
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setBoolean(1, tarefas);
                    statement.setBoolean(2, eventos);
                    statement.setBoolean(3, resumo);
                    statement.setLong(4, id);
                    statement.executeUpdate();
                },
                "Erro ao atualizar as preferências de notificação do usuário."
        );
    }

    @Override
    public void atualizarTemaModo(Long id, String temaModo) {
        String sql = """
                UPDATE usuarios
                SET tema_modo = ?,
                    data_atualizacao = LOCALTIMESTAMP
                WHERE id = ?
                """;

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setString(1, temaModo);
                    statement.setLong(2, id);
                    statement.executeUpdate();
                },
                "Erro ao atualizar o modo do tema do usuário."
        );
    }

    @Override
    public Optional<SituacaoDeAcesso> buscarSituacaoDeAcesso(Long id, String jti) {
        String sql = """
                SELECT ativo, senha_alterada_em,
                       EXISTS (SELECT 1 FROM tokens_revogados WHERE jti = ?) AS revogado
                FROM usuarios
                WHERE id = ?
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setString(1, jti);
                    statement.setLong(2, id);

                    try (ResultSet resultado = statement.executeQuery()) {
                        if (!resultado.next()) {
                            return Optional.empty();
                        }

                        return Optional.of(
                                new SituacaoDeAcesso(
                                        resultado.getBoolean("ativo"),
                                        resultado.getObject(
                                                "senha_alterada_em",
                                                OffsetDateTime.class
                                        ).toInstant(),
                                        resultado.getBoolean("revogado")
                                )
                        );
                    }
                },
                "Erro ao consultar a situação de acesso do usuário."
        );
    }

    private Optional<Usuario> buscarPorString(
            String sql,
            String parametro,
            String mensagemErro
    ) {
        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setString(1, parametro);
                    return executarBuscaUsuario(statement.executeQuery());
                },
                mensagemErro
        );
    }

    private Optional<Usuario> buscarPorLong(
            String sql,
            Long parametro,
            String mensagemErro
    ) {
        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, parametro);
                    return executarBuscaUsuario(statement.executeQuery());
                },
                mensagemErro
        );
    }

    private Optional<Usuario> executarBuscaUsuario(ResultSet resultSet)
            throws SQLException {

        try (resultSet) {
            if (resultSet.next()) {
                return Optional.of(UsuarioRowMapper.mapear(resultSet));
            }

            return Optional.empty();
        }
    }

    private boolean existePorString(
            String sql,
            String parametro,
            String mensagemErro
    ) {
        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setString(1, parametro);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        resultSet.next();
                        return resultSet.getBoolean(1);
                    }
                },
                mensagemErro
        );
    }

    private void preencherDadosCadastro(
            java.sql.PreparedStatement statement,
            Usuario usuario
    ) throws SQLException {

        statement.setString(1, usuario.getNome());
        statement.setString(2, usuario.getEmail());
        statement.setString(3, usuario.getSenha());
        statement.setBoolean(4, usuario.isAtivo());
        statement.setTimestamp(5, Timestamp.valueOf(usuario.getDataCriacao()));
        statement.setTimestamp(6, Timestamp.valueOf(usuario.getDataAtualizacao()));
        statement.setString(7, usuario.getTemaCor());
        statement.setString(8, usuario.getTemaModo());
    }

    private void preencherDadosAtualizacao(
            java.sql.PreparedStatement statement,
            Usuario usuario
    ) throws SQLException {

        statement.setString(1, usuario.getNome());
        statement.setString(2, usuario.getEmail());
        statement.setString(3, usuario.getSenha());
        statement.setBoolean(4, usuario.isAtivo());
        statement.setTimestamp(5, Timestamp.valueOf(usuario.getDataAtualizacao()));
        statement.setLong(6, usuario.getId());
    }

    @Override
    public void revogarToken(String jti, java.time.Instant expiraEm) {
        JdbcTemplate.executar(
                "DELETE FROM tokens_revogados WHERE expira_em < now()",
                statement -> statement.executeUpdate(),
                "Erro ao limpar os acessos encerrados."
        );
        JdbcTemplate.executar(
                "INSERT INTO tokens_revogados (jti, expira_em) VALUES (?, ?) ON CONFLICT (jti) DO NOTHING",
                statement -> {
                    statement.setString(1, jti);
                    statement.setObject(2, java.time.OffsetDateTime.ofInstant(expiraEm, java.time.ZoneOffset.UTC));
                    statement.executeUpdate();
                },
                "Erro ao encerrar o acesso."
        );
    }
}
