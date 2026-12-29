package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.Tarefa;

import java.util.List;
import java.util.Optional;

public interface TarefaRepository {
    Tarefa salvar(Tarefa tarefa);

    Optional<Tarefa> buscarPorId(Long id);

    List<Tarefa> listarPorUsuarioId(Long usuarioId);

    List<Tarefa> listarPorDisciplinaId(Long disciplinaId);

    void atualizar(Tarefa tarefa);

    void excluir(Long id);

    List<Tarefa> proximasTarefas(Long usuarioId);

}
