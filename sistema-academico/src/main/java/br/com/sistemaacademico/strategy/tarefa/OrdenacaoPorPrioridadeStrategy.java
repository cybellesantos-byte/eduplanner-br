package br.com.sistemaacademico.strategy.tarefa;

import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.model.Tarefa;

import java.util.Comparator;
import java.util.List;

public class OrdenacaoPorPrioridadeStrategy implements TarefaOrdenacaoStrategy {

    @Override
    public List<Tarefa> ordenar(List<Tarefa> tarefas) {
        return tarefas.stream()
                .sorted(Comparator.comparingInt(tarefa -> obterPesoPrioridade(tarefa.getPrioridade())))
                .toList();
    }

    private int obterPesoPrioridade(PrioridadeTarefa prioridade) {
        if (prioridade == null) {
            return 4;
        }

        return switch (prioridade) {
            case ALTA -> 1;
            case MEDIA -> 2;
            case BAIXA -> 3;
        };
    }
}