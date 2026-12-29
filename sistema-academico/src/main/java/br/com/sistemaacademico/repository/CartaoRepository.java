package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.dto.Cartao;

import java.util.List;

public interface CartaoRepository {

    /** Os cartões de uma disciplina, do mais antigo para o mais novo. */
    List<Cartao> listar(Long disciplinaId);

    void salvar(Long disciplinaId, String pergunta, String resposta);

    /** Falso se o cartão não existe nessa disciplina. */
    boolean atualizar(Long id, Long disciplinaId, String pergunta, String resposta);

    /** Falso se o cartão não existe nessa disciplina. */
    boolean excluir(Long id, Long disciplinaId);
}
