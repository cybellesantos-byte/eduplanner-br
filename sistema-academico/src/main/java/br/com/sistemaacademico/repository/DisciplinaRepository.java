package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.model.Disciplina;

import java.util.List;
import java.util.Optional;

public interface DisciplinaRepository {

    Disciplina salvar(Disciplina disciplina);

    Optional<Disciplina> buscarPorId(Long id);

    /** As disciplinas do dia a dia: as de semestres já encerrados ficam de fora (veja o Histórico). */
    List<Disciplina> listarPorUsuarioId(Long usuarioId);

    void atualizar(Disciplina disciplina);

    /**
     * Soma {@code delta} às faltas DENTRO do banco (nunca "lê, soma no Java e grava"), para que dois pedidos
     * ao mesmo tempo não se atropelem. Só vale se o resultado ficar entre 0 e o total de aulas.
     *
     * @return {@code false} se a disciplina não é da pessoa ou se o resultado sairia dessa faixa
     */
    boolean somarFaltas(Long id, Long usuarioId, int delta);

    void excluir(Long id);
}