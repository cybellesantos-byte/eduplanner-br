package br.com.sistemaacademico.push;

import java.math.BigInteger;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.util.Base64;

/**
 * Gera o par de chaves VAPID (curva P-256) que identifica este servidor perante os serviços
 * de push. Rode UMA vez e guarde as duas linhas no seu .env:
 *
 *   java -cp target/app.jar br.com.sistemaacademico.push.GeradorDeChavesVapid
 *
 * Formato exigido pelo padrão: chave pública = 65 bytes (0x04 + X + Y), chave privada = 32 bytes,
 * ambas em Base64 "url-safe" sem preenchimento.
 */
public final class GeradorDeChavesVapid {

    private GeradorDeChavesVapid() {
    }

    public static void main(String[] args) throws Exception {
        String[] chaves = gerar();

        System.out.println("VAPID_PUBLIC_KEY=" + chaves[0]);
        System.out.println("VAPID_PRIVATE_KEY=" + chaves[1]);
        System.out.println();
        System.out.println("Guarde as duas linhas no .env. A chave privada é SEGREDO: não envie ao Git.");
    }

    /** @return {chavePublica, chavePrivada} em Base64 url-safe */
    public static String[] gerar() throws Exception {
        KeyPairGenerator gerador = KeyPairGenerator.getInstance("EC");
        gerador.initialize(new ECGenParameterSpec("secp256r1"));

        KeyPair par = gerador.generateKeyPair();
        ECPublicKey publica = (ECPublicKey) par.getPublic();
        ECPrivateKey privada = (ECPrivateKey) par.getPrivate();

        byte[] pontoPublico = new byte[65];
        pontoPublico[0] = 0x04;
        System.arraycopy(para32Bytes(publica.getW().getAffineX()), 0, pontoPublico, 1, 32);
        System.arraycopy(para32Bytes(publica.getW().getAffineY()), 0, pontoPublico, 33, 32);

        Base64.Encoder base64 = Base64.getUrlEncoder().withoutPadding();

        return new String[]{
                base64.encodeToString(pontoPublico),
                base64.encodeToString(para32Bytes(privada.getS()))
        };
    }

    /** Número grande -> exatamente 32 bytes (com zeros à esquerda, sem o byte de sinal). */
    static byte[] para32Bytes(BigInteger numero) {
        byte[] bruto = numero.toByteArray();
        byte[] resultado = new byte[32];

        if (bruto.length > 32) {
            System.arraycopy(bruto, bruto.length - 32, resultado, 0, 32);
        } else {
            System.arraycopy(bruto, 0, resultado, 32 - bruto.length, bruto.length);
        }

        return resultado;
    }
}
