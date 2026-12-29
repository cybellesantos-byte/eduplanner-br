package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.database.JdbcTemplate;

import java.sql.ResultSet;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Os relatos do "Fale com a gente" e quem pode lê-los. */
public class RelatoRepository {

    private static final DateTimeFormatter QUANDO = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");

    public record Relato(long id, String tipo, String mensagem, String tela, String quando, boolean resolvido,
                         String nome, String email) {
    }

    public void salvar(Long usuarioId, String tipo, String mensagem, String tela) {
        JdbcTemplate.executar(
                "INSERT INTO relatos (usuario_id, tipo, mensagem, tela) VALUES (?, ?, ?, ?)",
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setString(2, tipo);
                    statement.setString(3, mensagem);
                    statement.setString(4, tela);
                    statement.executeUpdate();
                },
                "Erro ao guardar o relato."
        );
    }

    public long enviadosNoUltimoDia(Long usuarioId) {
        return JdbcTemplate.executarComRetorno(
                "SELECT count(*) FROM relatos WHERE usuario_id = ? AND criado_em > now() - interval '24 hours'",
                statement -> {
                    statement.setLong(1, usuarioId);
                    try (ResultSet resultado = statement.executeQuery()) {
                        resultado.next();
                        return resultado.getLong(1);
                    }
                },
                "Erro ao contar os relatos."
        );
    }

    /** Os 200 mais recentes, com os abertos primeiro. */
    public List<Relato> listar() {
        return JdbcTemplate.executarComRetorno(
                "SELECT r.id, r.tipo, r.mensagem, r.tela, r.criado_em, r.resolvido_em, u.nome, u.email "
                        + "FROM relatos r JOIN usuarios u ON u.id = r.usuario_id "
                        + "ORDER BY r.resolvido_em IS NOT NULL, r.criado_em DESC, r.id DESC LIMIT 200",
                statement -> {
                    List<Relato> relatos = new ArrayList<>();
                    try (ResultSet linha = statement.executeQuery()) {
                        while (linha.next()) {
                            relatos.add(new Relato(
                                    linha.getLong("id"),
                                    linha.getString("tipo"),
                                    linha.getString("mensagem"),
                                    linha.getString("tela"),
                                    linha.getTimestamp("criado_em").toInstant().atZone(Agora.zona()).format(QUANDO),
                                    linha.getTimestamp("resolvido_em") != null,
                                    linha.getString("nome"),
                                    linha.getString("email")));
                        }
                    }
                    return relatos;
                },
                "Erro ao listar os relatos."
        );
    }

    public boolean marcar(long id, boolean resolvido) {
        return JdbcTemplate.executarComRetorno(
                "UPDATE relatos SET resolvido_em = CASE WHEN ? THEN now() END WHERE id = ?",
                statement -> {
                    statement.setBoolean(1, resolvido);
                    statement.setLong(2, id);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao atualizar o relato."
        );
    }

    /** A conta é a da administração? Só vale com o e-mail confirmado. */
    public boolean contaDoEndereco(Long usuarioId, String email) {
        return JdbcTemplate.executarComRetorno(
                "SELECT 1 FROM usuarios WHERE id = ? AND email = ? AND ativo AND email_confirmado",
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setString(2, email);
                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next();
                    }
                },
                "Erro ao conferir a conta."
        );
    }
}
