package br.com.sistemaacademico.dto;

/**
 * Quantos itens uma lista mostra de início ("mostrar mais" soma outro passo). Sem isto, uma conta cheia
 * (1000 tarefas, 1000 anotações) gerava páginas de vários MB, pesadas demais no celular.
 */
public final class LimiteDeLista {

    public static final int PASSO = 50;

    /** Acima do limite por conta de qualquer lista: "mostrar mais" nunca passa disto. */
    static final int MAXIMO = 5000;

    private LimiteDeLista() {
    }

    /** O pedido ("?limite=100"): vazio, errado ou fora da faixa volta para o passo inicial. */
    public static int ler(String pedido) {
        if (pedido == null) {
            return PASSO;
        }

        try {
            int valor = Integer.parseInt(pedido.strip());
            return Math.min(Math.max(valor, PASSO), MAXIMO);
        } catch (NumberFormatException erro) {
            // número grande demais para caber num inteiro: vale o máximo; qualquer outra coisa, o passo inicial
            return pedido.strip().matches("\\d+") ? MAXIMO : PASSO;
        }
    }
}
