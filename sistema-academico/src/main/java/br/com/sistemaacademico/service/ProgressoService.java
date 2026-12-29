package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.ResumoProgresso;
import br.com.sistemaacademico.dto.ResumoTarefas;
import br.com.sistemaacademico.exception.ValidationException;

public class ProgressoService {

    private final TarefaService tarefaService;

    public ProgressoService(
            TarefaService tarefaService
    ) {
        this.tarefaService = tarefaService;
    }

    /**
     * O progresso geral é o percentual de tarefas concluídas (sem tarefas, 0%). As metas não entram na conta:
     * agora são metas de TEMPO por semana e têm a própria seção, medida pelo Cronômetro.
     * As tarefas são lidas uma única vez.
     */
    public ResumoProgresso obterResumo(
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        ResumoTarefas tarefas =
                tarefaService.resumo(usuarioId);

        long total =
                tarefas.concluidas() + tarefas.pendentes();

        int progressoGeral =
                total == 0
                        ? 0
                        : (int) ((tarefas.concluidas() * 100) / total);

        return new ResumoProgresso(
                progressoGeral,
                tarefas.concluidas(),
                tarefas.pendentes()
        );
    }

    public int obterProgressoGeral(
            Long usuarioId
    ) {
        return obterResumo(usuarioId).progressoGeral();
    }

    private void validarUsuarioId(
            Long usuarioId
    ) {
        if (usuarioId == null
                || usuarioId <= 0) {

            throw new ValidationException(
                    "Usuário autenticado é obrigatório."
            );
        }
    }
}
