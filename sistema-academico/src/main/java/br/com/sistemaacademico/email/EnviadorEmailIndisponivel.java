package br.com.sistemaacademico.email;

/**
 * Usado quando não há servidor de e-mail configurado. Em vez de fingir que
 * enviou (ou de escrever o link no log), diz com clareza que não dá.
 */
public class EnviadorEmailIndisponivel implements EnviadorEmail {

    @Override
    public boolean disponivel() {
        return false;
    }

    @Override
    public void enviar(
            String destinatario,
            String assunto,
            String texto
    ) {
        throw new EmailException(
                "Envio de e-mail não configurado (defina MAIL_HOST)."
        );
    }
}
