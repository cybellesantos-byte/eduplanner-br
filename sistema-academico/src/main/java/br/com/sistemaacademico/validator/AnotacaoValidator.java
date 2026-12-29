package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.AnotacaoRequest;
import br.com.sistemaacademico.exception.ValidationException;

public final class AnotacaoValidator {

    private static final int TITULO_MINIMO = 3;
    private static final int TITULO_MAXIMO = 100;

    private static final int CONTEUDO_MINIMO = 5;
    private static final int CONTEUDO_MAXIMO = 5000;

    private AnotacaoValidator() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void validar(
            AnotacaoRequest request
    ) {
        validarRequest(request);
        validarTitulo(request.getTitulo());
        validarConteudo(request.getConteudo());
    }

    private static void validarRequest(
            AnotacaoRequest request
    ) {
        if (request == null) {
            throw new ValidationException(
                    "Dados da anotação são obrigatórios."
            );
        }
    }

    private static void validarTitulo(
            String titulo
    ) {

        if (titulo == null || titulo.isBlank()) {
            throw new ValidationException(
                    "Título é obrigatório."
            );
        }

        titulo = titulo.trim();

        if (titulo.length() < TITULO_MINIMO) {
            throw new ValidationException(
                    "Título deve possuir no mínimo "
                            + TITULO_MINIMO + " caracteres."
            );
        }

        if (titulo.length() > TITULO_MAXIMO) {
            throw new ValidationException(
                    "Título excede o limite permitido."
            );
        }
    }

    private static void validarConteudo(
            String conteudo
    ) {

        if (conteudo == null || conteudo.isBlank()) {
            throw new ValidationException(
                    "Conteúdo é obrigatório."
            );
        }

        conteudo = conteudo.trim();

        if (conteudo.length() < CONTEUDO_MINIMO) {
            throw new ValidationException(
                    "Conteúdo deve possuir no mínimo "
                            + CONTEUDO_MINIMO + " caracteres."
            );
        }

        if (conteudo.length() > CONTEUDO_MAXIMO) {
            throw new ValidationException(
                    "Conteúdo excede o limite permitido."
            );
        }
    }
}