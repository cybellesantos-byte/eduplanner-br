package br.com.sistemaacademico.push;

import br.com.sistemaacademico.model.AssinaturaPush;

/** Usado quando as chaves VAPID não foram configuradas: nada é enviado. */
public class EnviadorPushIndisponivel implements EnviadorPush {

    @Override
    public Resultado enviar(AssinaturaPush assinatura, String mensagemJson) {
        return Resultado.FALHOU;
    }
}
