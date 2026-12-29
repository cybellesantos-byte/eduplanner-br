package br.com.sistemaacademico.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;

/** Uma atividade do Planejamento como o "O que estudar hoje" a mostra: a de hoje, ou uma que ficou para trás. */
public record ItemDoPlano(Long id, String titulo, String disciplina, LocalDate dia, LocalTime horaInicio, Integer duracaoMin,
                          boolean concluida) {

    /** "19:00 · Cálculo I · 1h 30min", só com o que existir. */
    public String detalhe() {
        StringBuilder texto = new StringBuilder();
        juntar(texto, horaInicio == null ? null : horaInicio.format(DateTimeFormatter.ofPattern("HH:mm")));
        juntar(texto, disciplina);
        juntar(texto, duracaoMin == null ? null : AtividadePlanejadaResponse.textoDeDuracao(duracaoMin));
        return texto.toString();
    }

    public String diaTexto() {
        return dia.format(DateTimeFormatter.ofPattern("dd/MM"));
    }

    /** O Planejamento já aberto na semana e no dia desta atividade. */
    public String endereco() {
        return "/planejamento?semana=" + dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) + "&dia=" + dia;
    }

    private static void juntar(StringBuilder texto, String parte) {
        if (parte == null || parte.isBlank()) {
            return;
        }
        if (!texto.isEmpty()) {
            texto.append(" · ");
        }
        texto.append(parte);
    }
}
