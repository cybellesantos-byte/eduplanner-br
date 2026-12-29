package br.com.sistemaacademico.dto;

/**
 * Os números das tarefas para a tela Progresso. As metas agora são de TEMPO e vêm do Cronômetro
 * (MetaDeTempoService), e as disciplinas vêm do DisciplinaService.
 */
public record ResumoProgresso(
        int progressoGeral,
        long tarefasConcluidas,
        long tarefasPendentes
) {
}
