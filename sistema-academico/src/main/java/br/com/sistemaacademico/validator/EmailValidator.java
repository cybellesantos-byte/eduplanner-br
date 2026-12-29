package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.exception.ValidationException;

import java.util.regex.Pattern;

public class EmailValidator {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"
    );

    private EmailValidator() {
    }

    public static void validar(String email) {

        if (email == null || email.isBlank()) {
            throw new ValidationException("Email é obrigatório.");
        }

        email = email.trim();

        if (email.length() > 255) {
            throw new ValidationException("Email excede o tamanho máximo permitido.");
        }

        if (!EMAIL_PATTERN.matcher(email).matches()) {
            throw new ValidationException("Email inválido.");
        }
    }
}
