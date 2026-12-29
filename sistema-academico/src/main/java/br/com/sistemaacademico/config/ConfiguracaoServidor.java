package br.com.sistemaacademico.config;

public final class ConfiguracaoServidor {

    /** Porta usada quando nenhuma é configurada (desenvolvimento local). */
    public static final int PORTA_PADRAO = 8080;

    private static final int PORTA_MINIMA = 1;
    private static final int PORTA_MAXIMA = 65535;

    private ConfiguracaoServidor() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    /**
     * Descobre em qual porta o sistema deve ligar.
     * Ordem: propriedade da JVM (-DPORT=...), depois variável de ambiente PORT,
     * e por fim a porta padrão.
     */
    public static int lerPorta() {
        String valor = System.getProperty("PORT");

        if (valor == null || valor.isBlank()) {
            valor = System.getenv("PORT");
        }

        return resolverPorta(valor);
    }

    /**
     * Transforma o texto configurado em número de porta.
     * - Vazio ou ausente: usa a porta padrão.
     * - Não é número, ou está fora de 1 a 65535: recusa com mensagem clara.
     */
    static int resolverPorta(String configurada) {

        if (configurada == null || configurada.isBlank()) {
            return PORTA_PADRAO;
        }

        int porta;

        try {
            porta = Integer.parseInt(configurada.trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException(
                    "PORT inválida: \"" + configurada
                            + "\". Informe um número de " + PORTA_MINIMA
                            + " a " + PORTA_MAXIMA + ".",
                    e
            );
        }

        if (porta < PORTA_MINIMA || porta > PORTA_MAXIMA) {
            throw new IllegalStateException(
                    "PORT fora do intervalo: " + porta
                            + ". Use um número de " + PORTA_MINIMA
                            + " a " + PORTA_MAXIMA + "."
            );
        }

        return porta;
    }
}
