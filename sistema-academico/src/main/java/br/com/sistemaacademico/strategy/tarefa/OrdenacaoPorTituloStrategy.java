package br.com.sistemaacademico.strategy.tarefa;

import br.com.sistemaacademico.model.Tarefa;

import java.util.Comparator;
import java.util.List;

public class OrdenacaoPorTituloStrategy implements TarefaOrdenacaoStrategy {

    @Override
    public List<Tarefa> ordenar(List<Tarefa> tarefas) {
        return tarefas.stream()
                .sorted(Comparator.comparing(
                        Tarefa::getTitulo,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)
                ))
                .toList();
    }
}