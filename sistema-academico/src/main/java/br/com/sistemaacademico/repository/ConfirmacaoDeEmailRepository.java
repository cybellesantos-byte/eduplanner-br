package br.com.sistemaacademico.repository;

public interface ConfirmacaoDeEmailRepository {

    void marcarComoPendente(Long usuarioId);

    boolean pendente(Long usuarioId);

    /** Quantos links foram criados para a conta nas últimas 24 horas. */
    long criadosNoUltimoDia(Long usuarioId);

    /** Guarda o link (só o resumo dele), válido por 24 horas. */
    void guardarToken(Long usuarioId, String tokenHash);

    boolean tokenValido(String tokenHash);

    /** Confirma o e-mail da conta dona do link e apaga os links dela. Falso se o link não vale. */
    boolean confirmar(String tokenHash);

    /** Guarda o pedido de troca (válido por 24 horas) no lugar de qualquer pedido anterior da conta. */
    void guardarTroca(Long usuarioId, String novoEmail, String tokenHash);

    /** Esquece o pedido de troca que a conta tiver. */
    void descartarTroca(Long usuarioId);

    boolean trocaValida(String tokenHash);

    /** Passa o e-mail novo para a conta dona do link. Falso se o link não vale mais. */
    boolean trocar(String tokenHash);
}
