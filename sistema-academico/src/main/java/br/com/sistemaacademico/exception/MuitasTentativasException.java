package br.com.sistemaacademico.exception;

/**
 * Lançada quando alguém tentou demais (errou a senha, pediu link ou criou contas) e precisa esperar.
 */
public class MuitasTentativasException extends RuntimeException {

    private final long segundosParaTentarDeNovo;

    public MuitasTentativasException(long segundosParaTentarDeNovo) {
        super(montarMensagem(segundosParaTentarDeNovo));
        this.segundosParaTentarDeNovo = segundosParaTentarDeNovo;
    }

    public long getSegundosParaTentarDeNovo() {
        return segundosParaTentarDeNovo;
    }

    private static String montarMensagem(long segundos) {
        long minutos = Math.max(1, (segundos + 59) / 60);

        return "Muitas tentativas. Tente novamente em "
                + minutos + (minutos == 1 ? " minuto." : " minutos.");
    }
}
