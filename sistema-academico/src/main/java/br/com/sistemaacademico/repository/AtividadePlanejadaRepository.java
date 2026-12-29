package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.AtividadePlanejada;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Toda consulta e alteração leva o usuarioId: ninguém alcança a atividade de outra pessoa. */
public interface AtividadePlanejadaRepository {

    /** Guarda no fim da lista do dia e devolve a atividade com o id. */
    AtividadePlanejada salvar(AtividadePlanejada atividade);

    /** Troca título, dia, disciplina, horário e duração. Devolve false se não for desta pessoa. */
    boolean atualizar(AtividadePlanejada atividade);

    Optional<AtividadePlanejada> buscarPorId(Long id, Long usuarioId);

    /** De {@code inicio} a {@code fim}, inclusive. Em ordem: dia, horário (sem horário por último), posição, id. */
    List<AtividadePlanejada> listarPorPeriodo(Long usuarioId, LocalDate inicio, LocalDate fim);

    boolean excluir(Long id, Long usuarioId);

    /** A pessoa já planejou alguma atividade, em qualquer dia? */
    boolean existeAlguma(Long usuarioId);

    boolean marcarConcluida(Long id, Long usuarioId, boolean concluida);

    /**
     * Grava a ordem: a primeira atividade da lista fica com 0, a segunda com 1, e assim por diante.
     * Só mexe nas atividades da pessoa; ids de outra pessoa são ignorados.
     */
    void definirOrdem(Long usuarioId, java.util.List<Long> idsNaNovaOrdem);

    /**
     * Para cada tarefa dada, o próximo dia (o mais cedo) em que há uma atividade PENDENTE planejada para ela.
     * Tarefa sem atividade pendente não aparece no mapa.
     */
    java.util.Map<Long, LocalDate> proximoDiaPorTarefa(Long usuarioId, java.util.Collection<Long> tarefaIds);
}
