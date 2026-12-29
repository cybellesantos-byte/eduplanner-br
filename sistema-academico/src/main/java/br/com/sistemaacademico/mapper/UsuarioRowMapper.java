package br.com.sistemaacademico.mapper;

import br.com.sistemaacademico.model.Usuario;

import java.sql.ResultSet;
import java.sql.SQLException;

// OBS PARA A EQUIPE: Esta classe funciona como um "tradutor" (Mapper).
// Ela pega o resultado bruto que vem do banco de dados (o ResultSet)
// e converte para o nosso objeto Java (Usuario).
// Criamos isso para não precisar repetir a montagem do objeto em toda
// busca por ID, por Email lá no Repository.

public class UsuarioRowMapper {

    private UsuarioRowMapper() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static Usuario mapear(ResultSet resultSet)
            throws SQLException {

        Usuario usuario = new Usuario(
                resultSet.getLong("id"),
                resultSet.getString("nome"),
                resultSet.getString("email"),
                resultSet.getString("senha"),
                resultSet.getBoolean("ativo"),
                resultSet.getTimestamp("data_criacao")
                        .toLocalDateTime(),
                resultSet.getTimestamp("data_atualizacao")
                        .toLocalDateTime()
        );

        usuario.setTemaCor(resultSet.getString("tema_cor"));
        usuario.setTemaModo(resultSet.getString("tema_modo"));
        usuario.setNotifTarefas(resultSet.getBoolean("notif_tarefas"));
        usuario.setNotifEventos(resultSet.getBoolean("notif_eventos"));
        usuario.setNotifResumo(resultSet.getBoolean("notif_resumo"));

        return usuario;
    }
}
