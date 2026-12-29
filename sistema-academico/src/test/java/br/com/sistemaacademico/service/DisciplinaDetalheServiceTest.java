package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.AnotacaoResponse;
import br.com.sistemaacademico.dto.DisciplinaDeEstudo;
import br.com.sistemaacademico.dto.DisciplinaDetalhe;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.dto.MetaDeQuantidadeResponse;
import br.com.sistemaacademico.dto.MetaDeTempoResponse;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.dto.TempoDeEstudo;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Tela da disciplina: o que ela junta")
class DisciplinaDetalheServiceTest {

    private static final Long USUARIO = 1L;
    private static final Long DISCIPLINA = 10L;
    private static final Long OUTRA_DISCIPLINA = 11L;

    private DisciplinaService disciplinaService;
    private TarefaService tarefaService;
    private EventoService eventoService;
    private AnotacaoService anotacaoService;
    private TempoDeEstudoService tempoDeEstudoService;
    private MetaDeTempoService metaDeTempoService;
    private MetaDeQuantidadeService metaDeQuantidadeService;
    private DisciplinaDetalheService servico;

    @BeforeEach
    void preparar() {
        disciplinaService = mock(DisciplinaService.class);
        tarefaService = mock(TarefaService.class);
        eventoService = mock(EventoService.class);
        anotacaoService = mock(AnotacaoService.class);
        tempoDeEstudoService = mock(TempoDeEstudoService.class);
        metaDeTempoService = mock(MetaDeTempoService.class);
        metaDeQuantidadeService = mock(MetaDeQuantidadeService.class);
        servico = new DisciplinaDetalheService(disciplinaService, tarefaService, eventoService, anotacaoService,
                tempoDeEstudoService, metaDeTempoService, metaDeQuantidadeService);

        DisciplinaResponse disciplina = mock(DisciplinaResponse.class);
        when(disciplina.getNome()).thenReturn("Cálculo");
        when(disciplinaService.buscarPorId(DISCIPLINA, USUARIO)).thenReturn(disciplina);

        when(tarefaService.listarPorDisciplina(DISCIPLINA, USUARIO)).thenReturn(List.of());
        when(eventoService.listarPorDisciplina(DISCIPLINA, USUARIO)).thenReturn(List.of());
        when(anotacaoService.listarPorDisciplina(DISCIPLINA, USUARIO)).thenReturn(List.of());
        when(metaDeTempoService.daSemana(USUARIO)).thenReturn(List.of());
        when(metaDeQuantidadeService.listarPorUsuario(USUARIO)).thenReturn(List.of());

        TempoDeEstudo tempo = mock(TempoDeEstudo.class);
        when(tempo.disciplinas()).thenReturn(List.of());
        when(tempoDeEstudoService.semana(any(), any(LocalDate.class))).thenReturn(tempo);
    }

    private static TarefaResponse tarefa(StatusTarefa status, LocalDate entrega) {
        TarefaResponse tarefa = mock(TarefaResponse.class);
        when(tarefa.getStatus()).thenReturn(status);
        when(tarefa.getDataEntrega()).thenReturn(entrega);
        return tarefa;
    }

    @Test
    @DisplayName("disciplina de outra pessoa ou inexistente: não encontrada, sem buscar mais nada")
    void naoEncontrada() {
        when(disciplinaService.buscarPorId(99L, USUARIO)).thenThrow(new NotFoundException("Disciplina não encontrada."));

        assertThrows(NotFoundException.class, () -> servico.montar(99L, USUARIO));

        verify(tarefaService, never()).listarPorDisciplina(any(), any());
    }

    @Test
    @DisplayName("tarefas: só as pendentes, da entrega mais próxima para a mais distante (sem prazo por último); concluídas só contadas")
    void tarefasPendentesEmOrdem() {
        LocalDate hoje = Agora.hoje();
        TarefaResponse longe = tarefa(StatusTarefa.PENDENTE, hoje.plusDays(9));
        TarefaResponse semPrazo = tarefa(StatusTarefa.EM_ANDAMENTO, null);
        TarefaResponse perto = tarefa(StatusTarefa.ATRASADA, hoje.minusDays(1));
        TarefaResponse feita = tarefa(StatusTarefa.CONCLUIDA, hoje);
        when(tarefaService.listarPorDisciplina(DISCIPLINA, USUARIO))
                .thenReturn(List.of(longe, semPrazo, feita, perto));

        DisciplinaDetalhe detalhe = servico.montar(DISCIPLINA, USUARIO);

        assertEquals(List.of(perto, longe, semPrazo), detalhe.tarefasPendentes());
        assertEquals(1, detalhe.tarefasConcluidas());
    }

    @Test
    @DisplayName("eventos: só os que ainda vão acontecer, no máximo 5")
    void soEventosFuturosELimitados() {
        LocalDateTime agora = Agora.agora();
        EventoResponse passado = mock(EventoResponse.class);
        when(passado.getDataEvento()).thenReturn(agora.minusDays(1));

        java.util.ArrayList<EventoResponse> todos = new java.util.ArrayList<>();
        todos.add(passado);
        for (int i = 1; i <= 7; i++) {
            EventoResponse futuro = mock(EventoResponse.class);
            when(futuro.getDataEvento()).thenReturn(agora.plusDays(i));
            todos.add(futuro);
        }
        when(eventoService.listarPorDisciplina(DISCIPLINA, USUARIO)).thenReturn(todos);

        DisciplinaDetalhe detalhe = servico.montar(DISCIPLINA, USUARIO);

        assertEquals(DisciplinaDetalheService.LIMITE_DE_EVENTOS, detalhe.proximosEventos().size());
        assertEquals(false, detalhe.proximosEventos().contains(passado));
    }

    @Test
    @DisplayName("anotações: as mais recentes primeiro, no máximo 5")
    void anotacoesRecentes() {
        java.util.ArrayList<AnotacaoResponse> todas = new java.util.ArrayList<>();
        for (long id = 1; id <= 7; id++) {
            AnotacaoResponse anotacao = mock(AnotacaoResponse.class);
            when(anotacao.getId()).thenReturn(id);
            todas.add(anotacao);
        }
        when(anotacaoService.listarPorDisciplina(DISCIPLINA, USUARIO)).thenReturn(todas);

        DisciplinaDetalhe detalhe = servico.montar(DISCIPLINA, USUARIO);

        assertEquals(List.of(7L, 6L, 5L, 4L, 3L),
                detalhe.anotacoes().stream().map(AnotacaoResponse::getId).toList());
    }

    @Test
    @DisplayName("estudo e metas: só os da disciplina (o tempo é casado pelo nome)")
    void estudoEMetasSoDaDisciplina() {
        TempoDeEstudo tempo = mock(TempoDeEstudo.class);
        when(tempo.disciplinas()).thenReturn(List.of(
                new DisciplinaDeEstudo("Cálculo", 5400, 0, 100),
                new DisciplinaDeEstudo("Física", 7200, 1, 100)));
        when(tempoDeEstudoService.semana(any(), any(LocalDate.class))).thenReturn(tempo);

        MetaDeTempoResponse minha = new MetaDeTempoResponse(1L, DISCIPLINA, "Cálculo", 600, 0);
        MetaDeTempoResponse alheia = new MetaDeTempoResponse(2L, OUTRA_DISCIPLINA, "Física", 600, 0);
        MetaDeTempoResponse geral = new MetaDeTempoResponse(3L, null, null, 600, 0);
        when(metaDeTempoService.daSemana(USUARIO)).thenReturn(List.of(minha, alheia, geral));

        MetaDeQuantidadeResponse qMinha =
                new MetaDeQuantidadeResponse(1L, "Ler", "páginas", 100, 0, null, DISCIPLINA, "Cálculo", false);
        MetaDeQuantidadeResponse qSolta =
                new MetaDeQuantidadeResponse(2L, "Solta", "itens", 10, 0, null, null, null, false);
        when(metaDeQuantidadeService.listarPorUsuario(USUARIO)).thenReturn(List.of(qMinha, qSolta));

        DisciplinaDetalhe detalhe = servico.montar(DISCIPLINA, USUARIO);

        assertEquals(5400, detalhe.estudadoNaSemanaSeg());
        assertEquals(List.of(minha), detalhe.metasDeTempo());
        assertEquals(List.of(qMinha), detalhe.metasDeQuantidade());
    }
}
