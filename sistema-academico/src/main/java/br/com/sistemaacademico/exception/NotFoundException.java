package br.com.sistemaacademico.exception;

/**
 * O recurso pedido não existe (ou não é da pessoa que pediu). Vira HTTP 404.
 *
 * Diferente de ValidationException (HTTP 400), que é para dados enviados de
 * forma inválida: aqui o pedido estava correto, só não há nada naquele endereço.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String mensagem) {
        super(mensagem);
    }

    public NotFoundException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
