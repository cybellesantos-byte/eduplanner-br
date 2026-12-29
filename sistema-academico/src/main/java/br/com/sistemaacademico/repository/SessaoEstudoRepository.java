package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.SessaoEstudo;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Acesso às sessões do cronômetro. Toda consulta leva o dono: sessão de outra pessoa não existe. */
public interface SessaoEstudoRepository {

    /** Grava a sessão nova. O banco recusa uma segunda sessão em andamento da mesma pessoa. */
    SessaoEstudo salvar(SessaoEstudo sessao);

    /** A sessão em andamento (rodando ou pausada) da pessoa, se houver. */
    Optional<SessaoEstudo> buscarEmAndamento(Long usuarioId);

    Optional<SessaoEstudo> buscarPorId(Long id, Long usuarioId);

    /**
     * Pausa: soma o trecho que estava rodando e para o relógio. Só age se a sessão estiver rodando,
     * então um clique duplo não soma duas vezes. Devolve se mudou alguma coisa.
     */
    boolean pausar(Long id, Long usuarioId, Instant agora);

    /** Retoma: liga o relógio. Só age se a sessão estiver pausada. Devolve se mudou alguma coisa. */
    boolean retomar(Long id, Long usuarioId, Instant agora);

    /** Encerra a sessão em andamento, gravando o tempo corrido e o tempo estudado. */
    boolean finalizar(Long id, Long usuarioId, Instant finalizadaEm, long decorridoSeg, long estudadoSeg);

    boolean excluir(Long id, Long usuarioId);

    /** Acerta o tempo e a disciplina de uma sessão já encerrada da própria pessoa. */
    boolean corrigir(Long id, Long usuarioId, int estudadoSeg, Long disciplinaId);

    /**
     * Quanto a pessoa já estudou (em segundos) em cada uma das atividades dadas, somando só as sessões
     * ENCERRADAS. Atividade sem sessão encerrada não aparece no mapa.
     */
    Map<Long, Long> somarEstudadoPorAtividade(Long usuarioId, Collection<Long> atividadeIds);

    /** As sessões ENCERRADAS que começaram entre os dois instantes (início incluído, fim excluído), da mais antiga à mais nova. */
    List<SessaoEstudo> listarEncerradas(Long usuarioId, Instant inicio, Instant fim);
}
