package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.Evento;

import java.util.List;
import java.util.Optional;

public interface EventoRepository {

    Evento salvar(Evento evento);

    Evento atualizar(Evento evento);

    void excluir(Long id);

    Optional<Evento> buscarPorId(Long id);

    List<Evento> listarTodos();

    List<Evento> listarPorUsuario(Long usuarioId);

    List<Evento> eventosDaSemana(Long usuarioId);
}