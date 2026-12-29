package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.dto.Material;

import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class MaterialRepositoryJdbc implements MaterialRepository {

    @Override
    public List<Material> listar(Long disciplinaId) {
        return JdbcTemplate.executarComRetorno(
                "SELECT id, disciplina_id, titulo, url, tamanho FROM materiais WHERE disciplina_id = ? ORDER BY id",
                statement -> {
                    statement.setLong(1, disciplinaId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        List<Material> materiais = new ArrayList<>();

                        while (resultado.next()) {
                            materiais.add(new Material(
                                    resultado.getLong("id"),
                                    resultado.getLong("disciplina_id"),
                                    resultado.getString("titulo"),
                                    resultado.getString("url"),
                                    resultado.getObject("tamanho", Integer.class)
                            ));
                        }

                        return materiais;
                    }
                },
                "Erro ao listar os materiais."
        );
    }

    @Override
    public void salvar(Long disciplinaId, String titulo, String url) {
        JdbcTemplate.executar(
                "INSERT INTO materiais (disciplina_id, titulo, url) VALUES (?, ?, ?)",
                statement -> {
                    statement.setLong(1, disciplinaId);
                    statement.setString(2, titulo);
                    statement.setString(3, url);
                    statement.executeUpdate();
                },
                "Erro ao salvar o material."
        );
    }

    @Override
    public boolean atualizar(Long id, Long disciplinaId, String titulo, String url) {
        return JdbcTemplate.executarComRetorno(
                "UPDATE materiais SET titulo = ?, url = ? WHERE id = ? AND disciplina_id = ?",
                statement -> {
                    statement.setString(1, titulo);
                    statement.setString(2, url);
                    statement.setLong(3, id);
                    statement.setLong(4, disciplinaId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao atualizar o material."
        );
    }

    @Override
    public void salvarPdf(Long disciplinaId, String titulo, byte[] conteudo) {
        JdbcTemplate.executar(
                "INSERT INTO materiais (disciplina_id, titulo, arquivo, tamanho) VALUES (?, ?, ?, ?)",
                statement -> {
                    statement.setLong(1, disciplinaId);
                    statement.setString(2, titulo);
                    statement.setBytes(3, conteudo);
                    statement.setInt(4, conteudo.length);
                    statement.executeUpdate();
                },
                "Erro ao salvar o PDF."
        );
    }

    @Override
    public boolean renomear(Long id, Long disciplinaId, String titulo) {
        return JdbcTemplate.executarComRetorno(
                "UPDATE materiais SET titulo = ? WHERE id = ? AND disciplina_id = ?",
                statement -> {
                    statement.setString(1, titulo);
                    statement.setLong(2, id);
                    statement.setLong(3, disciplinaId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao atualizar o material."
        );
    }

    @Override
    public byte[] arquivo(Long id, Long disciplinaId) {
        return JdbcTemplate.executarComRetorno(
                "SELECT arquivo FROM materiais WHERE id = ? AND disciplina_id = ?",
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, disciplinaId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next() ? resultado.getBytes("arquivo") : null;
                    }
                },
                "Erro ao abrir o PDF."
        );
    }

    @Override
    public long espacoDoUsuario(Long usuarioId) {
        return JdbcTemplate.executarComRetorno(
                "SELECT COALESCE(SUM(m.tamanho), 0) FROM materiais m "
                        + "JOIN disciplinas d ON d.id = m.disciplina_id WHERE d.usuario_id = ?",
                statement -> {
                    statement.setLong(1, usuarioId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        resultado.next();
                        return resultado.getLong(1);
                    }
                },
                "Erro ao conferir o espaço usado."
        );
    }

    @Override
    public long espacoTotal() {
        return JdbcTemplate.executarComRetorno(
                "SELECT COALESCE(SUM(tamanho), 0) FROM materiais",
                statement -> {
                    try (ResultSet resultado = statement.executeQuery()) {
                        resultado.next();
                        return resultado.getLong(1);
                    }
                },
                "Erro ao conferir o espaço usado."
        );
    }

    @Override
    public boolean excluir(Long id, Long disciplinaId) {
        return JdbcTemplate.executarComRetorno(
                "DELETE FROM materiais WHERE id = ? AND disciplina_id = ?",
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, disciplinaId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao excluir o material."
        );
    }
}
