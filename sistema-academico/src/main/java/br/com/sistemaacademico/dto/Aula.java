package br.com.sistemaacademico.dto;

import java.time.LocalTime;

/**
 * Uma aula da grade: um dia, um horário e (se quiser) uma sala. {@code conflito} indica que outra aula do
 * mesmo dia ocupa parte do mesmo horário (só acontece com aulas cadastradas antes de a grade passar a recusar isso).
 */
public record Aula(
        Long id,
        Long disciplinaId,
        String disciplina,
        String professor,
        Integer cor,
        int diaSemana,
        LocalTime inicio,
        LocalTime fim,
        String sala,
        boolean conflito
) {

    public String horario() {
        return inicio + "–" + fim;
    }

    /** Classe da cor da disciplina, a mesma das outras telas. */
    public String classeDaCor() {
        return "cor-" + Math.floorMod(cor != null ? cor : disciplinaId.intValue(), 6);
    }

    public boolean bateCom(Aula outra) {
        return !id.equals(outra.id)
                && diaSemana == outra.diaSemana
                && inicio.isBefore(outra.fim)
                && fim.isAfter(outra.inicio);
    }

    public Aula comConflito(boolean valor) {
        return new Aula(id, disciplinaId, disciplina, professor, cor, diaSemana, inicio, fim, sala, valor);
    }
}
