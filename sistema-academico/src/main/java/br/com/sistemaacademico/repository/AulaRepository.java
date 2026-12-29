package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.dto.Aula;

import java.time.LocalTime;
import java.util.List;

public interface AulaRepository {

    /** Só as aulas das disciplinas desta pessoa, ordenadas por dia e horário. */
    List<Aula> listar(Long usuarioId);

    void salvar(Long disciplinaId, int diaSemana, LocalTime inicio, LocalTime fim, String sala);

    /** Falso se a aula não existe ou é de outra pessoa. */
    boolean atualizar(Long id, Long usuarioId, Long disciplinaId, int diaSemana, LocalTime inicio, LocalTime fim,
                      String sala);

    /** Falso se a aula não existe ou é de outra pessoa. */
    boolean excluir(Long id, Long usuarioId);
}
