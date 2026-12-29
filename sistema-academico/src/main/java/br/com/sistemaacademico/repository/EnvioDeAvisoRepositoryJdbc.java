package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.database.JdbcTemplate;

import java.sql.ResultSet;
import java.sql.Date;
import java.time.LocalDate;

public class EnvioDeAvisoRepositoryJdbc implements EnvioDeAvisoRepository {

    @Override
    public boolean reservar(Long usuarioId, LocalDate dia, int limiteDeTentativas) {
        // Primeira vez no dia: cria a linha (tentativa 1). Já existe: só conta mais uma tentativa
        // SE ainda não foi entregue e não passou do limite; senão não devolve linha nenhuma.
        String sql = """
                INSERT INTO push_envios (usuario_id, dia, tentativas, entregue)
                VALUES (?, ?, 1, FALSE)
                ON CONFLICT (usuario_id, dia) DO UPDATE
                SET tentativas = push_envios.tentativas + 1
                WHERE push_envios.entregue = FALSE
                  AND push_envios.tentativas < ?
                RETURNING tentativas
                """;

        return JdbcTemplate.executarComRetorno(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setDate(2, Date.valueOf(dia));
                    statement.setInt(3, limiteDeTentativas);

                    try (ResultSet resultado = statement.executeQuery()) {
                        return resultado.next();
                    }
                },
                "Erro ao reservar o envio do aviso diário."
        );
    }

    @Override
    public void marcarEntregue(Long usuarioId, LocalDate dia) {
        String sql = "UPDATE push_envios SET entregue = TRUE WHERE usuario_id = ? AND dia = ?";

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setLong(1, usuarioId);
                    statement.setDate(2, Date.valueOf(dia));
                    statement.executeUpdate();
                },
                "Erro ao marcar o aviso diário como entregue."
        );
    }

    @Override
    public void apagarAnterioresA(LocalDate dia) {
        String sql = "DELETE FROM push_envios WHERE dia < ?";

        JdbcTemplate.executar(
                sql,
                statement -> {
                    statement.setDate(1, Date.valueOf(dia));
                    statement.executeUpdate();
                },
                "Erro ao limpar os registros antigos de aviso."
        );
    }
}
