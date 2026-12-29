package br.com.sistemaacademico.email;

public interface EnviadorEmail {

    /**
     * Há um servidor de e-mail configurado? Sem ele, funções que dependem de
     * e-mail (como a recuperação de senha) ficam indisponíveis.
     */
    boolean disponivel();

    /**
     * Envia um e-mail de texto simples. Lança EmailException se falhar.
     */
    void enviar(
            String destinatario,
            String assunto,
            String texto
    );
}
