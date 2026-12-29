package br.com.sistemaacademico.push;

import br.com.sistemaacademico.model.AssinaturaPush;
import nl.martijndwars.webpush.Encoding;
import nl.martijndwars.webpush.Notification;
import nl.martijndwars.webpush.PushService;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.Security;

/**
 * Envio de verdade, pela biblioteca web-push (criptografia do padrão RFC 8291 e assinatura
 * VAPID). Nunca escreve o endereço do aparelho nem o conteúdo no log: só o resultado.
 */
public class EnviadorPushWebPush implements EnviadorPush {

    private static final Logger logger = LoggerFactory.getLogger(EnviadorPushWebPush.class);

    /** Quanto tempo o serviço de push guarda a mensagem se o aparelho estiver desligado. */
    static final int VALIDADE_EM_SEGUNDOS = 60 * 60 * 12;

    private final PushService servico;

    public EnviadorPushWebPush(ConfiguracaoPush configuracao) {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }

        try {
            this.servico = new PushService(
                    configuracao.chavePublica(),
                    configuracao.chavePrivada(),
                    configuracao.contato()
            );
        } catch (Exception erro) {
            throw new IllegalStateException(
                    "As chaves VAPID são inválidas. Gere novas com GeradorDeChavesVapid.", erro
            );
        }
    }

    @Override
    public Resultado enviar(AssinaturaPush assinatura, String mensagemJson) {
        try {
            Notification notificacao = new Notification(
                    assinatura.endpoint(),
                    assinatura.chaveP256dh(),
                    assinatura.chaveAuth(),
                    mensagemJson.getBytes(StandardCharsets.UTF_8),
                    VALIDADE_EM_SEGUNDOS
            );

            // AES128GCM é o padrão atual (RFC 8291), aceito por todos os navegadores, inclusive o Safari.
            // A biblioteca usa por padrão o formato antigo (aesgcm), que a Apple não aceita.
            int status = servico.send(notificacao, Encoding.AES128GCM).getStatusLine().getStatusCode();

            if (status >= 200 && status < 300) {
                return Resultado.ENTREGUE;
            }

            if (status == 404 || status == 410) {
                return Resultado.EXPIRADA;
            }

            logger.warn("Serviço de push recusou o envio. Status={}", status);
            return Resultado.FALHOU;

        } catch (Exception erro) {
            logger.warn("Falha ao enviar notificação push. Erro={}", erro.getClass().getSimpleName());
            return Resultado.FALHOU;
        }
    }
}
