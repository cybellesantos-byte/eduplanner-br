package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.exception.ValidationException;

import java.util.regex.Pattern;

public class NomeValidator {

    private static final int TAMANHO_MINIMO = 3;
    private static final int TAMANHO_MAXIMO = 150;

    private static final Pattern NOME_PATTERN =
            Pattern.compile("^[A-Za-zÀ-ÿ\\s]+$");

    private NomeValidator() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void validar(String nome) {

        validarObrigatoriedade(nome);

        nome = nome.trim();

        validarTamanho(nome);

        validarCaracteres(nome);

    }

    private static void validarObrigatoriedade(String nome) {

        if (nome == null || nome.isBlank()) {
            throw new ValidationException(
                    "Nome é obrigatório."
            );
        }

    }

    private static void validarTamanho(String nome) {

        if (nome.length() < TAMANHO_MINIMO) {
            throw new ValidationException(
                    "Nome deve possuir no mínimo "
                            + TAMANHO_MINIMO
                            + " caracteres."
            );
        }

        if (nome.length() > TAMANHO_MAXIMO) {
            throw new ValidationException(
                    "Nome excede o tamanho máximo permitido."
            );
        }

    }

    private static void validarCaracteres(String nome) {

        if (!NOME_PATTERN.matcher(nome).matches()) {
            throw new ValidationException(
                    "Nome deve conter apenas letras e espaços."
            );
        }

    }
}
