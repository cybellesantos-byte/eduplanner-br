package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.Notificacao;
import br.com.sistemaacademico.push.ConfiguracaoAvisos;
import br.com.sistemaacademico.repository.AssinaturaPushRepository;
import br.com.sistemaacademico.repository.EnvioDeAvisoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AvisosPorPushService: o aviso diário, uma vez por dia e sem repetir")
class AvisosPorPushServiceTest {

    private static final LocalDate TERCA = LocalDate.of(2026, 11, 17);
    private static final LocalDate SEGUNDA = LocalDate.of(2026, 11, 16);
    private static final Long ANA = 1L;
    private static final Long BIA = 2L;

    @Mock private NotificacaoService notificacaoService;
    @Mock private PushService pushService;
    @Mock private AssinaturaPushRepository assinaturas;
    @Mock private EnvioDeAvisoRepository envios;

    private AvisosPorPushService servico;

    private static LocalDateTime as(LocalDate dia, int hora) {
        return dia.atTime(hora, 15);
    }

    private static Notificacao tarefaAtrasada(String titulo) {
        return new Notificacao("tarefa", "erro", "Tarefa atrasada: " + titulo, "Venceu em 10/11", "/tarefas");
    }

    private static Notificacao venceAmanha(String titulo) {
        return new Notificacao("tarefa", "alerta", titulo, "Vence amanhã", "/tarefas");
    }

    private static Notificacao eventoHoje(String titulo) {
        return new Notificacao("evento", "info", titulo, "Hoje às 14:30", "/eventos");
    }

    private static Notificacao resumo(String detalhe) {
        return new Notificacao("resumo", "info", "Sua semana", detalhe, "/dashboard");
    }

    @BeforeEach
    void preparar() {
        servico = new AvisosPorPushService(notificacaoService, pushService, assinaturas, envios, new ConfiguracaoAvisos(8));

        when(pushService.disponivel()).thenReturn(true);
        when(assinaturas.listarUsuariosComAssinatura()).thenReturn(List.of(ANA));
        when(envios.reservar(anyLong(), org.mockito.ArgumentMatchers.any(), anyInt())).thenReturn(true);
        when(pushService.enviar(anyLong(), anyString(), anyString(), anyString())).thenReturn(1);
        when(notificacaoService.listar(ANA)).thenReturn(List.of(tarefaAtrasada("Lista")));
    }

    @Test
    @DisplayName("Antes da hora configurada não faz nada (nem consulta o banco)")
    void antesDaHora() {
        assertEquals(0, servico.executar(as(TERCA, 7)));

        verify(assinaturas, never()).listarUsuariosComAssinatura();
        verify(pushService, never()).enviar(anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Sem as chaves de push configuradas, não faz nada")
    void semPushConfigurado() {
        when(pushService.disponivel()).thenReturn(false);

        assertEquals(0, servico.executar(as(TERCA, 9)));
        verify(assinaturas, never()).listarUsuariosComAssinatura();
    }

    @Test
    @DisplayName("Na hora (ou depois), envia o aviso a quem tem aparelho e marca como entregue")
    void enviaEMarca() {
        assertEquals(1, servico.executar(as(TERCA, 8)));

        verify(pushService).enviar(ANA, "EduPlanner", "Tarefa atrasada: Lista — Venceu em 10/11", "/notificacoes");
        verify(envios).marcarEntregue(ANA, TERCA);
    }

    @Test
    @DisplayName("Quem já recebeu hoje não recebe de novo (a reserva do dia foi negada)")
    void naoRepete() {
        when(envios.reservar(eq(ANA), eq(TERCA), anyInt())).thenReturn(false);

        assertEquals(0, servico.executar(as(TERCA, 10)));

        verify(pushService, never()).enviar(anyLong(), anyString(), anyString(), anyString());
        verify(envios, never()).marcarEntregue(anyLong(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("Sem nada a avisar, não manda e NÃO gasta a vez do dia (se surgir algo à tarde, ainda avisa)")
    void semAvisosNaoGastaAVez() {
        when(notificacaoService.listar(ANA)).thenReturn(List.of());

        assertEquals(0, servico.executar(as(TERCA, 9)));

        verify(envios, never()).reservar(anyLong(), org.mockito.ArgumentMatchers.any(), anyInt());
        verify(pushService, never()).enviar(anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Se nenhum aparelho recebeu, NÃO marca como entregue: tenta de novo no próximo ciclo")
    void falhaTentaDeNovo() {
        when(pushService.enviar(anyLong(), anyString(), anyString(), anyString())).thenReturn(0);

        assertEquals(0, servico.executar(as(TERCA, 9)));

        verify(envios, never()).marcarEntregue(anyLong(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    @DisplayName("Limita as tentativas do dia em 3")
    void limiteDeTentativas() {
        servico.executar(as(TERCA, 9));

        verify(envios).reservar(ANA, TERCA, 3);
    }

    @Test
    @DisplayName("Um erro com uma pessoa não impede o aviso das outras")
    void erroNaoDerrubaOsOutros() {
        when(assinaturas.listarUsuariosComAssinatura()).thenReturn(List.of(ANA, BIA));
        when(notificacaoService.listar(ANA)).thenThrow(new RuntimeException("banco caiu"));
        when(notificacaoService.listar(BIA)).thenReturn(List.of(eventoHoje("Prova")));

        assertEquals(1, servico.executar(as(TERCA, 9)));

        verify(pushService).enviar(BIA, "EduPlanner", "Prova — Hoje às 14:30", "/notificacoes");
    }

    @Test
    @DisplayName("O resumo da semana só entra na segunda-feira, e não quando a semana está vazia")
    void resumoSoNaSegunda() {
        when(notificacaoService.listar(ANA)).thenReturn(List.of(resumo("2 tarefas e 1 evento até domingo.")));

        assertEquals(0, servico.executar(as(TERCA, 9)), "na terça o resumo não vai sozinho");

        assertEquals(1, servico.executar(as(SEGUNDA, 9)), "na segunda vai");
        verify(pushService).enviar(ANA, "EduPlanner", "Sua semana — 2 tarefas e 1 evento até domingo.", "/notificacoes");

        when(notificacaoService.listar(ANA)).thenReturn(List.of(resumo("Nenhuma tarefa ou evento até domingo.")));
        assertEquals(0, servico.executar(as(SEGUNDA.plusDays(7), 9)), "semana vazia não vale uma notificação");
    }

    @Test
    @DisplayName("Vários avisos viram uma só notificação, com o mais grave na frente")
    void variosAvisosViramUm() {
        when(notificacaoService.listar(ANA)).thenReturn(List.of(
                eventoHoje("Prova"), venceAmanha("Trabalho"), tarefaAtrasada("Lista")));

        servico.executar(as(TERCA, 9));

        verify(pushService).enviar(ANA, "EduPlanner", "Você tem 3 avisos: Tarefa atrasada: Lista e mais 2 avisos.", "/notificacoes");
    }

    @Test
    @DisplayName("Dois avisos: usa o singular em 'mais 1 aviso'")
    void doisAvisosSingular() {
        assertEquals("Você tem 2 avisos: A e mais 1 aviso.",
                AvisosPorPushService.montarCorpo(List.of(venceAmanha("A"), venceAmanha("B"))));
    }

    @Test
    @DisplayName("Apaga os registros de mais de 7 dias, para a tabela não crescer sem fim")
    void limpaRegistrosAntigos() {
        servico.executar(as(TERCA, 9));

        verify(envios).apagarAnterioresA(TERCA.minusDays(7));
    }
}
