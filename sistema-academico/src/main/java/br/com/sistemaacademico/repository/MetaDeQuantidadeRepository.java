package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.MetaDeQuantidade;

import java.util.List;
import java.util.Optional;

/** Toda operação leva o usuarioId: o que não é da pessoa é tratado como inexistente. */
public interface MetaDeQuantidadeRepository {

    int TETO_DO_FEITO = 10_000_000;

    MetaDeQuantidade salvar(MetaDeQuantidade meta);

    /** Muda título, unidade, alvo, prazo e disciplina. O quanto já foi feito não muda aqui. */
    boolean atualizar(MetaDeQuantidade meta);

    /**
     * Soma (ou subtrai, se negativo) ao feito numa só instrução do banco (dois cliques seguidos não se perdem),
     * sem ficar abaixo de 0 nem passar de {@link #TETO_DO_FEITO}. Devolve a meta já atualizada.
     */
    Optional<MetaDeQuantidade> somar(Long id, Long usuarioId, int delta);

    boolean excluir(Long id, Long usuarioId);

    Optional<MetaDeQuantidade> buscarPorId(Long id, Long usuarioId);

    /** Mais antigas primeiro. */
    List<MetaDeQuantidade> listarPorUsuario(Long usuarioId);
}
