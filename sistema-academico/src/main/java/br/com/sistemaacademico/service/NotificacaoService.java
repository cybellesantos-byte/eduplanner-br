package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.dto.Notificacao;
import br.com.sistemaacademico.dto.PreferenciasNotificacao;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.enums.StatusTarefa;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Decide o que merece aviso no sino, só com o que a pessoa ligou em Configurações:
 *
 *  - lembretes de tarefas: tarefas atrasadas e as que vencem nos próximos 3 dias
 *    (as concluídas nunca avisam);
 *  - eventos da agenda: os de hoje e os de amanhã;
 *  - resumo da semana: um aviso com quantas tarefas e eventos há até o domingo.
 *
 * "Hoje" segue o APP_TIMEZONE (classe Agora), como o resto do sistema.
 */
public class NotificacaoService {

    public static final int DIAS_DE_ANTECEDENCIA = 3;

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final TarefaService tarefaService;
    private final EventoService eventoService;
    private final UsuarioService usuarioService;

    public NotificacaoService(
            TarefaService tarefaService,
            EventoService eventoService,
            UsuarioService usuarioService
    ) {
        this.tarefaService = tarefaService;
        this.eventoService = eventoService;
        this.usuarioService = usuarioService;
    }

    public List<Notificacao> listar(Long usuarioId) {
        PreferenciasNotificacao preferencias = usuarioService.preferenciasDeNotificacao(usuarioId);
        List<Notificacao> avisos = new ArrayList<>();

        if (!preferencias.algumLigado()) {
            return avisos;
        }

        LocalDate hoje = Agora.hoje();
        List<TarefaResponse> tarefas = tarefaService.listarPorUsuario(usuarioId);
        List<EventoResponse> eventos = eventoService.listarPorUsuario(usuarioId);

        if (preferencias.isTarefas()) {
            avisos.addAll(lembretesDeTarefas(tarefas, hoje));
        }

        if (preferencias.isEventos()) {
            avisos.addAll(avisosDeEventos(eventos, hoje));
        }

        if (preferencias.isResumo()) {
            avisos.add(resumoDaSemana(tarefas, eventos, hoje));
        }

        return avisos;
    }

    private List<Notificacao> lembretesDeTarefas(List<TarefaResponse> tarefas, LocalDate hoje) {
        return tarefas.stream()
                .filter(t -> t.getStatus() != StatusTarefa.CONCLUIDA && t.getDataEntrega() != null)
                .filter(t -> !t.getDataEntrega().isAfter(hoje.plusDays(DIAS_DE_ANTECEDENCIA)))
                .sorted(Comparator.comparing(TarefaResponse::getDataEntrega))
                .map(t -> {
                    long dias = ChronoUnit.DAYS.between(hoje, t.getDataEntrega());

                    if (dias < 0) {
                        return new Notificacao("tarefa", "erro", "Tarefa atrasada: " + t.getTitulo(),
                                "Venceu em " + t.getDataEntrega().format(DIA_MES), "/tarefas");
                    }

                    String quando = dias == 0 ? "Vence hoje"
                            : dias == 1 ? "Vence amanhã"
                            : "Vence em " + dias + " dias (" + t.getDataEntrega().format(DIA_MES) + ")";

                    return new Notificacao("tarefa", "alerta", t.getTitulo(), quando, "/tarefas");
                })
                .toList();
    }

    private List<Notificacao> avisosDeEventos(List<EventoResponse> eventos, LocalDate hoje) {
        return eventos.stream()
                .filter(e -> e.getDataEvento() != null)
                .filter(e -> {
                    LocalDate dia = e.getDataEvento().toLocalDate();
                    return dia.equals(hoje) || dia.equals(hoje.plusDays(1));
                })
                .sorted(Comparator.comparing(EventoResponse::getDataEvento))
                .map(e -> {
                    String quando = e.getDataEvento().toLocalDate().equals(hoje) ? "Hoje" : "Amanhã";

                    return new Notificacao("evento", "info", e.getTitulo(),
                            quando + " às " + e.getDataEvento().format(HORA), e.enderecoNoPlanejamento());
                })
                .toList();
    }

    private Notificacao resumoDaSemana(List<TarefaResponse> tarefas, List<EventoResponse> eventos, LocalDate hoje) {
        LocalDate domingo = hoje.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));

        long tarefasDaSemana = tarefas.stream()
                .filter(t -> t.getStatus() != StatusTarefa.CONCLUIDA && t.getDataEntrega() != null)
                .filter(t -> !t.getDataEntrega().isBefore(hoje) && !t.getDataEntrega().isAfter(domingo))
                .count();

        long eventosDaSemana = eventos.stream()
                .filter(e -> e.getDataEvento() != null)
                .map(e -> e.getDataEvento().toLocalDate())
                .filter(dia -> !dia.isBefore(hoje) && !dia.isAfter(domingo))
                .count();

        if (tarefasDaSemana == 0 && eventosDaSemana == 0) {
            return new Notificacao("resumo", "info", "Sua semana",
                    "Nenhuma tarefa ou evento até domingo.", "/dashboard");
        }

        return new Notificacao("resumo", "info", "Sua semana",
                tarefasDaSemana + (tarefasDaSemana == 1 ? " tarefa" : " tarefas") + " e "
                        + eventosDaSemana + (eventosDaSemana == 1 ? " evento" : " eventos") + " até domingo.",
                "/dashboard");
    }
}
