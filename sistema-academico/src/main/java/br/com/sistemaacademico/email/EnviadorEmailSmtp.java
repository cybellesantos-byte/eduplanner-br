package br.com.sistemaacademico.email;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Properties;

public class EnviadorEmailSmtp implements EnviadorEmail {

    private static final Logger logger = LoggerFactory.getLogger(EnviadorEmailSmtp.class);

    private static final String TEMPO_LIMITE_EM_MS = "10000";

    private final ConfiguracaoEmail configuracao;
    private final Session sessao;

    public EnviadorEmailSmtp(ConfiguracaoEmail configuracao) {
        if (!configuracao.configurado()) {
            throw new IllegalArgumentException(
                    "MAIL_HOST é obrigatório para enviar e-mails."
            );
        }

        this.configuracao = configuracao;
        this.sessao = criarSessao(configuracao);
    }

    @Override
    public boolean disponivel() {
        return true;
    }

    @Override
    public void enviar(
            String destinatario,
            String assunto,
            String texto
    ) {
        try {
            MimeMessage mensagem = new MimeMessage(sessao);

            mensagem.setFrom(new InternetAddress(configuracao.remetente()));
            mensagem.setRecipient(
                    Message.RecipientType.TO,
                    new InternetAddress(destinatario, false)
            );
            mensagem.setSubject(assunto, "UTF-8");
            mensagem.setText(texto, "UTF-8");

            Transport.send(mensagem);

        } catch (MessagingException e) {
            throw new EmailException(
                    "Não foi possível enviar o e-mail.",
                    e
            );
        }
    }

    /**
     * As propriedades da conexão SMTP.
     *
     * Com STARTTLS ligado ele é OBRIGATÓRIO ({@code starttls.required}). Só "habilitar" não basta: se o
     * servidor não oferecer a criptografia, ou alguém no caminho a remover, a biblioteca seguiria em texto
     * puro e a senha do SMTP e o link de redefinição de senha viajariam sem proteção. Obrigatório, o envio
     * falha em vez de ir sem criptografia. O certificado também é conferido ({@code checkserveridentity}),
     * para que um servidor falso não se passe pelo verdadeiro.
     */
    static Properties propriedades(ConfiguracaoEmail configuracao) {
        Properties propriedades = new Properties();

        propriedades.put("mail.smtp.host", configuracao.host());
        propriedades.put("mail.smtp.port", String.valueOf(configuracao.porta()));
        propriedades.put("mail.smtp.starttls.enable", String.valueOf(configuracao.startTls()));
        propriedades.put("mail.smtp.starttls.required", String.valueOf(configuracao.startTls()));
        propriedades.put("mail.smtp.ssl.checkserveridentity", "true");
        propriedades.put("mail.smtp.connectiontimeout", TEMPO_LIMITE_EM_MS);
        propriedades.put("mail.smtp.timeout", TEMPO_LIMITE_EM_MS);
        propriedades.put("mail.smtp.writetimeout", TEMPO_LIMITE_EM_MS);

        if (configuracao.usaAutenticacao()) {
            propriedades.put("mail.smtp.auth", "true");
        }

        return propriedades;
    }

    private static Session criarSessao(ConfiguracaoEmail configuracao) {
        Properties propriedades = propriedades(configuracao);

        if (!configuracao.usaAutenticacao()) {
            return Session.getInstance(propriedades);
        }

        if (!configuracao.startTls()) {
            logger.warn("MAIL_STARTTLS=false com usuário e senha de SMTP: a senha do e-mail vai SEM "
                    + "criptografia pela rede. Use isso só num servidor de teste local.");
        }

        return Session.getInstance(
                propriedades,
                new Authenticator() {
                    @Override
                    protected PasswordAuthentication getPasswordAuthentication() {
                        return new PasswordAuthentication(
                                configuracao.usuario(),
                                configuracao.senha()
                        );
                    }
                }
        );
    }
}
