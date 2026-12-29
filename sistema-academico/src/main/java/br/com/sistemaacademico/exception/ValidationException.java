package br.com.sistemaacademico.exception;

public class ValidationException extends RuntimeException{
    public ValidationException(String mensagem) {
        super(mensagem);
    }
}
