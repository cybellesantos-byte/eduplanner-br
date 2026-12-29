package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.AnotacaoResponse;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.dto.MetaDeQuantidadeResponse;
import br.com.sistemaacademico.dto.RespostaDeBusca;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusDisciplina;
import br.com.sistemaacademico.enums.StatusTarefa;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("BuscaService: busca só nos dados da pessoa, sem diferenciar acento nem maiúscula")
class BuscaServiceTest {

    private static final Long USUARIO = 7L;

    @Mock private TarefaService tarefaService;
    @Mock private DisciplinaService disciplinaService;
    @Mock private EventoService eventoService;
    @Mock private AnotacaoService anotacaoService;
    @Mock private MetaDeQuantidadeService metaService;

    private BuscaService busca;

    @BeforeEach
    void preparar() {
        busca = new BuscaService(tarefaService, disciplinaService, eventoService, anotacaoService, metaService);

        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(List.of(
                new TarefaResponse(1L, "Lista de Cálculo", "Exercícios de limites", LocalDate.now(),
                        PrioridadeTarefa.ALTA, StatusTarefa.PENDENTE, null),
                new TarefaResponse(2L, "Trabalho de redes", null, LocalDate.now(),
                        PrioridadeTarefa.BAIXA, StatusTarefa.PENDENTE, null)));
        when(disciplinaService.listarPorUsuario(USUARIO)).thenReturn(List.of(
                new DisciplinaResponse(1L, "Cálculo I", "Prof. Almeida", 60, 30, 0, 100.0,
                        StatusDisciplina.EM_ANDAMENTO, BigDecimal.ONE)));
        when(eventoService.listarPorUsuario(USUARIO)).thenReturn(List.of(
                new EventoResponse(1L, "Prova de Banco de Dados", "Capítulos 1 a 4", "PROVA", LocalDateTime.now())));
        when(anotacaoService.listarPorUsuario(USUARIO)).thenReturn(List.of(
                new AnotacaoResponse(1L, "Formas normais", "1FN, 2FN e 3FN eliminam redundâncias.", null)));
        when(metaService.listarPorUsuario(USUARIO)).thenReturn(List.of(
                new MetaDeQuantidadeResponse(1L, "Estudar cálculo todo dia", "capítulos", 10, 4, null, null, null, false)));
    }

    @Test
    @DisplayName("Acha por título e por descrição, em todas as telas, agrupando por tipo")
    void achaEmTodasAsTelas() {
        RespostaDeBusca r = busca.buscar(USUARIO, "limites");
        assertEquals(List.of("Tarefas"), new ArrayList<>(r.getGrupos().keySet()));

        r = busca.buscar(USUARIO, "banco");
        assertEquals(List.of("Eventos"), new ArrayList<>(r.getGrupos().keySet()));

        r = busca.buscar(USUARIO, "redundâncias");
        assertEquals(List.of("Anotações"), new ArrayList<>(r.getGrupos().keySet()));
    }

    @Test
    @DisplayName("Não diferencia acento nem maiúscula: 'CALCULO' acha tarefa, disciplina e meta de 'Cálculo'")
    void ignoraAcentoEMaiuscula() {
        RespostaDeBusca r = busca.buscar(USUARIO, "CALCULO");

        assertEquals(List.of("Tarefas", "Disciplinas", "Metas"), new ArrayList<>(r.getGrupos().keySet()));
        assertEquals(3, r.getTotal());
        assertNull(r.getAviso());
    }

    @Test
    @DisplayName("Cada resultado leva para a tela do item")
    void linksPorTipo() {
        RespostaDeBusca r = busca.buscar(USUARIO, "calculo");

        assertEquals("/tarefas", r.getGrupos().get("Tarefas").get(0).getLink());
        assertEquals("/disciplinas", r.getGrupos().get("Disciplinas").get(0).getLink());
        assertEquals("/metas", r.getGrupos().get("Metas").get(0).getLink());
    }

    @Test
    @DisplayName("Termo com menos de 2 letras (ou vazio, ou nulo) não busca e avisa")
    void termoCurtoAvisa() {
        for (String ruim : new String[]{null, "", " ", "a", " b "}) {
            RespostaDeBusca r = busca.buscar(USUARIO, ruim);

            assertNotNull(r.getAviso(), "[" + ruim + "]");
            assertEquals(0, r.getTotal());
        }
    }

    @Test
    @DisplayName("Sem resultado, devolve vazio e sem aviso de erro")
    void semResultado() {
        RespostaDeBusca r = busca.buscar(USUARIO, "zzzzzz");

        assertEquals(0, r.getTotal());
        assertNull(r.getAviso());
    }

    @Test
    @DisplayName("Termo gigante é cortado em 100 letras (não quebra nada)")
    void termoGiganteECortado() {
        RespostaDeBusca r = busca.buscar(USUARIO, "x".repeat(5000));

        assertEquals(100, r.getTermo().length());
    }

    @Test
    @DisplayName("No máximo 20 resultados por tipo")
    void limitePorGrupo() {
        List<TarefaResponse> muitas = new ArrayList<>();
        for (long i = 0; i < 50; i++) {
            muitas.add(new TarefaResponse(i, "Estudar item " + i, null, LocalDate.now(),
                    PrioridadeTarefa.BAIXA, StatusTarefa.PENDENTE, null));
        }
        when(tarefaService.listarPorUsuario(USUARIO)).thenReturn(muitas);

        assertEquals(20, busca.buscar(USUARIO, "estudar").getGrupos().get("Tarefas").size());
    }

    @Test
    @DisplayName("Só pergunta aos serviços pela própria pessoa (outra pessoa não vê estes itens)")
    void soDaPropriaPessoa() {
        when(tarefaService.listarPorUsuario(99L)).thenReturn(List.of());
        when(disciplinaService.listarPorUsuario(99L)).thenReturn(List.of());
        when(eventoService.listarPorUsuario(99L)).thenReturn(List.of());
        when(anotacaoService.listarPorUsuario(99L)).thenReturn(List.of());
        when(metaService.listarPorUsuario(99L)).thenReturn(List.of());

        assertTrue(busca.buscar(99L, "calculo").getGrupos().isEmpty());
    }
}
