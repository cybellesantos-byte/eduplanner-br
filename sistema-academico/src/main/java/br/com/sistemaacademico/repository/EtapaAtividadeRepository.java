package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.EtapaAtividade;

import java.util.List;
import java.util.Optional;

/** Acesso às etapas das atividades planejadas. Toda consulta leva o dono: etapa de outra pessoa não existe. */
public interface EtapaAtividadeRepository {

    EtapaAtividade salvar(EtapaAtividade etapa);

    Optional<EtapaAtividade> buscarPorId(Long id, Long usuarioId);

    /** As etapas de várias atividades de uma vez, na ordem de cada atividade. */
    List<EtapaAtividade> listarPorAtividades(Long usuarioId, List<Long> atividadeIds);

    int contarDaAtividade(Long atividadeId, Long usuarioId);

    boolean marcarConcluida(Long id, Long usuarioId, boolean concluida);

    boolean excluir(Long id, Long usuarioId);
}
