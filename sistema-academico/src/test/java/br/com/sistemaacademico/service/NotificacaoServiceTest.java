package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.dto.Notificacao;
import br.com.sistemaacademico.dto.PreferenciasNotificacao;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

/**
 * Relógio congelado em quinta-feira, 12/11/2026, meio-dia em Recife: a semana vai até domingo, 15/11.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("NotificacaoService: o que merece aviso no sino")
class NotificacaoServiceTest {

    private static final Long USUARIO = 7L;
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 12);

    @Mock private TarefaService tarefaService;
    @Mock private EventoService eventoService;
    @Mock private UsuarioService usuarioService;

    private NotificacaoService servico;

    @BeforeEach
    void preparar() {
        ZoneId recife = ZoneId.of("America/Recife");
        Agora.fixarParaTestes(HOJE.atTime(12, 0).atZone(recife).toInstant(), recife);

        servico = new NotificacaoService(tarefaService, eventoService, usuarioService);
        ligar(true, true, true);
        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(List.of());
        when(eventoService.listarPorUsuario(USUARIO)).thenReturn(List.of());
    }

    @AfterEach
    void restaurar() {
        Agora.restaurarRelogio();
    }

    private void ligar(boolean tarefas, boolean eventos, boolean resumo) {
        when(usuarioService.preferenciasDeNotificacao(USUARIO))
                .thenReturn(new PreferenciasNotificacao(tarefas, eventos, resumo));
    }

    private static TarefaResponse tarefa(String titulo, int diasAPartirDeHoje, StatusTarefa status) {
        return new TarefaResponse(1L, titulo, null, HOJE.plusDays(diasAPartirDeHoje),
                PrioridadeTarefa.MEDIA, status, null);
    }

    private static EventoResponse evento(String titulo, int diasAPartirDeHoje, int hora) {
        return new EventoResponse(1L, titulo, null, "PROVA", HOJE.plusDays(diasAPartirDeHoje).atTime(hora, 30));
    }

    private List<Notificacao> so(String tipo) {
        return servico.listar(USUARIO).stream().filter(n -> n.getTipo().equals(tipo)).toList();
    }

    @Test
    @DisplayName("Tarefa atrasada avisa com nível de erro e a data em que venceu")
    void tarefaAtrasada() {
        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(List.of(tarefa("Lista", -2, StatusTarefa.ATRASADA)));

        Notificacao n = so("tarefa").get(0);

        assertEquals("erro", n.getNivel());
        assertEquals("Tarefa atrasada: Lista", n.getTitulo());
        assertEquals("Venceu em 10/11", n.getDetalhe());
        assertEquals("/tarefas", n.getLink());
    }

    @Test
    @DisplayName("Vence hoje, amanhã e em 3 dias avisam (alerta); em 4 dias, não")
    void antecedenciaDeTresDias() {
        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(List.of(
                tarefa("Hoje", 0, StatusTarefa.PENDENTE),
                tarefa("Amanha", 1, StatusTarefa.EM_ANDAMENTO),
                tarefa("Tres dias", 3, StatusTarefa.PENDENTE),
                tarefa("Quatro dias", 4, StatusTarefa.PENDENTE)));

        List<Notificacao> avisos = so("tarefa");

        assertEquals(List.of("Hoje", "Amanha", "Tres dias"), avisos.stream().map(Notificacao::getTitulo).toList());
        assertEquals("Vence hoje", avisos.get(0).getDetalhe());
        assertEquals("Vence amanhã", avisos.get(1).getDetalhe());
        assertEquals("Vence em 3 dias (15/11)", avisos.get(2).getDetalhe());
        assertTrue(avisos.stream().allMatch(n -> n.getNivel().equals("alerta")));
    }

    @Test
    @DisplayName("Tarefa concluída nunca avisa, mesmo vencida")
    void concluidaNaoAvisa() {
        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(List.of(
                tarefa("Feita", -5, StatusTarefa.CONCLUIDA), tarefa("Feita hoje", 0, StatusTarefa.CONCLUIDA)));

        assertTrue(so("tarefa").isEmpty());
    }

    @Test
    @DisplayName("As mais urgentes vêm primeiro (por data de entrega)")
    void ordemPorData() {
        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(List.of(
                tarefa("C", 2, StatusTarefa.PENDENTE), tarefa("A", -3, StatusTarefa.ATRASADA), tarefa("B", 0, StatusTarefa.PENDENTE)));

        assertEquals(List.of("Tarefa atrasada: A", "B", "C"), so("tarefa").stream().map(Notificacao::getTitulo).toList());
    }

    @Test
    @DisplayName("Eventos de hoje e de amanhã avisam, com a hora; os de depois de amanhã e os passados, não")
    void eventosHojeEAmanha() {
        when(eventoService.listarPorUsuario(USUARIO)).thenReturn(List.of(
                evento("Reuniao", 1, 9), evento("Prova", 0, 14), evento("Depois", 2, 10), evento("Ontem", -1, 10)));

        List<Notificacao> avisos = so("evento");

        assertEquals(List.of("Prova", "Reuniao"), avisos.stream().map(Notificacao::getTitulo).toList());
        assertEquals("Hoje às 14:30", avisos.get(0).getDetalhe());
        assertEquals("Amanhã às 09:30", avisos.get(1).getDetalhe());
        assertEquals("info", avisos.get(0).getNivel());
    }

    @Test
    @DisplayName("Resumo conta só o que falta até domingo (tarefas não concluídas e eventos)")
    void resumoDaSemana() {
        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(List.of(
                tarefa("Esta semana", 2, StatusTarefa.PENDENTE),
                tarefa("Domingo", 3, StatusTarefa.PENDENTE),
                tarefa("Semana que vem", 4, StatusTarefa.PENDENTE),
                tarefa("Feita", 1, StatusTarefa.CONCLUIDA),
                tarefa("Atrasada", -1, StatusTarefa.ATRASADA)));
        when(eventoService.listarPorUsuario(USUARIO)).thenReturn(List.of(evento("Prova", 1, 10)));

        assertEquals("2 tarefas e 1 evento até domingo.", so("resumo").get(0).getDetalhe());
    }

    @Test
    @DisplayName("Semana vazia mostra uma frase própria; no singular diz tarefa e evento")
    void resumoVazioESingular() {
        assertEquals("Nenhuma tarefa ou evento até domingo.", so("resumo").get(0).getDetalhe());

        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(List.of(tarefa("Uma", 1, StatusTarefa.PENDENTE)));
        when(eventoService.listarPorUsuario(USUARIO)).thenReturn(List.of(evento("Um", 1, 10)));
        assertEquals("1 tarefa e 1 evento até domingo.", so("resumo").get(0).getDetalhe());
    }

    @Test
    @DisplayName("Só avisa do que a pessoa ligou")
    void respeitaAsPreferencias() {
        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(List.of(tarefa("Lista", 0, StatusTarefa.PENDENTE)));
        when(eventoService.listarPorUsuario(USUARIO)).thenReturn(List.of(evento("Prova", 0, 10)));

        ligar(true, false, false);
        assertEquals(List.of("tarefa"), servico.listar(USUARIO).stream().map(Notificacao::getTipo).toList());

        ligar(false, true, false);
        assertEquals(List.of("evento"), servico.listar(USUARIO).stream().map(Notificacao::getTipo).toList());

        ligar(false, false, true);
        assertEquals(List.of("resumo"), servico.listar(USUARIO).stream().map(Notificacao::getTipo).toList());
    }

    @Test
    @DisplayName("Com tudo desligado não há aviso nenhum")
    void tudoDesligado() {
        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(List.of(tarefa("Lista", -3, StatusTarefa.ATRASADA)));
        ligar(false, false, false);

        assertTrue(servico.listar(USUARIO).isEmpty());
    }
}
