package br.com.sistemaacademico.strategy.tarefa;

import br.com.sistemaacademico.model.Tarefa;

import java.util.List;

public interface TarefaOrdenacaoStrategy {

    List<Tarefa> ordenar(List<Tarefa> tarefas);
}