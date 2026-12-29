package br.com.sistemaacademico.email;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * O e-mail de redefinição de senha leva um link que dá acesso à conta, e o SMTP leva a senha do e-mail.
 * Por isso a criptografia (STARTTLS) tem de ser OBRIGATÓRIA: se o servidor não a oferecer, ou alguém no
 * caminho a remover, o envio tem de FALHAR, e não seguir em texto puro.
 *
 * Aqui o servidor SMTP é um de mentira, que NÃO oferece STARTTLS e anota tudo o que recebe.
 */
@DisplayName("Envio de e-mail por SMTP: STARTTLS obrigatório")
class EnviadorEmailSmtpTest {

    private static final String SEGREDO_NO_TEXTO = "link-secreto-de-redefinicao-123";

    private ServerSocket servidor;
    private final List<String> recebido = new CopyOnWriteArrayList<>();

    @BeforeEach
    void ligarServidorSemStartTls() throws IOException {
        servidor = new ServerSocket(0);

        Thread fio = new Thread(this::atender, "smtp-de-mentira");
        fio.setDaemon(true);
        fio.start();
    }

    @AfterEach
    void desligar() throws IOException {
        servidor.close();
    }

    private ConfiguracaoEmail configuracao(String usuario, boolean startTls) {
        return new ConfiguracaoEmail(
                "localhost", servidor.getLocalPort(), usuario, usuario == null ? null : "senha-do-smtp",
                "nao-responda@eduplanner.local", startTls, "http://localhost:8080");
    }

    // ------------------------------------------------------------------ as propriedades

    @Test
    @DisplayName("Com STARTTLS ligado ele é obrigatório e o certificado do servidor é conferido")
    void propriedadesExigemStartTls() {
        Properties p = EnviadorEmailSmtp.propriedades(configuracao("ana@exemplo.com", true));

        assertEquals("true", p.get("mail.smtp.starttls.enable"));
        assertEquals("true", p.get("mail.smtp.starttls.required"));
        assertEquals("true", p.get("mail.smtp.ssl.checkserveridentity"));
        assertEquals("true", p.get("mail.smtp.auth"));
    }

    @Test
    @DisplayName("Sem usuário não há autenticação; com STARTTLS desligado (servidor de teste local) ele não é exigido")
    void propriedadesSemAutenticacaoESemStartTls() {
        Properties p = EnviadorEmailSmtp.propriedades(configuracao(null, false));

        assertEquals("false", p.get("mail.smtp.starttls.enable"));
        assertEquals("false", p.get("mail.smtp.starttls.required"));
        assertFalse(p.containsKey("mail.smtp.auth"));
    }

    // ------------------------------------------------------------------ o comportamento de verdade

    @Test
    @DisplayName("Servidor SEM STARTTLS: o envio falha e a mensagem NUNCA é transmitida em texto puro")
    void semStartTlsNaoEnviaOEmail() {
        EnviadorEmailSmtp enviador = new EnviadorEmailSmtp(configuracao(null, true));

        assertThrows(EmailException.class,
                () -> enviador.enviar("ana@exemplo.com", "Assunto", "Abra o link: " + SEGREDO_NO_TEXTO));

        assertFalse(recebido.stream().anyMatch(l -> l.contains(SEGREDO_NO_TEXTO)),
                "o link de redefinição não pode ter ido em texto puro: " + recebido);
        assertFalse(recebido.stream().anyMatch(l -> l.equalsIgnoreCase("DATA")), "recebido: " + recebido);
    }

    @Test
    @DisplayName("Servidor SEM STARTTLS: a SENHA do SMTP também não é enviada em texto puro")
    void semStartTlsNaoEnviaASenhaDoSmtp() {
        EnviadorEmailSmtp enviador = new EnviadorEmailSmtp(configuracao("ana@exemplo.com", true));

        assertThrows(EmailException.class,
                () -> enviador.enviar("ana@exemplo.com", "Assunto", "texto"));

        assertFalse(recebido.stream().anyMatch(l -> l.toUpperCase().startsWith("AUTH")),
                "a senha do SMTP não pode ter ido em texto puro: " + recebido);
    }

    @Test
    @DisplayName("Quem desliga o STARTTLS de propósito (servidor de teste local) ainda consegue enviar")
    void startTlsDesligadoDeProposito() {
        EnviadorEmailSmtp enviador = new EnviadorEmailSmtp(configuracao(null, false));

        enviador.enviar("ana@exemplo.com", "Assunto", "Abra o link: " + SEGREDO_NO_TEXTO);

        assertTrue(recebido.stream().anyMatch(l -> l.contains(SEGREDO_NO_TEXTO)),
                "o servidor de teste deveria ter recebido a mensagem: " + recebido);
    }

    // ------------------------------------------------------------------ o servidor de mentira

    /** Um SMTP mínimo que anuncia AUTH mas NÃO anuncia STARTTLS, e guarda cada linha recebida. */
    private void atender() {
        while (!servidor.isClosed()) {
            try (Socket cliente = servidor.accept()) {
                cliente.setSoTimeout(5000);

                BufferedReader entrada = new BufferedReader(
                        new InputStreamReader(cliente.getInputStream(), StandardCharsets.ISO_8859_1));
                OutputStream saida = cliente.getOutputStream();

                responder(saida, "220 smtp-de-mentira ESMTP");

                String linha;
                while ((linha = entrada.readLine()) != null) {
                    recebido.add(linha);
                    String comando = linha.toUpperCase();

                    if (comando.startsWith("EHLO")) {
                        responder(saida, "250-smtp-de-mentira\r\n250 AUTH PLAIN LOGIN");
                    } else if (comando.startsWith("AUTH")) {
                        responder(saida, "235 ok");
                    } else if (comando.equals("DATA")) {
                        responder(saida, "354 pode enviar");
                        while ((linha = entrada.readLine()) != null && !linha.equals(".")) {
                            recebido.add(linha);
                        }
                        responder(saida, "250 recebido");
                    } else if (comando.startsWith("QUIT")) {
                        responder(saida, "221 tchau");
                        break;
                    } else {
                        responder(saida, "250 ok");
                    }
                }
            } catch (IOException encerrado) {
                // o teste terminou ou o cliente desistiu (o que é justamente o esperado sem STARTTLS)
            }
        }
    }

    private static void responder(OutputStream saida, String resposta) throws IOException {
        saida.write((resposta + "\r\n").getBytes(StandardCharsets.ISO_8859_1));
        saida.flush();
    }
}
