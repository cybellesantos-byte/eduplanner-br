package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.ResumoProgresso;
import br.com.sistemaacademico.dto.ResumoTarefas;
import br.com.sistemaacademico.dto.TarefaRequest;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.model.Tarefa;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import br.com.sistemaacademico.repository.TarefaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Regras de "hoje" (relógio único com fuso configurável) e de "atrasada"
 * (calculada na leitura, nunca gravada).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Relógio único e tarefas atrasadas")
class RelogioEAtrasoTest {

    private static final Long USUARIO_ID = 10L;
    private static final ZoneId RECIFE = ZoneId.of("America/Recife");

    // 00:30 em UTC de 16/03 = 21:30 de 15/03 em Recife (UTC-3).
    private static final Instant MEIA_NOITE_E_MEIA_UTC =
            Instant.parse("2027-03-16T00:30:00Z");

    @Mock
    private TarefaRepository tarefaRepository;

    @Mock
    private DisciplinaRepository disciplinaRepository;

    private TarefaService tarefaService;

    @BeforeEach
    void preparar() {
        tarefaService = new TarefaService(tarefaRepository, disciplinaRepository);
    }

    @AfterEach
    void devolverRelogioReal() {
        Agora.restaurarRelogio();
    }

    private Tarefa tarefa(long id, LocalDate entrega, StatusTarefa status) {
        return new Tarefa(
                id, "Tarefa " + id, null, entrega,
                PrioridadeTarefa.MEDIA, status, USUARIO_ID, null,
                LocalDateTime.of(2027, 1, 1, 8, 0),
                LocalDateTime.of(2027, 1, 1, 8, 0)
        );
    }

    // ===================================================== relógio (R6)

    @Test
    @DisplayName("R6: às 21h30 em Recife (00h30 UTC do dia seguinte), 'hoje' ainda é o dia de Recife")
    void hojeSegueOFusoConfiguradoEnaoOdoServidor() {
        Agora.fixarParaTestes(MEIA_NOITE_E_MEIA_UTC, RECIFE);

        assertEquals(LocalDate.of(2027, 3, 15), Agora.hoje());
        assertEquals(LocalDateTime.of(2027, 3, 15, 21, 30), Agora.agora());

        // Em UTC o mesmo instante já é "amanhã": é o erro que o relógio evita.
        Agora.fixarParaTestes(MEIA_NOITE_E_MEIA_UTC, ZoneId.of("UTC"));
        assertEquals(LocalDate.of(2027, 3, 16), Agora.hoje());
    }

    @Test
    @DisplayName("R6: tarefa que vence 'hoje' (em Recife) não aparece como atrasada às 21h30")
    void tarefaQueVenceHojeNaoEstaAtrasadaAs21h30() {
        Agora.fixarParaTestes(MEIA_NOITE_E_MEIA_UTC, RECIFE);
        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID)).thenReturn(List.of(
                tarefa(1, LocalDate.of(2027, 3, 15), StatusTarefa.PENDENTE),
                tarefa(2, LocalDate.of(2027, 3, 14), StatusTarefa.PENDENTE)
        ));

        List<TarefaResponse> lista = tarefaService.listarPorUsuario(USUARIO_ID);

        assertEquals(StatusTarefa.PENDENTE, statusDe(lista, 1));
        assertEquals(StatusTarefa.ATRASADA, statusDe(lista, 2));
    }

    @Test
    @DisplayName("R6: a mesma tarefa só vira atrasada quando o dia de Recife vira")
    void tarefaViraAtrasadaQuandoODiaDeRecifeVira() {
        // 03:00 UTC de 16/03 = 00:00 de 16/03 em Recife.
        Agora.fixarParaTestes(Instant.parse("2027-03-16T03:00:00Z"), RECIFE);
        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID)).thenReturn(List.of(
                tarefa(1, LocalDate.of(2027, 3, 15), StatusTarefa.PENDENTE)
        ));

        assertEquals(StatusTarefa.ATRASADA,
                statusDe(tarefaService.listarPorUsuario(USUARIO_ID), 1));
    }

    @Test
    @DisplayName("R6: APP_TIMEZONE com nome inexistente impede o sistema de ligar")
    void fusoInvalidoEhRejeitado() {
        IllegalStateException erro = assertThrows(
                IllegalStateException.class,
                () -> Agora.resolverZona("Marte/Olympus")
        );

        assertTrue(erro.getMessage().contains("APP_TIMEZONE inválido"));
        assertTrue(erro.getMessage().contains("Marte/Olympus"));
    }

    @Test
    @DisplayName("R6: sem APP_TIMEZONE, o fuso padrão é America/Recife")
    void semConfiguracaoUsaRecife() {
        assertEquals(RECIFE, Agora.resolverZona(null));
        assertEquals(RECIFE, Agora.resolverZona("   "));
        assertEquals(ZoneId.of("UTC"), Agora.resolverZona(" UTC "));
    }

    // ===================================================== atrasada (R3)

    @Test
    @DisplayName("R3: ler tarefas vencidas nunca escreve no banco")
    void lerNaoGrava() {
        Agora.fixarParaTestes(MEIA_NOITE_E_MEIA_UTC, RECIFE);
        Tarefa vencida = tarefa(1, LocalDate.of(2027, 3, 1), StatusTarefa.PENDENTE);
        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID)).thenReturn(List.of(vencida));
        when(tarefaRepository.buscarPorId(1L)).thenReturn(Optional.of(vencida));

        tarefaService.listarPorUsuario(USUARIO_ID);
        tarefaService.proximasTarefas(USUARIO_ID);
        tarefaService.tarefasPendentes(USUARIO_ID);
        tarefaService.tarefasConcluidas(USUARIO_ID);
        tarefaService.resumo(USUARIO_ID);
        tarefaService.buscarPorId(1L, USUARIO_ID);

        verify(tarefaRepository, never()).atualizar(any());
        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    @DisplayName("R3: tarefa vencida em andamento também aparece como atrasada, e concluída nunca")
    void atrasadaValeParaNaoConcluidas() {
        Agora.fixarParaTestes(MEIA_NOITE_E_MEIA_UTC, RECIFE);
        LocalDate passado = LocalDate.of(2027, 3, 1);
        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID)).thenReturn(List.of(
                tarefa(1, passado, StatusTarefa.EM_ANDAMENTO),
                tarefa(2, passado, StatusTarefa.CONCLUIDA),
                tarefa(3, null, StatusTarefa.PENDENTE)
        ));

        List<TarefaResponse> lista = tarefaService.listarPorUsuario(USUARIO_ID);

        assertEquals(StatusTarefa.ATRASADA, statusDe(lista, 1));
        assertEquals(StatusTarefa.CONCLUIDA, statusDe(lista, 2));
        assertEquals(StatusTarefa.PENDENTE, statusDe(lista, 3));
    }

    @Test
    @DisplayName("R3: ao adiar a data de uma tarefa vencida, ela deixa de ser atrasada sozinha")
    void adiarADataTiraOAtraso() {
        Agora.fixarParaTestes(MEIA_NOITE_E_MEIA_UTC, RECIFE);
        // Como está no banco: PENDENTE (nunca ATRASADA, pois não se grava mais).
        Tarefa noBanco = tarefa(1, LocalDate.of(2027, 3, 1), StatusTarefa.PENDENTE);
        when(tarefaRepository.buscarPorId(1L)).thenReturn(Optional.of(noBanco));

        TarefaRequest adiar = new TarefaRequest(
                "Tarefa 1", null, LocalDate.of(2027, 4, 1), "MEDIA", "PENDENTE", null
        );

        TarefaResponse resposta = tarefaService.atualizar(1L, adiar, USUARIO_ID);

        assertEquals(StatusTarefa.PENDENTE, resposta.getStatus());

        ArgumentCaptor<Tarefa> gravada = ArgumentCaptor.forClass(Tarefa.class);
        verify(tarefaRepository).atualizar(gravada.capture());
        assertEquals(StatusTarefa.PENDENTE, gravada.getValue().getStatus());
    }

    @Test
    @DisplayName("R3: quem devolve 'ATRASADA' na entrada grava PENDENTE (atraso é calculado, não gravado)")
    void atrasadaNaEntradaEhGravadaComoPendente() {
        Agora.fixarParaTestes(MEIA_NOITE_E_MEIA_UTC, RECIFE);
        when(tarefaRepository.salvar(any(Tarefa.class)))
                .thenAnswer(invocacao -> invocacao.getArgument(0));

        TarefaRequest pedido = new TarefaRequest(
                "Entregar relatório", null, LocalDate.of(2027, 4, 1), "ALTA", "ATRASADA", null
        );

        TarefaResponse resposta = tarefaService.cadastrar(pedido, USUARIO_ID);

        ArgumentCaptor<Tarefa> gravada = ArgumentCaptor.forClass(Tarefa.class);
        verify(tarefaRepository).salvar(gravada.capture());
        assertEquals(StatusTarefa.PENDENTE, gravada.getValue().getStatus());
        assertEquals(StatusTarefa.PENDENTE, resposta.getStatus());
    }

    @Test
    @DisplayName("R3: atualizar uma tarefa já vencida devolve ATRASADA, igual à listagem, mas grava PENDENTE")
    void respostaDaAtualizacaoConcordaComAListagem() {
        Agora.fixarParaTestes(MEIA_NOITE_E_MEIA_UTC, RECIFE);
        Tarefa noBanco = tarefa(1, LocalDate.of(2027, 3, 1), StatusTarefa.PENDENTE);
        when(tarefaRepository.buscarPorId(1L)).thenReturn(Optional.of(noBanco));

        TarefaRequest corrigirTitulo = new TarefaRequest(
                "Novo título", null, LocalDate.of(2027, 3, 1), "MEDIA", "PENDENTE", null
        );

        TarefaResponse resposta = tarefaService.atualizar(1L, corrigirTitulo, USUARIO_ID);

        assertEquals(StatusTarefa.ATRASADA, resposta.getStatus());
    }

    // ===================================================== consultas (R4)

    @Test
    @DisplayName("R4: o resumo de tarefas lê o banco uma única vez, qualquer que seja a quantidade de números")
    void resumoLeUmaVez() {
        Agora.fixarParaTestes(MEIA_NOITE_E_MEIA_UTC, RECIFE);
        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID)).thenReturn(List.of(
                tarefa(1, LocalDate.of(2027, 3, 20), StatusTarefa.PENDENTE),
                tarefa(2, LocalDate.of(2027, 3, 10), StatusTarefa.EM_ANDAMENTO),
                tarefa(3, LocalDate.of(2027, 3, 25), StatusTarefa.CONCLUIDA)
        ));

        ResumoTarefas resumo = tarefaService.resumo(USUARIO_ID);

        assertEquals(2, resumo.pendentes());
        assertEquals(1, resumo.concluidas());
        assertEquals(1, resumo.proximas().size());
        assertEquals(1L, resumo.proximas().get(0).getId());

        verify(tarefaRepository, times(1)).listarPorUsuarioId(USUARIO_ID);
    }

    @Test
    @DisplayName("R4: o progresso lê as tarefas uma vez só e calcula pelo que foi concluído (metas de tempo ficam de fora)")
    void progressoLeAsTarefasUmaVez() {
        TarefaService tarefas = mock(TarefaService.class);

        when(tarefas.resumo(USUARIO_ID)).thenReturn(new ResumoTarefas(List.of(), 3, 1));

        ResumoProgresso resumo = new ProgressoService(tarefas).obterResumo(USUARIO_ID);

        // tarefas: 1 de 4 = 25%
        assertEquals(1, resumo.tarefasConcluidas());
        assertEquals(3, resumo.tarefasPendentes());
        assertEquals(25, resumo.progressoGeral());

        verify(tarefas, times(1)).resumo(USUARIO_ID);
    }

    // ------------------------------------------------------------ apoio

    private StatusTarefa statusDe(List<TarefaResponse> lista, long id) {
        return lista.stream()
                .filter(t -> t.getId().equals(id))
                .findFirst()
                .orElseThrow()
                .getStatus();
    }
}
