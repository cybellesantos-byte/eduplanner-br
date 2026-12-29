package br.com.sistemaacademico.dto;

import java.time.LocalDate;
import java.time.LocalTime;

/** O que a pessoa informa ao criar ou editar uma atividade. Só título e dia são obrigatórios. */
public class AtividadePlanejadaRequest {

    private final String titulo;
    private final LocalDate dia;
    private final Long disciplinaId;
    private final LocalTime horaInicio;
    private final Integer duracaoMin;
    private final Long tarefaId;

    public AtividadePlanejadaRequest(
            String titulo,
            LocalDate dia,
            Long disciplinaId,
            LocalTime horaInicio,
            Integer duracaoMin
    ) {
        this(titulo, dia, disciplinaId, horaInicio, duracaoMin, null);
    }

    /** Com {@code tarefaId}, a atividade nasce ligada a uma tarefa ("Planejar" na tarefa ou no prazo). */
    public AtividadePlanejadaRequest(
            String titulo,
            LocalDate dia,
            Long disciplinaId,
            LocalTime horaInicio,
            Integer duracaoMin,
            Long tarefaId
    ) {
        this.titulo = titulo;
        this.dia = dia;
        this.disciplinaId = disciplinaId;
        this.horaInicio = horaInicio;
        this.duracaoMin = duracaoMin;
        this.tarefaId = tarefaId;
    }

    public String getTitulo() {
        return titulo;
    }

    public LocalDate getDia() {
        return dia;
    }

    public Long getDisciplinaId() {
        return disciplinaId;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public Integer getDuracaoMin() {
        return duracaoMin;
    }

    public Long getTarefaId() {
        return tarefaId;
    }
}
