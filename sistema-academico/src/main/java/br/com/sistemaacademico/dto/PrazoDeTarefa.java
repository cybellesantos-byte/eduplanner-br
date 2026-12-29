package br.com.sistemaacademico.dto;

import java.time.LocalDate;

/**
 * O prazo de uma tarefa, como aparece no dia da entrega, na semana do Planejamento.
 *
 * @param prioridade    o nome da prioridade: "ALTA", "MEDIA" ou "BAIXA"
 * @param atrasada      o prazo já passou e a tarefa continua pendente
 * @param planejadaPara o próximo dia em que há uma atividade pendente planejada para esta tarefa (nulo se nenhum)
 */
public record PrazoDeTarefa(
        Long tarefaId,
        String titulo,
        String prioridade,
        Long disciplinaId,
        String disciplinaNome,
        boolean atrasada,
        LocalDate planejadaPara
) {

    /** Já existe uma atividade pendente no Planejamento para esta tarefa. */
    public boolean jaPlanejada() {
        return planejadaPara != null;
    }

    /** "18/11". */
    public String planejadaParaTexto() {
        return planejadaPara == null
                ? ""
                : String.format("%02d/%02d", planejadaPara.getDayOfMonth(), planejadaPara.getMonthValue());
    }

    public String prioridadeTexto() {
        return switch (prioridade == null ? "" : prioridade) {
            case "ALTA" -> "Alta";
            case "BAIXA" -> "Baixa";
            default -> "Média";
        };
    }

    /** A cor do selo (as classes que a tela já usa): vermelho para alta, verde para baixa, neutro para média. */
    public String prioridadeClasse() {
        return switch (prioridade == null ? "" : prioridade) {
            case "ALTA" -> "red";
            case "BAIXA" -> "green";
            default -> "";
        };
    }

    /** A mesma disciplina tem sempre a mesma cor (a regra do Planejamento). */
    public int cor() {
        return disciplinaId == null ? 0 : (int) (disciplinaId % AtividadePlanejadaResponse.CORES);
    }
}
