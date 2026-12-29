package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.AtualizarSenhaRequest;
import br.com.sistemaacademico.exception.ValidationException;

public final class AtualizarSenhaValidator {

    private AtualizarSenhaValidator() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void validar(AtualizarSenhaRequest request) {
        if (request == null) {
            throw new ValidationException("Dados da senha são obrigatórios.");
        }

        validarSenhaAtual(request.getSenhaAtual());
        SenhaValidator.validar(request.getNovaSenha());
    }

    private static void validarSenhaAtual(String senhaAtual) {
        if (senhaAtual == null || senhaAtual.isBlank()) {
            throw new ValidationException("Senha atual é obrigatória.");
        }
    }
}