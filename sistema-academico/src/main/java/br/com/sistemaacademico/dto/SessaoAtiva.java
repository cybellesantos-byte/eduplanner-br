package br.com.sistemaacademico.dto;

import br.com.sistemaacademico.service.RelogioDeEstudo;

/**
 * O cronômetro em andamento, com todas as contas já feitas pelo servidor (a tela só mostra).
 *
 * @param relogioSeg o número grande da tela: no Livre, o tempo corrido; na Regressiva, o que falta;
 *                   no Pomodoro, o que falta da fase de agora
 * @param fase       "FOCO" ou "PAUSA" (só no Pomodoro; nos outros modos, nulo)
 * @param ciclo      número do ciclo do Pomodoro (começa em 1; nos outros modos, 0)
 * @param estudadoSeg quanto já conta como estudo nesta sessão
 */
public record SessaoAtiva(
        Long id,
        String modo,
        String modoNome,
        String disciplinaNome,
        Long atividadeId,
        String atividadeTitulo,
        boolean rodando,
        long decorridoSeg,
        Integer alvoMin,
        Integer focoMin,
        Integer pausaMin,
        Integer pausaLongaMin,
        String fase,
        long ciclo,
        long relogioSeg,
        long estudadoSeg
) {

    /** Livre conta para cima; Regressiva e Pomodoro contam para baixo. */
    public boolean contaParaBaixo() {
        return !"LIVRE".equals(modo);
    }

    /** A sessão foi começada a partir de uma atividade do Planejamento (e ela ainda existe)? */
    public boolean ligadaAUmaAtividade() {
        return atividadeId != null && atividadeTitulo != null;
    }

    public boolean pomodoro() {
        return "POMODORO".equals(modo);
    }

    /** O número grande, como texto ("24:59" ou "1:05:07"). */
    public String getRelogioTexto() {
        return RelogioDeEstudo.texto(relogioSeg);
    }

    /** "Foco" ou "Pausa"; vazio fora do Pomodoro. */
    public String getFaseRotulo() {
        if (fase == null) {
            return "";
        }

        if ("FOCO".equals(fase)) {
            return "Foco";
        }

        boolean longa = pausaLongaMin != null && ciclo % RelogioDeEstudo.CICLOS_ATE_A_PAUSA_LONGA == 0;

        return longa ? "Pausa longa" : "Pausa";
    }

    public boolean emPausaDoPomodoro() {
        return "PAUSA".equals(fase);
    }

    /** "Estudado nesta sessão": o tempo que conta, em minutos redondos para baixo. */
    public String getEstudadoTexto() {
        return AtividadePlanejadaResponse.textoDeDuracao((int) (estudadoSeg / 60));
    }

    /** Frase curta sobre a configuração: "25 min de foco e 5 de pausa", "regressiva de 30 min" ou vazio. */
    public String getConfiguracaoTexto() {
        if (pomodoro()) {
            String longa = pausaLongaMin == null ? ""
                    : " (" + pausaLongaMin + " a cada " + RelogioDeEstudo.CICLOS_ATE_A_PAUSA_LONGA + " ciclos)";

            return focoMin + " min de foco e " + pausaMin + " de pausa" + longa;
        }

        if (alvoMin != null) {
            return "regressiva de " + alvoMin + " min";
        }

        return "";
    }
}
