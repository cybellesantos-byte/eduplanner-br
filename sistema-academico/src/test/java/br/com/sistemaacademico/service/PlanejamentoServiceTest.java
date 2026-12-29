package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.AtividadePlanejadaRequest;
import br.com.sistemaacademico.dto.AtividadePlanejadaResponse;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EtapaMarcada;
import br.com.sistemaacademico.dto.EtapaResponse;
import br.com.sistemaacademico.dto.ResultadoDaCopia;
import br.com.sistemaacademico.dto.SemanaPlanejada;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.model.EtapaAtividade;
import br.com.sistemaacademico.model.Evento;
import br.com.sistemaacademico.model.Tarefa;
import br.com.sistemaacademico.repository.AtividadePlanejadaRepository;
import br.com.sistemaacademico.repository.EtapaAtividadeRepository;
import br.com.sistemaacademico.repository.EventoRepository;
import br.com.sistemaacademico.repository.SessaoEstudoRepository;
import br.com.sistemaacademico.repository.TarefaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("PlanejamentoService (a semana, as regras e o dono de cada atividade)")
class PlanejamentoServiceTest {

    /** Quarta-feira: a semana dela vai de 9 a 15 de novembro de 2026. */
    private static final LocalDate QUARTA = LocalDate.of(2026, 11, 11);
    private static final LocalDate SEGUNDA = LocalDate.of(2026, 11, 9);
    private static final LocalDate DOMINGO = LocalDate.of(2026, 11, 15);

    private static final Long ANA = 1L;
    private static final Long CALCULO = 10L;
    private static final Long ALGORITMOS = 11L;

    private AtividadePlanejadaRepository repositorio;
    private EtapaAtividadeRepository etapas;
    private SessaoEstudoRepository sessoes;
    private TarefaRepository tarefaRepository;
    private DisciplinaService disciplinas;
    private EventoRepository eventoRepository;
    private PlanejamentoService servico;

    @BeforeEach
    void preparar() {
        ZoneId recife = ZoneId.of("America/Recife");
        Agora.fixarParaTestes(QUARTA.atTime(12, 0).atZone(recife).toInstant(), recife);

        repositorio = mock(AtividadePlanejadaRepository.class);
        etapas = mock(EtapaAtividadeRepository.class);
        sessoes = mock(SessaoEstudoRepository.class);
        tarefaRepository = mock(TarefaRepository.class);
        disciplinas = mock(DisciplinaService.class);
        eventoRepository = mock(EventoRepository.class);
        servico = new PlanejamentoService(repositorio, etapas, sessoes, tarefaRepository, disciplinas, eventoRepository);

        when(disciplinas.listarPorUsuario(ANA)).thenReturn(List.of(
                disciplina(CALCULO, "Cálculo"), disciplina(ALGORITMOS, "Algoritmos")));
    }

    @AfterEach
    void restaurar() {
        Agora.restaurarRelogio();
    }

    // ------------------------------------------------------------ a semana

    @Test
    @DisplayName("Qualquer dia da semana vira segunda a domingo, inclusive domingo")
    void normalizaASemana() {
        when(repositorio.listarPorPeriodo(ANA, SEGUNDA, DOMINGO)).thenReturn(List.of());

        for (LocalDate dia : new LocalDate[]{SEGUNDA, QUARTA, DOMINGO}) {
            SemanaPlanejada semana = servico.semana(ANA, dia);

            assertEquals(SEGUNDA, semana.getInicio(), "dia " + dia);
            assertEquals(7, semana.getDias().size());
            assertEquals(DOMINGO, semana.getDias().get(6).getDia());
        }

        assertEquals(SEGUNDA.plusWeeks(1), servico.semana(ANA, DOMINGO.plusDays(1)).getInicio(),
                "a segunda seguinte já é outra semana");
    }

    @Test
    @DisplayName("Marca a semana de hoje e o dia de hoje; outra semana não é 'esta semana'")
    void marcaHoje() {
        when(repositorio.listarPorPeriodo(anyLong(), any(), any())).thenReturn(List.of());

        SemanaPlanejada atual = servico.semana(ANA, QUARTA);
        assertTrue(atual.isEstaSemana());
        assertTrue(atual.getDias().get(2).isHoje());
        assertFalse(atual.getDias().get(1).isHoje());

        assertFalse(servico.semana(ANA, QUARTA.plusWeeks(1)).isEstaSemana());
    }

    @Test
    @DisplayName("Agrupa por dia, conta feitas e soma o tempo planejado")
    void somasDaSemana() {
        when(repositorio.listarPorPeriodo(ANA, SEGUNDA, DOMINGO)).thenReturn(List.of(
                atividade(1L, SEGUNDA, "Lista de limites", CALCULO, 60, true),
                atividade(2L, SEGUNDA, "Revisar ordenação", ALGORITMOS, 30, false),
                atividade(3L, QUARTA, "Derivadas", CALCULO, 90, false),
                atividade(4L, DOMINGO, "Sem duração", null, null, true),
                atividade(5L, SEGUNDA, "Exercícios extras", CALCULO, 30, true)));

        SemanaPlanejada semana = servico.semana(ANA, QUARTA);

        // Segunda: 3 atividades, 2 feitas (números diferentes de propósito: contar "não feitas" não pode passar).
        assertEquals(3, semana.getDias().get(0).getTotal());
        assertEquals(2, semana.getDias().get(0).getFeitas());
        assertEquals(67, semana.getDias().get(0).getPercentual());
        assertEquals(0, semana.getDias().get(1).getTotal());
        assertEquals(1, semana.getDias().get(2).getTotal());

        assertEquals(5, semana.getTotal());
        assertEquals(3, semana.getFeitas());
        assertEquals(60, semana.getPercentual());
        assertEquals(210, semana.getMinutos(), "só soma quem informou duração");

        // Cálculo (180 min) vem antes de Algoritmos (30 min); o maior ocupa a barra inteira.
        assertEquals(2, semana.getTempoPorDisciplina().size());
        assertEquals("Cálculo", semana.getTempoPorDisciplina().get(0).nome());
        assertEquals(180, semana.getTempoPorDisciplina().get(0).minutos());
        assertEquals(100, semana.getTempoPorDisciplina().get(0).percentual());
        assertEquals(17, semana.getTempoPorDisciplina().get(1).percentual());
    }

    @Test
    @DisplayName("Semana vazia não divide por zero")
    void semanaVazia() {
        when(repositorio.listarPorPeriodo(ANA, SEGUNDA, DOMINGO)).thenReturn(List.of());

        SemanaPlanejada semana = servico.semana(ANA, QUARTA);

        assertEquals(0, semana.getTotal());
        assertEquals(0, semana.getPercentual());
        assertTrue(semana.getTempoPorDisciplina().isEmpty());
    }

    // ------------------------------------------------------------ cadastrar

    @Test
    @DisplayName("Cadastra com os campos limpos e grava a pessoa como dona")
    void cadastra() {
        when(repositorio.salvar(any())).thenAnswer(i -> {
            AtividadePlanejada a = i.getArgument(0);
            a.setId(99L);
            return a;
        });

        AtividadePlanejadaResponse criada = servico.cadastrar(ANA, pedido("  Estudar limites  ", QUARTA,
                CALCULO, LocalTime.of(14, 0), 90));

        assertEquals(99L, criada.getId());
        assertEquals("Estudar limites", criada.getTitulo());
        assertEquals("Cálculo", criada.getDisciplinaNome());
        assertEquals("14:00 · 1h 30min", criada.getDetalhe());
        assertFalse(criada.isConcluida());
    }

    @Test
    @DisplayName("Rejeita título vazio, título longo demais, dia ausente e duração fora de 1..1440")
    void validacoes() {
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, pedido("   ", QUARTA, null, null, null)));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, pedido(null, QUARTA, null, null, null)));
        assertThrows(ValidationException.class,
                () -> servico.cadastrar(ANA, pedido("x".repeat(121), QUARTA, null, null, null)));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, pedido("Ok", null, null, null, null)));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, pedido("Ok", QUARTA, null, null, 0)));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, pedido("Ok", QUARTA, null, null, 1441)));

        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Aceita os limites: 120 letras, duração 1 e duração 1440")
    void limitesValidos() {
        when(repositorio.salvar(any())).thenAnswer(i -> i.getArgument(0));

        servico.cadastrar(ANA, pedido("x".repeat(120), QUARTA, null, null, 1));
        servico.cadastrar(ANA, pedido("Ok", QUARTA, null, null, 1440));
        servico.cadastrar(ANA, pedido("Ok", QUARTA, null, null, null));
    }

    @Test
    @DisplayName("Disciplina que não é da pessoa é recusada e nada é gravado")
    void disciplinaDeOutraPessoa() {
        assertThrows(ValidationException.class,
                () -> servico.cadastrar(ANA, pedido("Ok", QUARTA, 777L, null, null)));

        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Usuário inválido nem chega ao banco")
    void usuarioInvalido() {
        assertThrows(ValidationException.class, () -> servico.cadastrar(null, pedido("Ok", QUARTA, null, null, null)));
        assertThrows(ValidationException.class, () -> servico.semana(0L, QUARTA));
        assertThrows(ValidationException.class, () -> servico.excluir(1L, -5L));

        verifyNoInteractions(repositorio);
    }

    // ------------------------------------------- editar, mover, excluir, marcar

    @Test
    @DisplayName("Editar pode mover a atividade para outro dia")
    void moveDeDia() {
        AtividadePlanejada existente = atividade(5L, SEGUNDA, "Revisar", null, null, false);
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.of(existente));
        when(repositorio.atualizar(existente)).thenReturn(true);

        AtividadePlanejadaResponse movida = servico.atualizar(5L, ANA, pedido("Revisar", DOMINGO, null, null, null));

        assertEquals(DOMINGO, movida.getDia());
        verify(repositorio).atualizar(existente);
    }

    @Test
    @DisplayName("Passar para outro dia: a atividade que ficou para trás vai para amanhã, sem mexer no resto")
    void moverParaODiaAmanha() {
        AtividadePlanejada existente = atividade(5L, SEGUNDA, "Revisar", null, null, false);
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.of(existente));
        when(repositorio.atualizar(existente)).thenReturn(true);

        AtividadePlanejadaResponse movida =
                servico.moverParaODia(5L, ANA, PlanejamentoService.diaDoAtalho("amanha"));

        assertEquals(QUARTA.plusDays(1), movida.getDia());
        assertEquals("Revisar", movida.getTitulo());
        verify(repositorio).atualizar(existente);
    }

    @Test
    @DisplayName("Passar para outro dia: dia que já passou é recusado e nada é salvo")
    void moverParaODiaPassadoERecusado() {
        AtividadePlanejada existente = atividade(5L, QUARTA, "Revisar", null, null, false);
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.of(existente));

        assertThrows(ValidationException.class, () -> servico.moverParaODia(5L, ANA, SEGUNDA));
        assertThrows(ValidationException.class, () -> servico.moverParaODia(5L, ANA, null));

        verify(repositorio, never()).atualizar(any());
    }

    @Test
    @DisplayName("Passar para o mesmo dia não faz nada; atividade de outra pessoa é 'não encontrada'")
    void moverParaOMesmoDiaEDeOutraPessoa() {
        AtividadePlanejada existente = atividade(5L, QUARTA, "Revisar", null, null, false);
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.of(existente));
        when(repositorio.buscarPorId(6L, ANA)).thenReturn(Optional.empty());

        assertEquals(QUARTA, servico.moverParaODia(5L, ANA, QUARTA).getDia());
        assertThrows(NotFoundException.class, () -> servico.moverParaODia(6L, ANA, DOMINGO));

        verify(repositorio, never()).atualizar(any());
    }

    @Test
    @DisplayName("Atalhos: hoje, amanhã e a próxima segunda-feira (a de hoje não conta); o resto é desconhecido")
    void atalhosDeDia() {
        assertEquals(QUARTA, PlanejamentoService.diaDoAtalho("hoje"));
        assertEquals(LocalDate.of(2026, 11, 12), PlanejamentoService.diaDoAtalho("amanha"));
        assertEquals(LocalDate.of(2026, 11, 16), PlanejamentoService.diaDoAtalho("segunda"));
        assertEquals(null, PlanejamentoService.diaDoAtalho("sexta"));
        assertEquals(null, PlanejamentoService.diaDoAtalho(null));
    }

    @Test
    @DisplayName("O que não é da pessoa (ou não existe) é 'não encontrado' em editar, excluir e marcar")
    void doutraPessoa() {
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.empty());
        when(repositorio.excluir(5L, ANA)).thenReturn(false);
        when(repositorio.marcarConcluida(5L, ANA, true)).thenReturn(false);

        assertThrows(NotFoundException.class, () -> servico.atualizar(5L, ANA, pedido("Ok", QUARTA, null, null, null)));
        assertThrows(NotFoundException.class, () -> servico.excluir(5L, ANA));
        assertThrows(NotFoundException.class, () -> servico.marcarConcluida(5L, ANA, true));
        assertThrows(NotFoundException.class, () -> servico.buscarPorId(5L, ANA));

        verify(repositorio, never()).atualizar(any());
    }

    @Test
    @DisplayName("Marcar como feita grava no repositório e devolve a atividade atualizada")
    void marcaComoFeita() {
        when(repositorio.marcarConcluida(5L, ANA, true)).thenReturn(true);
        when(repositorio.buscarPorId(5L, ANA))
                .thenReturn(Optional.of(atividade(5L, QUARTA, "Revisar", null, null, true)));

        AtividadePlanejadaResponse feita = servico.marcarConcluida(5L, ANA, true);

        assertTrue(feita.isConcluida());
        assertNull(feita.getDisciplinaNome());
        verify(repositorio).marcarConcluida(5L, ANA, true);
    }

    // ----------------------------------------------------------- dia passado

    @Test
    @DisplayName("Não cria atividade num dia que já passou; hoje e o futuro valem")
    void naoCriaNoPassado() {
        when(repositorio.salvar(any())).thenAnswer(i -> i.getArgument(0));

        assertThrows(ValidationException.class,
                () -> servico.cadastrar(ANA, pedido("Ontem", QUARTA.minusDays(1), null, null, null)));
        assertThrows(ValidationException.class,
                () -> servico.cadastrar(ANA, pedido("Segunda", SEGUNDA, null, null, null)));
        verify(repositorio, never()).salvar(any());

        servico.cadastrar(ANA, pedido("Hoje", QUARTA, null, null, null));
        servico.cadastrar(ANA, pedido("Amanhã", QUARTA.plusDays(1), null, null, null));
    }

    @Test
    @DisplayName("Atividade que já está no passado pode ser editada sem mudar o dia, mas não movida para o passado")
    void editarNoPassado() {
        AtividadePlanejada antiga = atividade(7L, SEGUNDA, "Antiga", null, null, false);
        when(repositorio.buscarPorId(7L, ANA)).thenReturn(Optional.of(antiga));
        when(repositorio.atualizar(antiga)).thenReturn(true);

        // mesmo dia (passado): só corrige o título
        assertEquals("Título novo", servico.atualizar(7L, ANA, pedido("Título novo", SEGUNDA, null, null, null)).getTitulo());

        // trocar para outro dia passado: não
        assertThrows(ValidationException.class,
                () -> servico.atualizar(7L, ANA, pedido("Antiga", SEGUNDA.plusDays(1), null, null, null)));

        // mover para hoje ou para o futuro: sim
        assertEquals(QUARTA, servico.atualizar(7L, ANA, pedido("Antiga", QUARTA, null, null, null)).getDia());
    }

    // -------------------------------------------- tempo estudado (cronômetro)

    @Test
    @DisplayName("A atividade mostra quanto já foi estudado nela; sem estudo (ou menos de 1 minuto), nada aparece")
    void semanaTrazOEstudado() {
        when(repositorio.listarPorPeriodo(ANA, SEGUNDA, DOMINGO)).thenReturn(List.of(
                atividade(1L, QUARTA, "Estudou", null, null, false),
                atividade(2L, QUARTA, "Quase nada", null, null, false),
                atividade(3L, QUARTA, "Nunca", null, null, false)));
        when(sessoes.somarEstudadoPorAtividade(eq(ANA), any())).thenReturn(java.util.Map.of(1L, 1500L, 2L, 59L));

        List<AtividadePlanejadaResponse> dia = servico.semana(ANA, QUARTA).getDias().get(2).getAtividades();

        assertEquals(1500, dia.get(0).getEstudadoSeg());
        assertEquals("estudou 25min", dia.get(0).getEstudadoTexto());
        assertNull(dia.get(1).getEstudadoTexto(), "59 segundos não chegam a 1 minuto");
        assertEquals(0, dia.get(2).getEstudadoSeg());
        assertNull(dia.get(2).getEstudadoTexto());
    }

    @Test
    @DisplayName("Horas e minutos: 1h 30min de estudo aparece como 'estudou 1h 30min'")
    void estudadoEmHoras() {
        when(repositorio.listarPorPeriodo(ANA, SEGUNDA, DOMINGO))
                .thenReturn(List.of(atividade(1L, QUARTA, "Longa", null, null, false)));
        when(sessoes.somarEstudadoPorAtividade(eq(ANA), any())).thenReturn(java.util.Map.of(1L, 5400L));

        assertEquals("estudou 1h 30min",
                servico.semana(ANA, QUARTA).getDias().get(2).getAtividades().get(0).getEstudadoTexto());
    }

    // ----------------------------------------------- tarefas ligadas ao planejamento

    private static final Long TAREFA = 500L;

    private Tarefa tarefa(Long id, String titulo, LocalDate entrega, PrioridadeTarefa prioridade,
                          StatusTarefa status, Long disciplinaId, Long dono) {
        Tarefa t = new Tarefa();
        t.setId(id);
        t.setTitulo(titulo);
        t.setDataEntrega(entrega);
        t.setPrioridade(prioridade);
        t.setStatus(status);
        t.setDisciplinaId(disciplinaId);
        t.setUsuarioId(dono);
        return t;
    }

    private AtividadePlanejadaRequest pedidoDaTarefa(Long tarefaId, Long disciplinaId) {
        return new AtividadePlanejadaRequest("Pesquisar", QUARTA, disciplinaId, null, 60, tarefaId);
    }

    @Test
    @DisplayName("Planejar uma tarefa: a atividade nasce ligada a ela, herda a disciplina e mostra a entrega")
    void planejaUmaTarefa() {
        when(tarefaRepository.buscarPorId(TAREFA)).thenReturn(Optional.of(
                tarefa(TAREFA, "Trabalho de Cálculo", LocalDate.of(2026, 11, 20), PrioridadeTarefa.ALTA,
                        StatusTarefa.PENDENTE, CALCULO, ANA)));
        when(repositorio.salvar(any())).thenAnswer(i -> {
            AtividadePlanejada a = i.getArgument(0);
            a.setId(70L);
            return a;
        });

        AtividadePlanejadaResponse criada = servico.cadastrar(ANA, pedidoDaTarefa(TAREFA, null));

        ArgumentCaptor<AtividadePlanejada> gravada = ArgumentCaptor.forClass(AtividadePlanejada.class);
        verify(repositorio).salvar(gravada.capture());

        assertEquals(TAREFA, gravada.getValue().getTarefaId());
        assertEquals(CALCULO, gravada.getValue().getDisciplinaId(), "herda a disciplina da tarefa");
        assertTrue(criada.isDaTarefa());
        assertEquals(TAREFA, criada.getTarefaId());
        assertEquals("entrega 20/11", criada.getTarefaPrazoTexto());
        assertEquals("Cálculo", criada.getDisciplinaNome());
    }

    @Test
    @DisplayName("Se a pessoa escolheu uma disciplina, ela vale mais do que a da tarefa")
    void disciplinaEscolhidaVenceADaTarefa() {
        when(tarefaRepository.buscarPorId(TAREFA)).thenReturn(Optional.of(
                tarefa(TAREFA, "Trabalho", LocalDate.of(2026, 11, 20), PrioridadeTarefa.MEDIA,
                        StatusTarefa.PENDENTE, CALCULO, ANA)));
        when(repositorio.salvar(any())).thenAnswer(i -> i.getArgument(0));

        servico.cadastrar(ANA, pedidoDaTarefa(TAREFA, ALGORITMOS));

        ArgumentCaptor<AtividadePlanejada> gravada = ArgumentCaptor.forClass(AtividadePlanejada.class);
        verify(repositorio).salvar(gravada.capture());
        assertEquals(ALGORITMOS, gravada.getValue().getDisciplinaId());
    }

    @Test
    @DisplayName("Tarefa de outra pessoa ou inexistente é 'inválida'; tarefa já concluída é recusada; nada é gravado")
    void tarefaInvalidaOuConcluida() {
        when(tarefaRepository.buscarPorId(TAREFA)).thenReturn(Optional.of(
                tarefa(TAREFA, "Da Bia", LocalDate.of(2026, 11, 20), PrioridadeTarefa.MEDIA, StatusTarefa.PENDENTE, null, 99L)));
        when(tarefaRepository.buscarPorId(404L)).thenReturn(Optional.empty());

        assertEquals("Tarefa inválida.",
                assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, pedidoDaTarefa(TAREFA, null))).getMessage());
        assertEquals("Tarefa inválida.",
                assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, pedidoDaTarefa(404L, null))).getMessage());

        when(tarefaRepository.buscarPorId(TAREFA)).thenReturn(Optional.of(
                tarefa(TAREFA, "Pronta", LocalDate.of(2026, 11, 20), PrioridadeTarefa.MEDIA, StatusTarefa.CONCLUIDA, null, ANA)));

        assertEquals("Essa tarefa já está concluída.",
                assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, pedidoDaTarefa(TAREFA, null))).getMessage());

        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("A regra do dia passado continua valendo ao planejar uma tarefa (e a tarefa nem é consultada)")
    void planejarTarefaNoPassado() {
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA,
                new AtividadePlanejadaRequest("Pesquisar", SEGUNDA, null, null, null, TAREFA)));

        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Atividade comum (sem tarefa) nem consulta as tarefas")
    void semTarefaNaoConsultaTarefas() {
        when(repositorio.salvar(any())).thenAnswer(i -> i.getArgument(0));

        AtividadePlanejadaResponse criada = servico.cadastrar(ANA, pedido("Estudar", QUARTA, null, null, null));

        assertFalse(criada.isDaTarefa());
        assertNull(criada.getTarefaPrazoTexto());
        verifyNoInteractions(tarefaRepository);
    }

    @Test
    @DisplayName("Editar a atividade NÃO perde a ligação com a tarefa")
    void editarMantemATarefa() {
        AtividadePlanejada existente = atividade(5L, QUARTA, "Pesquisar", null, null, false);
        existente.setTarefaId(TAREFA);
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.of(existente));
        when(repositorio.atualizar(existente)).thenReturn(true);
        when(tarefaRepository.buscarPorId(TAREFA)).thenReturn(Optional.of(
                tarefa(TAREFA, "Trabalho", LocalDate.of(2026, 11, 20), PrioridadeTarefa.ALTA, StatusTarefa.PENDENTE, null, ANA)));

        AtividadePlanejadaResponse editada = servico.atualizar(5L, ANA, pedido("Pesquisar mais", QUARTA, null, null, null));

        assertEquals(TAREFA, existente.getTarefaId());
        assertTrue(editada.isDaTarefa());
        assertEquals("Pesquisar mais", editada.getTitulo());
    }

    @Test
    @DisplayName("Copiar a semana anterior copia as atividades como atividades comuns (sem ligar à tarefa)")
    void copiaNaoLigaATarefa() {
        AtividadePlanejada daTarefa = atividade(101L, LocalDate.of(2026, 11, 4), "Pesquisar", null, 30, false);
        daTarefa.setTarefaId(TAREFA);
        when(repositorio.listarPorPeriodo(ANA, LocalDate.of(2026, 11, 2), LocalDate.of(2026, 11, 8))).thenReturn(List.of(daTarefa));
        when(repositorio.salvar(any())).thenAnswer(i -> {
            AtividadePlanejada a = i.getArgument(0);
            a.setId(500L);
            return a;
        });

        servico.copiarSemanaAnterior(ANA, QUARTA);

        ArgumentCaptor<AtividadePlanejada> nova = ArgumentCaptor.forClass(AtividadePlanejada.class);
        verify(repositorio).salvar(nova.capture());
        assertNull(nova.getValue().getTarefaId());
    }

    // ---------------------------------------------------------- prazos na semana

    @Test
    @DisplayName("A semana traz, em cada dia, as tarefas PENDENTES que vencem nele (alta prioridade primeiro)")
    void prazosNaSemana() {
        when(tarefaRepository.listarPorUsuarioId(ANA)).thenReturn(List.of(
                tarefa(1L, "Zebra", QUARTA, PrioridadeTarefa.BAIXA, StatusTarefa.PENDENTE, null, ANA),
                tarefa(2L, "Importante", QUARTA, PrioridadeTarefa.ALTA, StatusTarefa.EM_ANDAMENTO, CALCULO, ANA),
                tarefa(3L, "Média A", QUARTA, PrioridadeTarefa.MEDIA, StatusTarefa.PENDENTE, null, ANA),
                tarefa(4L, "Já feita", QUARTA, PrioridadeTarefa.ALTA, StatusTarefa.CONCLUIDA, null, ANA),
                tarefa(5L, "Semana seguinte", DOMINGO.plusDays(1), PrioridadeTarefa.ALTA, StatusTarefa.PENDENTE, null, ANA),
                tarefa(6L, "Semana anterior", SEGUNDA.minusDays(1), PrioridadeTarefa.ALTA, StatusTarefa.PENDENTE, null, ANA),
                tarefa(7L, "Domingo", DOMINGO, PrioridadeTarefa.MEDIA, StatusTarefa.PENDENTE, ALGORITMOS, ANA)));

        SemanaPlanejada semana = servico.semana(ANA, QUARTA);

        var quarta = semana.getDias().get(2);
        assertEquals(3, quarta.getTotalPrazos());
        assertEquals(List.of("Importante", "Média A", "Zebra"),
                quarta.getPrazos().stream().map(p -> p.titulo()).toList(), "alta, média, baixa");
        assertEquals("Cálculo", quarta.getPrazos().get(0).disciplinaNome());
        assertEquals(4, quarta.getPrazos().get(0).cor(), "10 % 6");
        assertEquals("Alta", quarta.getPrazos().get(0).prioridadeTexto());
        assertEquals("red", quarta.getPrazos().get(0).prioridadeClasse());

        assertEquals(1, semana.getDias().get(6).getTotalPrazos(), "o domingo tem o da disciplina Algoritmos");
        assertEquals(0, semana.getDias().get(0).getTotalPrazos());
        assertTrue(semana.getDias().get(1).getPrazos().isEmpty());
    }

    @Test
    @DisplayName("Prazo atrasado (dia que já passou) é marcado, e a tarefa já planejada mostra o dia da atividade")
    void prazoAtrasadoEPlanejado() {
        when(tarefaRepository.listarPorUsuarioId(ANA)).thenReturn(List.of(
                tarefa(1L, "Atrasada", SEGUNDA, PrioridadeTarefa.MEDIA, StatusTarefa.PENDENTE, null, ANA),
                tarefa(2L, "No futuro", DOMINGO, PrioridadeTarefa.MEDIA, StatusTarefa.PENDENTE, null, ANA)));
        when(repositorio.proximoDiaPorTarefa(eq(ANA), any())).thenReturn(Map.of(2L, QUARTA.plusDays(1)));

        SemanaPlanejada semana = servico.semana(ANA, QUARTA);

        var atrasada = semana.getDias().get(0).getPrazos().get(0);
        assertTrue(atrasada.atrasada(), "segunda-feira já passou (hoje é quarta)");
        assertFalse(atrasada.jaPlanejada());

        var futura = semana.getDias().get(6).getPrazos().get(0);
        assertFalse(futura.atrasada());
        assertTrue(futura.jaPlanejada());
        assertEquals("12/11", futura.planejadaParaTexto());
    }

    @Test
    @DisplayName("Sem tarefas vencendo na semana: nenhum prazo e nenhuma consulta de 'planejada'")
    void semPrazos() {
        when(tarefaRepository.listarPorUsuarioId(ANA)).thenReturn(List.of(
                tarefa(1L, "Longe", LocalDate.of(2027, 1, 1), PrioridadeTarefa.ALTA, StatusTarefa.PENDENTE, null, ANA)));

        SemanaPlanejada semana = servico.semana(ANA, QUARTA);

        assertTrue(semana.getDias().stream().allMatch(d -> d.getPrazos().isEmpty()));
        verify(repositorio, never()).proximoDiaPorTarefa(anyLong(), any());
    }

    // ---------------------------------------------------------- eventos na semana

    @Test
    @DisplayName("Os eventos da Agenda aparecem no dia deles, em ordem de hora; os de fora da semana não")
    void eventosNaSemana() {
        when(eventoRepository.listarPorUsuario(ANA)).thenReturn(List.of(
                evento(1L, "Seminário", QUARTA.atTime(14, 0)),
                evento(2L, "Prova de Cálculo", QUARTA.atTime(8, 0)),
                evento(3L, "Fim do domingo", DOMINGO.atTime(23, 59)),
                evento(4L, "Começo da segunda", SEGUNDA.atStartOfDay()),
                evento(5L, "Domingo anterior", SEGUNDA.minusDays(1).atTime(23, 59)),
                evento(6L, "Próxima segunda", SEGUNDA.plusWeeks(1).atStartOfDay())));

        SemanaPlanejada semana = servico.semana(ANA, QUARTA);

        var quarta = semana.getDias().get(2);
        assertEquals(List.of("Prova de Cálculo", "Seminário"),
                quarta.getEventos().stream().map(e -> e.getTitulo()).toList(), "ordem de hora");
        assertEquals(2, quarta.getTotalEventos());

        assertEquals(List.of("Começo da segunda"),
                semana.getDias().get(0).getEventos().stream().map(e -> e.getTitulo()).toList());
        assertEquals(List.of("Fim do domingo"),
                semana.getDias().get(6).getEventos().stream().map(e -> e.getTitulo()).toList());

        assertEquals(4, semana.getDias().stream().mapToInt(d -> d.getTotalEventos()).sum(),
                "o domingo anterior e a próxima segunda ficam de fora");
        assertEquals(0, semana.getTotal(), "evento não conta como atividade planejada");
    }

    @Test
    @DisplayName("Só os eventos da própria pessoa são consultados")
    void eventosSoDaPessoa() {
        servico.semana(ANA, QUARTA);

        verify(eventoRepository).listarPorUsuario(ANA);
    }

    private static Evento evento(Long id, String titulo, LocalDateTime quando) {
        return new Evento(id, ANA, titulo, null, "PROVA", quando);
    }

    @Test
    @DisplayName("Na semana, a atividade ligada mostra 'entrega dd/MM' ou 'tarefa concluída'")
    void atividadeMostraAEntrega() {
        AtividadePlanejada pendente = atividade(1L, QUARTA, "Pesquisar", null, null, false);
        pendente.setTarefaId(1L);
        AtividadePlanejada concluida = atividade(2L, QUARTA, "Escrever", null, null, false);
        concluida.setTarefaId(2L);
        AtividadePlanejada comum = atividade(3L, QUARTA, "Revisar", null, null, false);

        when(repositorio.listarPorPeriodo(ANA, LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 15)))
                .thenReturn(List.of(pendente, concluida, comum));
        when(tarefaRepository.listarPorUsuarioId(ANA)).thenReturn(List.of(
                tarefa(1L, "T1", LocalDate.of(2026, 11, 20), PrioridadeTarefa.MEDIA, StatusTarefa.PENDENTE, null, ANA),
                tarefa(2L, "T2", LocalDate.of(2026, 11, 21), PrioridadeTarefa.MEDIA, StatusTarefa.CONCLUIDA, null, ANA)));

        var atividades = servico.semana(ANA, QUARTA).getDias().get(2).getAtividades();

        assertEquals("entrega 20/11", atividades.get(0).getTarefaPrazoTexto());
        assertEquals("tarefa concluída", atividades.get(1).getTarefaPrazoTexto());
        assertNull(atividades.get(2).getTarefaPrazoTexto());
        assertFalse(atividades.get(2).isDaTarefa());
    }

    @Test
    @DisplayName("A tela de Tarefas pergunta quais já foram planejadas (vem do banco, só da pessoa)")
    void planejadasPorTarefa() {
        when(repositorio.proximoDiaPorTarefa(ANA, List.of(1L, 2L))).thenReturn(Map.of(1L, QUARTA));

        assertEquals(Map.of(1L, QUARTA), servico.planejadasPorTarefa(ANA, List.of(1L, 2L)));
        assertThrows(ValidationException.class, () -> servico.planejadasPorTarefa(0L, List.of(1L)));
    }

    // ---------------------------------------------------------------- etapas

    @Test
    @DisplayName("A semana traz as etapas de cada atividade, com a contagem 'x de y etapas'")
    void semanaTrazEtapas() {
        when(repositorio.listarPorPeriodo(ANA, SEGUNDA, DOMINGO))
                .thenReturn(List.of(atividade(1L, QUARTA, "Estudar", null, null, false)));
        when(etapas.listarPorAtividades(eq(ANA), any())).thenReturn(List.of(
                etapa(10L, 1L, "Ler o capítulo", true), etapa(11L, 1L, "Fazer exercícios", false)));

        AtividadePlanejadaResponse estudar = servico.semana(ANA, QUARTA).getDias().get(2).getAtividades().get(0);

        assertEquals(2, estudar.getEtapasTotal());
        assertEquals(1, estudar.getEtapasFeitas());
        assertEquals("1 de 2 etapas", estudar.getEtapasTexto());
        assertFalse(estudar.isConcluida(), "etapa feita não conclui a atividade");
    }

    @Test
    @DisplayName("Adiciona a etapa na atividade da pessoa, com o título limpo")
    void adicionaEtapa() {
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.of(atividade(5L, QUARTA, "Estudar", null, null, false)));
        when(etapas.salvar(any())).thenAnswer(i -> {
            EtapaAtividade e = i.getArgument(0);
            e.setId(77L);
            return e;
        });

        EtapaResponse criada = servico.adicionarEtapa(5L, ANA, "  Revisar  ");

        assertEquals(77L, criada.id());
        assertEquals("Revisar", criada.titulo());
        assertFalse(criada.concluida());
    }

    @Test
    @DisplayName("Etapa: título vazio, título longo e mais de 20 etapas são recusados")
    void validacoesDaEtapa() {
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.of(atividade(5L, QUARTA, "Estudar", null, null, false)));
        when(etapas.contarDaAtividade(5L, ANA)).thenReturn(0);

        assertThrows(ValidationException.class, () -> servico.adicionarEtapa(5L, ANA, "   "));
        assertThrows(ValidationException.class, () -> servico.adicionarEtapa(5L, ANA, null));
        assertThrows(ValidationException.class, () -> servico.adicionarEtapa(5L, ANA, "x".repeat(121)));

        when(etapas.contarDaAtividade(5L, ANA)).thenReturn(20);
        assertThrows(ValidationException.class, () -> servico.adicionarEtapa(5L, ANA, "Mais uma"));

        verify(etapas, never()).salvar(any());
    }

    @Test
    @DisplayName("Não dá para acrescentar etapa na atividade de outra pessoa")
    void etapaEmAtividadeDeOutraPessoa() {
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> servico.adicionarEtapa(5L, ANA, "Invasão"));

        verify(etapas, never()).salvar(any());
    }

    @Test
    @DisplayName("Marcar uma etapa devolve a contagem nova e não mexe na atividade")
    void marcaEtapa() {
        when(etapas.marcarConcluida(10L, ANA, true)).thenReturn(true);
        when(etapas.buscarPorId(10L, ANA)).thenReturn(Optional.of(etapa(10L, 1L, "Ler", true)));
        when(etapas.listarPorAtividades(ANA, List.of(1L))).thenReturn(List.of(
                etapa(10L, 1L, "Ler", true), etapa(11L, 1L, "Fazer", true), etapa(12L, 1L, "Revisar", false)));

        EtapaMarcada marcada = servico.marcarEtapa(10L, ANA, true);

        assertEquals(1L, marcada.atividadeId());
        assertTrue(marcada.concluida());
        assertEquals(2, marcada.etapasFeitas());
        assertEquals(3, marcada.etapasTotal());
        verify(repositorio, never()).marcarConcluida(anyLong(), anyLong(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    @DisplayName("Etapa que não é da pessoa (ou não existe) é 'não encontrada' ao marcar e ao excluir")
    void etapaDeOutraPessoa() {
        when(etapas.marcarConcluida(10L, ANA, true)).thenReturn(false);
        when(etapas.buscarPorId(10L, ANA)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> servico.marcarEtapa(10L, ANA, true));
        assertThrows(NotFoundException.class, () -> servico.excluirEtapa(10L, ANA));

        verify(etapas, never()).excluir(anyLong(), anyLong());
    }

    @Test
    @DisplayName("Excluir a etapa devolve a atividade dela, para a tela voltar ao lugar certo")
    void excluiEtapa() {
        when(etapas.buscarPorId(10L, ANA)).thenReturn(Optional.of(etapa(10L, 4L, "Ler", false)));
        when(etapas.excluir(10L, ANA)).thenReturn(true);

        assertEquals(4L, servico.excluirEtapa(10L, ANA));
    }

    // -------------------------------------------------------- ordem do dia

    private List<AtividadePlanejada> diaParaReordenar() {
        AtividadePlanejada comHorario = atividade(3L, QUARTA, "Aula", null, null, false);
        comHorario.setHoraInicio(LocalTime.of(9, 0));

        // Na ordem em que o banco devolve: quem tem horário primeiro, depois os sem horário.
        return List.of(
                comHorario,
                atividade(1L, QUARTA, "A", null, null, false),
                atividade(2L, QUARTA, "B", null, null, false),
                atividade(4L, QUARTA, "D", null, null, false));
    }

    @Test
    @DisplayName("Subir e descer trocam a atividade com a vizinha SEM horário; as com horário não entram na conta")
    void moveParaCimaEParaBaixo() {
        when(repositorio.listarPorPeriodo(ANA, QUARTA, QUARTA)).thenReturn(diaParaReordenar());
        when(repositorio.buscarPorId(2L, ANA)).thenReturn(Optional.of(atividade(2L, QUARTA, "B", null, null, false)));

        assertEquals(QUARTA, servico.mover(2L, ANA, true));
        verify(repositorio).definirOrdem(ANA, List.of(2L, 1L, 4L));

        servico.mover(2L, ANA, false);
        verify(repositorio).definirOrdem(ANA, List.of(1L, 4L, 2L));
    }

    @Test
    @DisplayName("Na ponta da lista não há para onde ir: nada é gravado")
    void naPontaNaoFazNada() {
        when(repositorio.listarPorPeriodo(ANA, QUARTA, QUARTA)).thenReturn(diaParaReordenar());
        when(repositorio.buscarPorId(1L, ANA)).thenReturn(Optional.of(atividade(1L, QUARTA, "A", null, null, false)));
        when(repositorio.buscarPorId(4L, ANA)).thenReturn(Optional.of(atividade(4L, QUARTA, "D", null, null, false)));

        servico.mover(1L, ANA, true);
        servico.mover(4L, ANA, false);

        verify(repositorio, never()).definirOrdem(anyLong(), any());
    }

    @Test
    @DisplayName("Atividade com horário não muda de lugar, e a de outra pessoa é 'não encontrada'")
    void moverRecusa() {
        AtividadePlanejada comHorario = atividade(3L, QUARTA, "Aula", null, null, false);
        comHorario.setHoraInicio(LocalTime.of(9, 0));
        when(repositorio.buscarPorId(3L, ANA)).thenReturn(Optional.of(comHorario));
        when(repositorio.buscarPorId(9L, ANA)).thenReturn(Optional.empty());

        assertThrows(ValidationException.class, () -> servico.mover(3L, ANA, true));
        assertThrows(NotFoundException.class, () -> servico.mover(9L, ANA, true));

        verify(repositorio, never()).definirOrdem(anyLong(), any());
    }

    // ------------------------------------------------ copiar semana anterior

    private static final LocalDate ORIGEM = LocalDate.of(2026, 11, 2);

    @Test
    @DisplayName("Copia para a semana de agora: pula o dia que já passou, não repete o que já existe e leva as etapas desmarcadas")
    void copiaASemanaAnterior() {
        // hoje = quarta 11/11; a semana de destino é 9 a 15; a de origem, 2 a 8.
        AtividadePlanejada passada = atividade(101L, ORIGEM, "Passada", null, 30, false);                      // vira seg 9: já passou
        AtividadePlanejada quarta = atividade(102L, ORIGEM.plusDays(2), "Quarta", CALCULO, 60, true);          // vira qua 11
        quarta.setHoraInicio(LocalTime.of(14, 0));
        AtividadePlanejada domingo = atividade(103L, ORIGEM.plusDays(6), "Domingo", null, null, false);        // vira dom 15: já existe

        when(repositorio.listarPorPeriodo(ANA, ORIGEM, ORIGEM.plusDays(6))).thenReturn(List.of(passada, quarta, domingo));
        when(repositorio.listarPorPeriodo(ANA, SEGUNDA, DOMINGO))
                .thenReturn(List.of(atividade(900L, DOMINGO, "domingo ", null, null, false)));
        when(etapas.listarPorAtividades(eq(ANA), any())).thenReturn(List.of(
                etapa(1L, 102L, "Ler o capítulo", true), etapa(2L, 102L, "Fazer exercícios", false)));
        when(repositorio.salvar(any())).thenAnswer(i -> {
            AtividadePlanejada a = i.getArgument(0);
            a.setId(500L);
            return a;
        });

        ResultadoDaCopia resultado = servico.copiarSemanaAnterior(ANA, QUARTA);

        assertEquals(1, resultado.copiadas());
        assertEquals(1, resultado.puladasPorPassado());
        assertEquals(1, resultado.jaExistiam());
        assertEquals("1 atividade copiada. 1 pulada porque o dia já passou. 1 já existia e não foi repetida.",
                resultado.getMensagem());

        ArgumentCaptor<AtividadePlanejada> nova = ArgumentCaptor.forClass(AtividadePlanejada.class);
        verify(repositorio, times(1)).salvar(nova.capture());
        assertEquals(QUARTA, nova.getValue().getDia(), "mesmo dia da semana, uma semana depois");
        assertEquals("Quarta", nova.getValue().getTitulo());
        assertEquals(CALCULO, nova.getValue().getDisciplinaId());
        assertEquals(LocalTime.of(14, 0), nova.getValue().getHoraInicio());
        assertEquals(60, nova.getValue().getDuracaoMin());
        assertFalse(nova.getValue().isConcluida(), "a cópia nunca vem como feita");
        assertNull(nova.getValue().getTarefaId());

        ArgumentCaptor<EtapaAtividade> copias = ArgumentCaptor.forClass(EtapaAtividade.class);
        verify(etapas, times(2)).salvar(copias.capture());
        assertEquals(List.of("Ler o capítulo", "Fazer exercícios"),
                copias.getAllValues().stream().map(EtapaAtividade::getTitulo).toList());
        assertTrue(copias.getAllValues().stream().noneMatch(EtapaAtividade::isConcluida), "etapas voltam desmarcadas");
        assertTrue(copias.getAllValues().stream().allMatch(e -> e.getAtividadeId().equals(500L)));
    }

    @Test
    @DisplayName("Semana anterior vazia: avisa e não grava nada")
    void copiaDeSemanaVazia() {
        when(repositorio.listarPorPeriodo(ANA, ORIGEM, ORIGEM.plusDays(6))).thenReturn(List.of());

        ResultadoDaCopia resultado = servico.copiarSemanaAnterior(ANA, QUARTA);

        assertTrue(resultado.origemVazia());
        assertEquals("A semana anterior não tem nenhuma atividade para copiar.", resultado.getMensagem());
        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Qualquer dia da semana de destino serve (inclusive domingo) e as frases ficam no singular e no plural")
    void copiaDeQualquerDiaEFrases() {
        assertEquals("Nenhuma atividade copiada. 2 puladas porque o dia já passou.",
                new ResultadoDaCopia(false, 0, 2, 0).getMensagem());
        assertEquals("3 atividades copiadas. 2 já existiam e não foram repetidas.",
                new ResultadoDaCopia(false, 3, 0, 2).getMensagem());

        when(repositorio.listarPorPeriodo(ANA, ORIGEM, ORIGEM.plusDays(6))).thenReturn(List.of());

        assertTrue(servico.copiarSemanaAnterior(ANA, DOMINGO).origemVazia());
    }

    // --------------------------------------------------------------- apoio

    private static AtividadePlanejadaRequest pedido(String titulo, LocalDate dia, Long disciplinaId,
                                                    LocalTime hora, Integer duracao) {
        return new AtividadePlanejadaRequest(titulo, dia, disciplinaId, hora, duracao);
    }

    private static AtividadePlanejada atividade(Long id, LocalDate dia, String titulo, Long disciplinaId,
                                                Integer duracao, boolean concluida) {
        AtividadePlanejada a = new AtividadePlanejada();
        a.setId(id);
        a.setUsuarioId(ANA);
        a.setDia(dia);
        a.setTitulo(titulo);
        a.setDisciplinaId(disciplinaId);
        a.setDuracaoMin(duracao);
        a.setConcluida(concluida);
        return a;
    }

    private static EtapaAtividade etapa(Long id, Long atividadeId, String titulo, boolean concluida) {
        EtapaAtividade e = new EtapaAtividade();
        e.setId(id);
        e.setUsuarioId(ANA);
        e.setAtividadeId(atividadeId);
        e.setTitulo(titulo);
        e.setConcluida(concluida);
        return e;
    }

    private static DisciplinaResponse disciplina(Long id, String nome) {
        return new DisciplinaResponse(id, nome, "Prof", 60, 30, 0, 100.0, null, null);
    }
}
