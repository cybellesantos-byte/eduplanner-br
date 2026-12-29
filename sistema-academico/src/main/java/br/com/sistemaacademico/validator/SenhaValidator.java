package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.exception.ValidationException;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public class SenhaValidator {
    private static final int TAMANHO_MINIMO = 8;

    /**
     * O BCrypt só usa os 72 primeiros BYTES da senha. Uma senha maior seria
     * recusada pela biblioteca (erro 500) ou, pior, teria o resto ignorado em
     * silêncio. O limite é em bytes, e não em caracteres, porque uma letra com
     * acento ocupa 2 bytes e um emoji ocupa 4.
     */
    public static final int TAMANHO_MAXIMO_EM_BYTES = 72;

    private static final Pattern LETRA_MAIUSCULA =
            Pattern.compile(".*[A-Z].*");

    private static final Pattern LETRA_MINUSCULA =
            Pattern.compile(".*[a-z].*");

    private static final Pattern NUMERO =
            Pattern.compile(".*\\d.*");

    private static final Pattern CARACTERE_ESPECIAL =
            Pattern.compile(".*[^A-Za-z0-9].*");

    private SenhaValidator() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void validar(String senha) {

        validarObrigatoriedade(senha);
        validarTamanho(senha);
        validarEspacos(senha);
        validarComplexidade(senha);

    }

    private static void validarObrigatoriedade(String senha) {

        if (senha == null || senha.isBlank()) {
            throw new ValidationException("Senha é obrigatória.");
        }

    }

    private static void validarTamanho(String senha) {

        if (senha.length() < TAMANHO_MINIMO) {
            throw new ValidationException(
                    "Senha deve possuir no mínimo "
                            + TAMANHO_MINIMO + " caracteres.");
        }

        if (senha.getBytes(StandardCharsets.UTF_8).length > TAMANHO_MAXIMO_EM_BYTES) {
            throw new ValidationException(
                    "Senha excede o tamanho máximo permitido ("
                            + TAMANHO_MAXIMO_EM_BYTES
                            + " bytes: cerca de 72 caracteres, menos se tiver acentos ou símbolos).");
        }

    }

    private static void validarEspacos(String senha) {

        if (senha.contains(" ")) {
            throw new ValidationException("Senha não pode conter espaços.");
        }

    }

    private static void validarComplexidade(String senha) {

        validarLetraMaiuscula(senha);
        validarLetraMinuscula(senha);
        validarNumero(senha);
        validarCaractereEspecial(senha);

    }

    private static void validarLetraMaiuscula(String senha) {

        if (!LETRA_MAIUSCULA.matcher(senha).matches()) {
            throw new ValidationException("Senha deve conter pelo menos uma letra maiúscula.");
        }

    }

    private static void validarLetraMinuscula(String senha) {

        if (!LETRA_MINUSCULA.matcher(senha).matches()) {
            throw new ValidationException("Senha deve conter pelo menos uma letra minúscula.");
        }

    }

    private static void validarNumero(String senha) {

        if (!NUMERO.matcher(senha).matches()) {
            throw new ValidationException("Senha deve conter pelo menos um número.");
        }

    }

    private static void validarCaractereEspecial(String senha) {

        if (!CARACTERE_ESPECIAL.matcher(senha).matches()) {
            throw new ValidationException("Senha deve conter pelo menos um caractere especial.");
        }

    }
}
