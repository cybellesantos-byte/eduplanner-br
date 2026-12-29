package br.com.sistemaacademico.dto;

/**
 * O que aconteceu ao encerrar o cronômetro. Sessão com menos de 1 minuto de estudo não é guardada
 * (evita sujar o histórico com um clique sem querer).
 *
 * @param atividadeTitulo    o título da atividade ligada à sessão (nulo se não havia)
 * @param atividadeConcluida a pessoa pediu para concluir a atividade e ela foi marcada como feita
 */
public record ResultadoDoEncerramento(
        boolean guardada,
        long estudadoSeg,
        String atividadeTitulo,
        boolean atividadeConcluida
) {

    public ResultadoDoEncerramento(boolean guardada, long estudadoSeg) {
        this(guardada, estudadoSeg, null, false);
    }

    public String getMensagem() {
        StringBuilder texto = new StringBuilder();

        if (!guardada) {
            texto.append("Menos de 1 minuto de estudo: a sessão não foi guardada.");
        } else {
            texto.append("Sessão guardada: ")
                    .append(AtividadePlanejadaResponse.textoDeDuracao((int) (estudadoSeg / 60)))
                    .append(" de estudo.");
        }

        if (atividadeConcluida) {
            texto.append(" Atividade \"").append(atividadeTitulo).append("\" concluída.");
        } else if (atividadeTitulo != null) {
            texto.append(" Atividade \"").append(atividadeTitulo).append("\" continua pendente.");
        }

        return texto.toString();
    }
}
