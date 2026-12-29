package br.com.sistemaacademico.exception;

public class ForbiddenException extends RuntimeException{
    public ForbiddenException(String mensagem) {
        super(mensagem);
    }

    public ForbiddenException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
