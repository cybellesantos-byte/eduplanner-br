package br.com.sistemaacademico.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Uma atividade como a tela a mostra (com o nome da disciplina já resolvido). */
public class AtividadePlanejadaResponse {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    /** Quantas cores diferentes as etiquetas de disciplina têm (a tela tem .cor-0 até .cor-5). */
    public static final int CORES = 6;

    private final Long id;
    private final String titulo;
    private final LocalDate dia;
    private final LocalTime horaInicio;
    private final Integer duracaoMin;
    private final boolean concluida;
    private final Long disciplinaId;
    private final String disciplinaNome;
    private final List<EtapaResponse> etapas;
    private final long estudadoSeg;
    private final Long tarefaId;
    private final String tarefaPrazoTexto;

    public AtividadePlanejadaResponse(
            Long id,
            String titulo,
            LocalDate dia,
            LocalTime horaInicio,
            Integer duracaoMin,
            boolean concluida,
            Long disciplinaId,
            String disciplinaNome,
            List<EtapaResponse> etapas,
            long estudadoSeg,
            Long tarefaId,
            String tarefaPrazoTexto
    ) {
        this.id = id;
        this.titulo = titulo;
        this.dia = dia;
        this.horaInicio = horaInicio;
        this.duracaoMin = duracaoMin;
        this.concluida = concluida;
        this.disciplinaId = disciplinaId;
        this.disciplinaNome = disciplinaNome;
        this.etapas = etapas == null ? List.of() : List.copyOf(etapas);
        this.estudadoSeg = estudadoSeg;
        this.tarefaId = tarefaId;
        this.tarefaPrazoTexto = tarefaPrazoTexto;
    }

    public Long getId() {
        return id;
    }

    public String getTitulo() {
        return titulo;
    }

    public LocalDate getDia() {
        return dia;
    }

    public LocalTime getHoraInicio() {
        return horaInicio;
    }

    public Integer getDuracaoMin() {
        return duracaoMin;
    }

    public boolean isConcluida() {
        return concluida;
    }

    public Long getDisciplinaId() {
        return disciplinaId;
    }

    public String getDisciplinaNome() {
        return disciplinaNome;
    }

    /** A atividade nasceu de uma tarefa ("Planejar")? */
    public boolean isDaTarefa() {
        return tarefaId != null;
    }

    public Long getTarefaId() {
        return tarefaId;
    }

    /** "entrega 20/11" (ou "tarefa concluída"), para quem veio de uma tarefa; senão, nulo. */
    public String getTarefaPrazoTexto() {
        return tarefaPrazoTexto;
    }

    /** Quanto já foi estudado nesta atividade, somando as sessões do cronômetro ligadas a ela. */
    public long getEstudadoSeg() {
        return estudadoSeg;
    }

    /** "estudou 25min", ou nulo quando ainda não há nem 1 minuto de estudo. */
    public String getEstudadoTexto() {
        long minutos = estudadoSeg / 60;

        return minutos <= 0 ? null : "estudou " + textoDeDuracao((int) minutos);
    }

    public List<EtapaResponse> getEtapas() {
        return etapas;
    }

    public int getEtapasTotal() {
        return etapas.size();
    }

    public int getEtapasFeitas() {
        return (int) etapas.stream().filter(EtapaResponse::concluida).count();
    }

    /** "2 de 3 etapas", "1 etapa" ou "Etapas" (quando ainda não há nenhuma). */
    public String getEtapasTexto() {
        if (etapas.isEmpty()) {
            return "Etapas";
        }

        return getEtapasFeitas() + " de " + etapas.size() + (etapas.size() == 1 ? " etapa" : " etapas");
    }

    /** A mesma disciplina tem sempre a mesma cor. */
    public int getCor() {
        return disciplinaId == null ? 0 : (int) (disciplinaId % CORES);
    }

    /** "14:00 · 1h 30min", "14:00", "45min" ou nada, conforme o que foi informado. */
    public String getDetalhe() {
        String hora = horaInicio == null ? null : horaInicio.format(HORA);
        String duracao = duracaoMin == null ? null : textoDeDuracao(duracaoMin);

        if (hora != null && duracao != null) {
            return hora + " · " + duracao;
        }

        return hora != null ? hora : duracao;
    }

    /** O horário no formato do campo de hora do HTML (HH:mm), ou vazio. */
    public String getHoraTexto() {
        return horaInicio == null ? "" : horaInicio.format(HORA);
    }

    /**
     * A versão curta, para caber embaixo de uma coluna de gráfico: 25 -> "25min", 60 -> "1h", 70 -> "1h10",
     * 95 -> "1h35". Zero ou menos vira um traço.
     */
    public static String textoCompacto(long minutos) {
        if (minutos <= 0) {
            return "—";
        }

        long horas = minutos / 60;
        long resto = minutos % 60;

        if (horas == 0) {
            return resto + "min";
        }

        return resto == 0 ? horas + "h" : horas + "h" + String.format("%02d", resto);
    }

    /** 45 -> "45min", 60 -> "1h", 90 -> "1h 30min". */
    public static String textoDeDuracao(int minutos) {
        int horas = minutos / 60;
        int resto = minutos % 60;

        if (horas == 0) {
            return resto + "min";
        }

        return resto == 0 ? horas + "h" : horas + "h " + resto + "min";
    }
}
