package br.com.sistemaacademico.push;

import br.com.sistemaacademico.model.AssinaturaPush;

/** Entrega uma mensagem a um aparelho inscrito. Existe para o serviço poder ser testado sem internet. */
public interface EnviadorPush {

    enum Resultado {
        /** O serviço de push aceitou a mensagem. */
        ENTREGUE,
        /** O aparelho não existe mais (404/410): a inscrição deve ser apagada. */
        EXPIRADA,
        /** Falha passageira ou desconhecida: tenta de novo outro dia, não apaga nada. */
        FALHOU
    }

    Resultado enviar(AssinaturaPush assinatura, String mensagemJson);
}
