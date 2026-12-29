package br.com.sistemaacademico.dto;

import br.com.sistemaacademico.model.Evento;

import java.time.LocalDateTime;

public class EventoResponse {

    private Long id;

    private String titulo;
    private String descricao;
    private String categoria;

    private LocalDateTime dataEvento;
    private Long disciplinaId;

    public EventoResponse() {
    }

    public EventoResponse(
            Long id,
            String titulo,
            String descricao,
            String categoria,
            LocalDateTime dataEvento
    ) {
        this.id = id;
        this.titulo = titulo;
        this.descricao = descricao;
        this.categoria = categoria;
        this.dataEvento = dataEvento;
    }

    public static EventoResponse fromEntity(
            Evento evento
    ) {
        EventoResponse resposta = new EventoResponse(
                evento.getId(),
                evento.getTitulo(),
                evento.getDescricao(),
                evento.getCategoria(),
                evento.getDataEvento()
        );
        resposta.disciplinaId = evento.getDisciplinaId();
        return resposta;
    }

    public Long getDisciplinaId() {
        return disciplinaId;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getCategoria() {
        return categoria;
    }

    public LocalDateTime getDataEvento() {
        return dataEvento;
    }

    // Para as telas (sem "get" de propósito: não entram no JSON da API).

    /** "14:30". */
    public String horaTexto() {
        return dataEvento == null ? "" : String.format("%02d:%02d", dataEvento.getHour(), dataEvento.getMinute());
    }

    /** O valor que o campo datetime-local entende: "2026-11-18T14:30". */
    public String dataEventoCampo() {
        return dataEvento == null ? "" : dataEvento.toLocalDate() + "T" + horaTexto();
    }

    /** "SEMINARIO" vira "Seminário". */
    public String categoriaTexto() {
        if (categoria == null) {
            return "";
        }

        return switch (categoria) {
            case "PROVA" -> "Prova";
            case "TRABALHO" -> "Trabalho";
            case "SEMINARIO" -> "Seminário";
            case "ENTREGA" -> "Entrega";
            case "LEMBRETE" -> "Lembrete";
            default -> "Outro";
        };
    }

    /** A semana e o dia do evento no Planejamento (é lá que os eventos aparecem). */
    public String enderecoNoPlanejamento() {
        if (dataEvento == null) {
            return "/planejamento";
        }

        java.time.LocalDate dia = dataEvento.toLocalDate();
        java.time.LocalDate segunda = dia.with(
                java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));

        return "/planejamento?semana=" + segunda + "&dia=" + dia;
    }
}
