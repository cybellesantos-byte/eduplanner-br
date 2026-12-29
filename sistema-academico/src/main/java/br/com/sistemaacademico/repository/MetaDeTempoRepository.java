package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.MetaDeTempo;

import java.util.List;
import java.util.Optional;

/** Toda operação leva o usuarioId: o que não é da pessoa é tratado como inexistente. */
public interface MetaDeTempoRepository {

    MetaDeTempo salvar(MetaDeTempo meta);

    boolean atualizar(MetaDeTempo meta);

    boolean excluir(Long id, Long usuarioId);

    Optional<MetaDeTempo> buscarPorId(Long id, Long usuarioId);

    /** A meta geral primeiro, depois as de disciplina (na ordem em que foram criadas). */
    List<MetaDeTempo> listarPorUsuario(Long usuarioId);
}
