package br.com.sistemaacademico.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Gera e protege os tokens do link de recuperação de senha.
 *
 * O token é como uma chave de uso único: 32 bytes aleatórios (256 bits),
 * impossíveis de adivinhar. No banco guardamos só o hash dele (SHA-256), então
 * quem ler a tabela não consegue montar um link válido.
 *
 * Por que SHA-256 e não BCrypt, como nas senhas? Senhas escolhidas por pessoas
 * são fracas e precisam de um hash lento. Aqui o token já é aleatório e forte,
 * e um hash rápido basta.
 */
public final class GeradorTokenRecuperacao {

    private static final int TAMANHO_EM_BYTES = 32;

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private GeradorTokenRecuperacao() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    /** Token em texto, seguro para ir em um link (sem + / =). */
    public static String gerar() {
        byte[] bytes = new byte[TAMANHO_EM_BYTES];
        ALEATORIO.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    /** Hash em hexadecimal (64 caracteres), é o que vai para o banco. */
    public static String hash(String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException(
                    "Token é obrigatório."
            );
        }

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] resultado = digest.digest(
                    token.trim().getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(resultado);

        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(
                    "SHA-256 não disponível nesta JVM.",
                    e
            );
        }
    }
}
