package br.com.sistemaacademico.security;

import at.favre.lib.crypto.bcrypt.BCrypt;

import java.nio.charset.StandardCharsets;

public final class CodificadorSenha {

    /**
     * Mínimo recomendado pela OWASP para o BCrypt. Com 12, só entrar levava de 7 a 11 segundos no
     * processador do plano grátis (0,1 CPU); com 10, cerca de 1,6 s.
     */
    private static final int COST = 10;

    /** Limite real do BCrypt: só os 72 primeiros bytes da senha entram no hash. */
    private static final int TAMANHO_MAXIMO_EM_BYTES = 72;

    private CodificadorSenha() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada.");
    }

    public static String gerarHash(
            String senha) {

        if (excedeOLimite(senha)) {
            // O validador deve barrar antes. Se chegar aqui, é erro de quem
            // chamou, e não algo para esconder: truncar em silêncio faria uma
            // senha longa valer só pelos 72 primeiros bytes.
            throw new IllegalArgumentException(
                    "Senha maior que " + TAMANHO_MAXIMO_EM_BYTES + " bytes.");
        }

        return BCrypt.withDefaults()
                .hashToString(
                        COST, senha.toCharArray());
    }

    /**
     * Confere uma senha contra um hash. Senha grande demais nunca confere (e
     * nem chega ao BCrypt), em vez de causar um erro.
     */
    public static boolean verificar(
            String senha,
            String hash) {

        if (excedeOLimite(senha)) {
            return false;
        }

        return BCrypt.verifyer()
                .verify(
                        senha.toCharArray(),
                        hash).verified;
    }

    /** Hash feito com outro custo: vale a pena refazer no próximo login, quando a senha está em mãos. */
    public static boolean precisaAtualizar(String hash) {
        return !hash.startsWith("$2a$" + COST + "$");
    }

    private static boolean excedeOLimite(String senha) {
        return senha.getBytes(StandardCharsets.UTF_8).length
                > TAMANHO_MAXIMO_EM_BYTES;
    }
}
