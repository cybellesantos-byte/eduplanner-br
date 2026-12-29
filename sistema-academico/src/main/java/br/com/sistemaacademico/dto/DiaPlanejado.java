package br.com.sistemaacademico.dto;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

/** Um dos sete dias da semana, com as atividades dele e as contas já feitas. */
public class DiaPlanejado {

    private static final Locale PT_BR = Locale.of("pt", "BR");

    private final LocalDate dia;
    private final boolean hoje;
    private final List<AtividadePlanejadaResponse> atividades;
    private final List<PrazoDeTarefa> prazos;
    private final List<EventoResponse> eventos;

    public DiaPlanejado(
            LocalDate dia,
            boolean hoje,
            List<AtividadePlanejadaResponse> atividades,
            List<PrazoDeTarefa> prazos,
            List<EventoResponse> eventos
    ) {
        this.dia = dia;
        this.hoje = hoje;
        this.atividades = atividades;
        this.prazos = prazos;
        this.eventos = eventos;
    }

    public LocalDate getDia() {
        return dia;
    }

    public boolean isHoje() {
        return hoje;
    }

    public List<AtividadePlanejadaResponse> getAtividades() {
        return atividades;
    }

    /** As tarefas pendentes cujo PRAZO de entrega é este dia. */
    public List<PrazoDeTarefa> getPrazos() {
        return prazos;
    }

    public int getTotalPrazos() {
        return prazos.size();
    }

    /** Os eventos da Agenda neste dia (provas, seminários...), em ordem de hora. */
    public List<EventoResponse> getEventos() {
        return eventos;
    }

    public int getTotalEventos() {
        return eventos.size();
    }

    public int getTotal() {
        return atividades.size();
    }

    public int getFeitas() {
        return (int) atividades.stream().filter(AtividadePlanejadaResponse::isConcluida).count();
    }

    /** Minutos planejados no dia (só das atividades que informaram duração). */
    public int getMinutos() {
        return atividades.stream()
                .map(AtividadePlanejadaResponse::getDuracaoMin)
                .filter(m -> m != null)
                .mapToInt(Integer::intValue)
                .sum();
    }

    /** "3h", "1h 30min" ou vazio quando não há duração informada. */
    public String getMinutosTexto() {
        return getMinutos() == 0 ? "" : AtividadePlanejadaResponse.textoDeDuracao(getMinutos());
    }

    /**
     * As atividades SEM horário, na ordem em que aparecem. Só elas podem ser reordenadas com as setas:
     * as que têm horário ficam sempre ordenadas pelo relógio.
     */
    public List<AtividadePlanejadaResponse> getSemHorario() {
        return atividades.stream().filter(a -> a.getHoraInicio() == null).toList();
    }

    public boolean podeSubir(Long atividadeId) {
        List<AtividadePlanejadaResponse> grupo = getSemHorario();

        return !grupo.isEmpty() && grupo.size() > 1 && !grupo.get(0).getId().equals(atividadeId)
                && grupo.stream().anyMatch(a -> a.getId().equals(atividadeId));
    }

    public boolean podeDescer(Long atividadeId) {
        List<AtividadePlanejadaResponse> grupo = getSemHorario();

        return grupo.size() > 1 && !grupo.get(grupo.size() - 1).getId().equals(atividadeId)
                && grupo.stream().anyMatch(a -> a.getId().equals(atividadeId));
    }

    /** 0 a 100, para a barrinha. Dia vazio fica em 0. */
    public int getPercentual() {
        return getTotal() == 0 ? 0 : Math.round(100f * getFeitas() / getTotal());
    }

    /** "SEG", "TER"... ("SÁB" com acento). */
    public String getNomeCurto() {
        String nome = dia.getDayOfWeek().getDisplayName(TextStyle.FULL, PT_BR);

        return nome.substring(0, 3).toUpperCase(PT_BR);
    }

    /** "Segunda-feira". */
    public String getNomeCompleto() {
        String nome = dia.getDayOfWeek().getDisplayName(TextStyle.FULL, PT_BR);

        return nome.substring(0, 1).toUpperCase(PT_BR) + nome.substring(1);
    }

    public int getDiaDoMes() {
        return dia.getDayOfMonth();
    }

    /** "16 de novembro". */
    public String getDataTexto() {
        return dia.getDayOfMonth() + " de " + dia.getMonth().getDisplayName(TextStyle.FULL, PT_BR);
    }
}
