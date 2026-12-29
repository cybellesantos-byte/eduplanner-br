package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;
import br.com.sistemaacademico.dto.Cartao;

import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class CartaoRepositoryJdbc implements CartaoRepository {

    @Override
    public List<Cartao> listar(Long disciplinaId) {
        return JdbcTemplate.executarComRetorno(
                "SELECT id, disciplina_id, pergunta, resposta FROM cartoes WHERE disciplina_id = ? ORDER BY id",
                statement -> {
                    statement.setLong(1, disciplinaId);

                    try (ResultSet resultado = statement.executeQuery()) {
                        List<Cartao> cartoes = new ArrayList<>();

                        while (resultado.next()) {
                            cartoes.add(new Cartao(
                                    resultado.getLong("id"),
                                    resultado.getLong("disciplina_id"),
                                    resultado.getString("pergunta"),
                                    resultado.getString("resposta")
                            ));
                        }

                        return cartoes;
                    }
                },
                "Erro ao listar os cartões."
        );
    }

    @Override
    public void salvar(Long disciplinaId, String pergunta, String resposta) {
        JdbcTemplate.executar(
                "INSERT INTO cartoes (disciplina_id, pergunta, resposta) VALUES (?, ?, ?)",
                statement -> {
                    statement.setLong(1, disciplinaId);
                    statement.setString(2, pergunta);
                    statement.setString(3, resposta);
                    statement.executeUpdate();
                },
                "Erro ao salvar o cartão."
        );
    }

    @Override
    public boolean atualizar(Long id, Long disciplinaId, String pergunta, String resposta) {
        return JdbcTemplate.executarComRetorno(
                "UPDATE cartoes SET pergunta = ?, resposta = ? WHERE id = ? AND disciplina_id = ?",
                statement -> {
                    statement.setString(1, pergunta);
                    statement.setString(2, resposta);
                    statement.setLong(3, id);
                    statement.setLong(4, disciplinaId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao atualizar o cartão."
        );
    }

    @Override
    public boolean excluir(Long id, Long disciplinaId) {
        return JdbcTemplate.executarComRetorno(
                "DELETE FROM cartoes WHERE id = ? AND disciplina_id = ?",
                statement -> {
                    statement.setLong(1, id);
                    statement.setLong(2, disciplinaId);
                    return statement.executeUpdate() > 0;
                },
                "Erro ao excluir o cartão."
        );
    }
}
