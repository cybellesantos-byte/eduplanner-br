package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.UsuarioRequest;
import br.com.sistemaacademico.exception.ValidationException;

public class UsuarioValidator {
    private UsuarioValidator() {
        throw new UnsupportedOperationException("Classe utilitária não pode ser instanciada.");
    }

    public static void validarCadastro(UsuarioRequest request) {

        validarRequest(request);

        NomeValidator.validar(request.getNome());
        EmailValidator.validar(request.getEmail());
        SenhaValidator.validar(request.getSenha());

    }

    private static void validarRequest(UsuarioRequest request) {

        if (request == null) {
            throw new ValidationException("Dados do usuário são obrigatórios.");
        }

    }
}
