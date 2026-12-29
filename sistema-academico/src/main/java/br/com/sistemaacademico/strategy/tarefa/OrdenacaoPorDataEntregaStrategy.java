package br.com.sistemaacademico.strategy.tarefa;

import br.com.sistemaacademico.model.Tarefa;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public class OrdenacaoPorDataEntregaStrategy implements TarefaOrdenacaoStrategy {

    @Override
    public List<Tarefa> ordenar(List<Tarefa> tarefas) {
        return tarefas.stream()
                .sorted(Comparator.comparing(
                        Tarefa::getDataEntrega,
                        Comparator.nullsLast(LocalDate::compareTo)
                ))
                .toList();
    }
}