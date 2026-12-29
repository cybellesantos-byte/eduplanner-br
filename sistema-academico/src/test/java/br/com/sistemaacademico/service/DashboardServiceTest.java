package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.AnotacaoResponse;
import br.com.sistemaacademico.dto.DashboardAtividadesResponse;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.dto.ResumoTarefas;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.exception.ValidationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes unitários do DashboardService")
class DashboardServiceTest {

    private static final Long USUARIO_ID = 10L;

    @Mock
    private TarefaService tarefaService;

    @Mock
    private EventoService eventoService;

    @Mock
    private AnotacaoService anotacaoService;

    @InjectMocks
    private DashboardService dashboardService;

    @Test
    @DisplayName("Deve gerar resumo completo de atividades para o Dashboard")
    void deveGerarResumoCompletoDeAtividadesParaODashboard() {

        List<TarefaResponse> proximasTarefas = List.of(
                criarTarefaResponse()
        );

        List<EventoResponse> eventosDaSemana = List.of(
                criarEventoResponse()
        );

        List<AnotacaoResponse> ultimasAnotacoes = List.of(
                criarAnotacaoResponse()
        );

        when(eventoService.eventosDaSemana(USUARIO_ID))
                .thenReturn(eventosDaSemana);

        when(anotacaoService.ultimasAnotacoes(USUARIO_ID))
                .thenReturn(ultimasAnotacoes);

        when(tarefaService.resumo(USUARIO_ID))
                .thenReturn(new ResumoTarefas(proximasTarefas, 3L, 2L));

        DashboardAtividadesResponse response =
                dashboardService.obterResumo(USUARIO_ID);

        assertEquals(1, response.getProximasTarefas().size());
        assertEquals(1, response.getEventosDaSemana().size());
        assertEquals(1, response.getUltimasAnotacoes().size());
        assertEquals(3L, response.getTarefasPendentes());
        assertEquals(2L, response.getTarefasConcluidas());

        // As tarefas são lidas UMA vez só para os três números.
        verify(tarefaService, times(1))
                .resumo(USUARIO_ID);

        verify(eventoService, times(1))
                .eventosDaSemana(USUARIO_ID);

        verify(anotacaoService, times(1))
                .ultimasAnotacoes(USUARIO_ID);

        verifyNoMoreInteractions(tarefaService);
    }

    @Test
    @DisplayName("Deve gerar resumo vazio quando usuário não possuir atividades")
    void deveGerarResumoVazioQuandoUsuarioNaoPossuirAtividades() {

        when(eventoService.eventosDaSemana(USUARIO_ID))
                .thenReturn(List.of());

        when(anotacaoService.ultimasAnotacoes(USUARIO_ID))
                .thenReturn(List.of());

        when(tarefaService.resumo(USUARIO_ID))
                .thenReturn(new ResumoTarefas(List.of(), 0L, 0L));

        DashboardAtividadesResponse response =
                dashboardService.obterResumo(USUARIO_ID);

        assertEquals(0, response.getProximasTarefas().size());
        assertEquals(0, response.getEventosDaSemana().size());
        assertEquals(0, response.getUltimasAnotacoes().size());
        assertEquals(0L, response.getTarefasPendentes());
        assertEquals(0L, response.getTarefasConcluidas());
    }

    @Test
    @DisplayName("Deve lançar ValidationException quando usuário for inválido")
    void deveLancarValidationExceptionQuandoUsuarioForInvalido() {

        ValidationException exception =
                assertThrows(
                        ValidationException.class,
                        () -> dashboardService.obterResumo(null)
                );

        assertEquals(
                "Usuário autenticado é obrigatório.",
                exception.getMessage()
        );

        verifyNoInteractions(
                tarefaService,
                eventoService,
                anotacaoService
        );
    }

    private TarefaResponse criarTarefaResponse() {
        return new TarefaResponse(
                1L,
                "Estudar POO",
                "Revisar conteúdo",
                LocalDate.now().plusDays(1),
                PrioridadeTarefa.ALTA,
                StatusTarefa.PENDENTE,
                5L
        );
    }

    private EventoResponse criarEventoResponse() {
        return new EventoResponse(
                1L,
                "Prova de POO",
                "Avaliação da unidade",
                "PROVA",
                LocalDateTime.now().plusDays(1)
        );
    }

    private AnotacaoResponse criarAnotacaoResponse() {
        return new AnotacaoResponse(
                1L,
                "Resumo da aula",
                "Conteúdo da anotação",
                5L
        );
    }
}