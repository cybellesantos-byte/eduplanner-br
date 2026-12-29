package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.Anotacao;

import java.util.List;
import java.util.Optional;

public interface AnotacaoRepository {

    Anotacao salvar(Anotacao anotacao);

    Optional<Anotacao> buscarPorId(Long id);

    List<Anotacao> listarPorUsuarioId(Long usuarioId);

    List<Anotacao> listarPorDisciplinaId(Long disciplinaId);

    void atualizar(Anotacao anotacao);

    void excluir(Long id);
}
