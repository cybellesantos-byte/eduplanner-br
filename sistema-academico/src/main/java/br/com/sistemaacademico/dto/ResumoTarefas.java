package br.com.sistemaacademico.dto;

import java.util.List;

/**
 * Números das tarefas de um usuário, calculados de uma vez só: as próximas a
 * vencer, quantas estão por fazer e quantas já foram concluídas.
 */
public record ResumoTarefas(
        List<TarefaResponse> proximas,
        long pendentes,
        long concluidas
) {
}