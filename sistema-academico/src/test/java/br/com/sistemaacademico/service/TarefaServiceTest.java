package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.TarefaRequest;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.model.Tarefa;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import br.com.sistemaacademico.repository.TarefaRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes unitários do TarefaService")
class TarefaServiceTest {

    @Mock
    private TarefaRepository tarefaRepository;

    @Mock
    private DisciplinaRepository disciplinaRepository;

    @InjectMocks
    private TarefaService tarefaService;

    private static final Long TAREFA_ID = 1L;
    private static final Long USUARIO_ID = 10L;
    private static final Long OUTRO_USUARIO_ID = 99L;
    private static final Long DISCIPLINA_ID = 5L;

    private static final String TITULO = "Estudar para a prova";
    private static final String DESCRICAO = "Revisar os conteúdos da unidade.";
    /**
     * O "hoje" dos testes é FIXO, ao meio-dia em Recife. Antes, o teste usava HOJE (fuso da
     * máquina) e o sistema usa Agora.hoje() (fuso de Recife): no CI, que roda em UTC, entre 21h e
     * meia-noite de Recife os dois "hojes" eram dias diferentes e a tarefa vencida não aparecia atrasada.
     */
    private static final ZoneId RECIFE = ZoneId.of("America/Recife");
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 18);

    private static final LocalDate DATA_ENTREGA = HOJE.plusDays(2);

    @BeforeEach
    void fixarRelogio() {
        Agora.fixarParaTestes(HOJE.atTime(12, 0).atZone(RECIFE).toInstant(), RECIFE);
    }

    @AfterEach
    void restaurarRelogio() {
        Agora.restaurarRelogio();
    }

    @Test
    @DisplayName("Deve cadastrar tarefa quando dados forem válidos")
    void deveCadastrarTarefaQuandoDadosForemValidos() {
        mockarDisciplinaValida();
        mockarSalvarTarefa(criarTarefaValida());

        TarefaResponse response =
                tarefaService.cadastrar(criarRequestValido(), USUARIO_ID);

        assertEquals(TAREFA_ID, response.getId());
        assertEquals(TITULO, response.getTitulo());
        assertEquals(DESCRICAO, response.getDescricao());
        assertEquals(DATA_ENTREGA, response.getDataEntrega());
        assertEquals(PrioridadeTarefa.ALTA, response.getPrioridade());
        assertEquals(StatusTarefa.PENDENTE, response.getStatus());
        assertEquals(DISCIPLINA_ID, response.getDisciplinaId());

        verify(disciplinaRepository, times(1)).buscarPorId(DISCIPLINA_ID);
        verify(tarefaRepository, times(1)).salvar(any(Tarefa.class));
    }

    @Test
    @DisplayName("Deve salvar tarefa com usuário autenticado")
    void deveSalvarTarefaComUsuarioAutenticado() {
        mockarDisciplinaValida();
        mockarSalvarTarefa(criarTarefaValida());

        tarefaService.cadastrar(criarRequestValido(), USUARIO_ID);

        ArgumentCaptor<Tarefa> captor = ArgumentCaptor.forClass(Tarefa.class);
        verify(tarefaRepository).salvar(captor.capture());

        Tarefa tarefaCapturada = captor.getValue();

        assertEquals(TITULO, tarefaCapturada.getTitulo());
        assertEquals(DESCRICAO, tarefaCapturada.getDescricao());
        assertEquals(DATA_ENTREGA, tarefaCapturada.getDataEntrega());
        assertEquals(PrioridadeTarefa.ALTA, tarefaCapturada.getPrioridade());
        assertEquals(StatusTarefa.PENDENTE, tarefaCapturada.getStatus());
        assertEquals(USUARIO_ID, tarefaCapturada.getUsuarioId());
        assertEquals(DISCIPLINA_ID, tarefaCapturada.getDisciplinaId());
    }

    @Test
    @DisplayName("Deve cadastrar tarefa sem disciplina quando disciplinaId for nulo")
    void deveCadastrarTarefaSemDisciplinaQuandoDisciplinaIdForNulo() {
        mockarSalvarTarefa(criarTarefaSemDisciplina());

        TarefaResponse response =
                tarefaService.cadastrar(criarRequestSemDisciplina(), USUARIO_ID);

        assertEquals(TAREFA_ID, response.getId());
        assertNull(response.getDisciplinaId());

        verifyNoInteractions(disciplinaRepository);
        verify(tarefaRepository, times(1)).salvar(any(Tarefa.class));
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com usuário inválido")
    void deveLancarValidationExceptionAoCadastrarComUsuarioInvalido() {
        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.cadastrar(criarRequestValido(), null)
        );

        assertEquals("Usuário autenticado é obrigatório.", exception.getMessage());

        verifyNoInteractions(tarefaRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com request inválido")
    void deveLancarValidationExceptionAoCadastrarComRequestInvalido() {
        TarefaRequest request = new TarefaRequest(
                "",
                DESCRICAO,
                DATA_ENTREGA,
                "ALTA",
                null,
                DISCIPLINA_ID
        );

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.cadastrar(request, USUARIO_ID)
        );

        assertEquals("Título da tarefa é obrigatório.", exception.getMessage());

        verifyNoInteractions(tarefaRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com disciplina inexistente")
    void deveLancarValidationExceptionAoCadastrarComDisciplinaInexistente() {
        mockarDisciplinaInexistente();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.cadastrar(criarRequestValido(), USUARIO_ID)
        );

        assertEquals("Disciplina informada não encontrada.", exception.getMessage());

        verify(disciplinaRepository, times(1)).buscarPorId(DISCIPLINA_ID);
        verifyNoInteractions(tarefaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com disciplina de outro usuário")
    void deveLancarValidationExceptionAoCadastrarComDisciplinaDeOutroUsuario() {
        mockarDisciplinaDeOutroUsuario();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.cadastrar(criarRequestValido(), USUARIO_ID)
        );

        assertEquals(
                "Disciplina informada não encontrada.",
                exception.getMessage()
        );

        verify(disciplinaRepository, times(1)).buscarPorId(DISCIPLINA_ID);
        verifyNoInteractions(tarefaRepository);
    }

    @Test
    @DisplayName("Deve listar tarefas do usuário")
    void deveListarTarefasDoUsuario() {
        mockarListagemPorUsuario(criarTarefaValida());

        List<TarefaResponse> respostas =
                tarefaService.listarPorUsuario(USUARIO_ID);

        assertEquals(1, respostas.size());
        assertEquals(TAREFA_ID, respostas.get(0).getId());
        assertEquals(TITULO, respostas.get(0).getTitulo());

        verify(tarefaRepository, times(1)).listarPorUsuarioId(USUARIO_ID);
    }

    @Test
    @DisplayName("Deve retornar lista vazia ao listar tarefas do usuário sem tarefas")
    void deveRetornarListaVaziaAoListarTarefasDoUsuarioSemTarefas() {
        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of());

        List<TarefaResponse> respostas =
                tarefaService.listarPorUsuario(USUARIO_ID);

        assertTrue(respostas.isEmpty());

        verify(tarefaRepository, times(1)).listarPorUsuarioId(USUARIO_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao listar com usuário inválido")
    void deveLancarValidationExceptionAoListarComUsuarioInvalido() {
        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.listarPorUsuario(0L)
        );

        assertEquals("Usuário autenticado é obrigatório.", exception.getMessage());

        verifyNoInteractions(tarefaRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve listar tarefas por disciplina quando disciplina pertencer ao usuário")
    void deveListarTarefasPorDisciplinaQuandoDisciplinaPertencerAoUsuario() {
        mockarDisciplinaValida();
        mockarListagemPorDisciplina(criarTarefaValida());

        List<TarefaResponse> respostas =
                tarefaService.listarPorDisciplina(DISCIPLINA_ID, USUARIO_ID);

        assertEquals(1, respostas.size());
        assertEquals(TAREFA_ID, respostas.get(0).getId());
        assertEquals(DISCIPLINA_ID, respostas.get(0).getDisciplinaId());

        verify(disciplinaRepository, times(1)).buscarPorId(DISCIPLINA_ID);
        verify(tarefaRepository, times(1)).listarPorDisciplinaId(DISCIPLINA_ID);
    }

    @Test
    @DisplayName("Deve retornar lista vazia ao listar tarefas de disciplina sem tarefas")
    void deveRetornarListaVaziaAoListarTarefasDeDisciplinaSemTarefas() {
        mockarDisciplinaValida();

        when(tarefaRepository.listarPorDisciplinaId(DISCIPLINA_ID))
                .thenReturn(List.of());

        List<TarefaResponse> respostas =
                tarefaService.listarPorDisciplina(DISCIPLINA_ID, USUARIO_ID);

        assertTrue(respostas.isEmpty());

        verify(disciplinaRepository, times(1)).buscarPorId(DISCIPLINA_ID);
        verify(tarefaRepository, times(1)).listarPorDisciplinaId(DISCIPLINA_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao listar por disciplina com usuário inválido")
    void deveLancarValidationExceptionAoListarPorDisciplinaComUsuarioInvalido() {
        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.listarPorDisciplina(DISCIPLINA_ID, null)
        );

        assertEquals("Usuário autenticado é obrigatório.", exception.getMessage());

        verifyNoInteractions(tarefaRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao listar por disciplina com ID inválido")
    void deveLancarValidationExceptionAoListarPorDisciplinaComIdInvalido() {
        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.listarPorDisciplina(0L, USUARIO_ID)
        );

        assertEquals("ID da disciplina é obrigatório.", exception.getMessage());

        verifyNoInteractions(tarefaRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao listar tarefas de disciplina de outro usuário")
    void deveLancarValidationExceptionAoListarTarefasDeDisciplinaDeOutroUsuario() {
        mockarDisciplinaDeOutroUsuario();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.listarPorDisciplina(DISCIPLINA_ID, USUARIO_ID)
        );

        assertEquals(
                "Disciplina informada não encontrada.",
                exception.getMessage()
        );

        verify(disciplinaRepository, times(1)).buscarPorId(DISCIPLINA_ID);
        verifyNoInteractions(tarefaRepository);
    }

    @Test
    @DisplayName("Deve buscar tarefa por ID quando pertencer ao usuário")
    void deveBuscarTarefaPorIdQuandoPertencerAoUsuario() {
        mockarTarefaValida();

        TarefaResponse response =
                tarefaService.buscarPorId(TAREFA_ID, USUARIO_ID);

        assertEquals(TAREFA_ID, response.getId());
        assertEquals(TITULO, response.getTitulo());

        verify(tarefaRepository, times(1)).buscarPorId(TAREFA_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao buscar tarefa com usuário inválido")
    void deveLancarValidationExceptionAoBuscarTarefaComUsuarioInvalido() {
        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.buscarPorId(TAREFA_ID, 0L)
        );

        assertEquals("Usuário autenticado é obrigatório.", exception.getMessage());

        verifyNoInteractions(tarefaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao buscar tarefa com ID inválido")
    void deveLancarValidationExceptionAoBuscarTarefaComIdInvalido() {
        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.buscarPorId(0L, USUARIO_ID)
        );

        assertEquals("ID da tarefa é obrigatório.", exception.getMessage());

        verifyNoInteractions(tarefaRepository);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao buscar tarefa inexistente")
    void deveLancarNotFoundExceptionAoBuscarTarefaInexistente() {
        mockarTarefaInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> tarefaService.buscarPorId(TAREFA_ID, USUARIO_ID)
        );

        assertEquals("Tarefa não encontrada.", exception.getMessage());

        verify(tarefaRepository, times(1)).buscarPorId(TAREFA_ID);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao buscar tarefa de outro usuário")
    void deveLancarNotFoundExceptionAoBuscarTarefaDeOutroUsuario() {
        mockarTarefaDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> tarefaService.buscarPorId(TAREFA_ID, USUARIO_ID)
        );

        assertEquals(
                "Tarefa não encontrada.",
                exception.getMessage()
        );

        verify(tarefaRepository, times(1)).buscarPorId(TAREFA_ID);
    }

    @Test
    @DisplayName("Deve atualizar tarefa quando pertencer ao usuário")
    void deveAtualizarTarefaQuandoPertencerAoUsuario() {
        mockarDisciplinaValida();
        mockarTarefaValida();

        TarefaRequest request = new TarefaRequest(
                "Nova tarefa",
                "Nova descrição",
                DATA_ENTREGA,
                "MEDIA",
                "EM_ANDAMENTO",
                DISCIPLINA_ID
        );

        TarefaResponse response =
                tarefaService.atualizar(TAREFA_ID, request, USUARIO_ID);

        assertEquals("Nova tarefa", response.getTitulo());
        assertEquals("Nova descrição", response.getDescricao());
        assertEquals(PrioridadeTarefa.MEDIA, response.getPrioridade());
        assertEquals(StatusTarefa.EM_ANDAMENTO, response.getStatus());

        verify(disciplinaRepository, times(1)).buscarPorId(DISCIPLINA_ID);
        verify(tarefaRepository, times(1)).atualizar(any(Tarefa.class));
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao atualizar tarefa com request inválido")
    void deveLancarValidationExceptionAoAtualizarTarefaComRequestInvalido() {
        TarefaRequest request = new TarefaRequest(
                "",
                DESCRICAO,
                DATA_ENTREGA,
                "ALTA",
                null,
                DISCIPLINA_ID
        );

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.atualizar(TAREFA_ID, request, USUARIO_ID)
        );

        assertEquals("Título da tarefa é obrigatório.", exception.getMessage());

        verifyNoInteractions(tarefaRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao atualizar tarefa de outro usuário")
    void deveLancarNotFoundExceptionAoAtualizarTarefaDeOutroUsuario() {
        mockarDisciplinaValida();
        mockarTarefaDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> tarefaService.atualizar(
                        TAREFA_ID,
                        criarRequestValido(),
                        USUARIO_ID
                )
        );

        assertEquals(
                "Tarefa não encontrada.",
                exception.getMessage()
        );

        verify(tarefaRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao atualizar com disciplina inexistente")
    void deveLancarValidationExceptionAoAtualizarComDisciplinaInexistente() {
        mockarDisciplinaInexistente();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.atualizar(
                        TAREFA_ID,
                        criarRequestValido(),
                        USUARIO_ID
                )
        );

        assertEquals("Disciplina informada não encontrada.", exception.getMessage());

        verifyNoInteractions(tarefaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao atualizar com disciplina de outro usuário")
    void deveLancarValidationExceptionAoAtualizarComDisciplinaDeOutroUsuario() {
        mockarDisciplinaDeOutroUsuario();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.atualizar(
                        TAREFA_ID,
                        criarRequestValido(),
                        USUARIO_ID
                )
        );

        assertEquals(
                "Disciplina informada não encontrada.",
                exception.getMessage()
        );

        verifyNoInteractions(tarefaRepository);
    }

    @Test
    @DisplayName("Deve excluir tarefa quando pertencer ao usuário")
    void deveExcluirTarefaQuandoPertencerAoUsuario() {
        mockarTarefaValida();

        tarefaService.excluir(TAREFA_ID, USUARIO_ID);

        verify(tarefaRepository, times(1)).excluir(TAREFA_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao excluir tarefa com usuário inválido")
    void deveLancarValidationExceptionAoExcluirTarefaComUsuarioInvalido() {
        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> tarefaService.excluir(TAREFA_ID, null)
        );

        assertEquals("Usuário autenticado é obrigatório.", exception.getMessage());

        verifyNoInteractions(tarefaRepository);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao excluir tarefa inexistente")
    void deveLancarNotFoundExceptionAoExcluirTarefaInexistente() {
        mockarTarefaInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> tarefaService.excluir(TAREFA_ID, USUARIO_ID)
        );

        assertEquals("Tarefa não encontrada.", exception.getMessage());

        verify(tarefaRepository, never()).excluir(any());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao excluir tarefa de outro usuário")
    void deveLancarNotFoundExceptionAoExcluirTarefaDeOutroUsuario() {
        mockarTarefaDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> tarefaService.excluir(TAREFA_ID, USUARIO_ID)
        );

        assertEquals(
                "Tarefa não encontrada.",
                exception.getMessage()
        );

        verify(tarefaRepository, never()).excluir(any());
    }

    @Test
    @DisplayName("Deve exibir como atrasada, SEM gravar no banco, a tarefa vencida")
    void deveExibirComoAtrasadaSemGravarQuandoTarefaEstiverVencida() {
        Tarefa tarefa = criarTarefaAtrasadaPendente();

        when(tarefaRepository.buscarPorId(TAREFA_ID))
                .thenReturn(Optional.of(tarefa));

        TarefaResponse response =
                tarefaService.buscarPorId(TAREFA_ID, USUARIO_ID);

        assertEquals(StatusTarefa.ATRASADA, response.getStatus());

        // Ler uma tarefa não pode escrever no banco.
        verify(tarefaRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Não deve atualizar status quando tarefa estiver concluída")
    void naoDeveAtualizarStatusQuandoTarefaEstiverConcluida() {
        Tarefa tarefa = criarTarefaConcluidaVencida();

        when(tarefaRepository.buscarPorId(TAREFA_ID))
                .thenReturn(Optional.of(tarefa));

        TarefaResponse response =
                tarefaService.buscarPorId(TAREFA_ID, USUARIO_ID);

        assertEquals(StatusTarefa.CONCLUIDA, response.getStatus());

        verify(tarefaRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Não deve atualizar status quando tarefa já estiver atrasada")
    void naoDeveAtualizarStatusQuandoTarefaJaEstiverAtrasada() {
        Tarefa tarefa = criarTarefaJaAtrasada();

        when(tarefaRepository.buscarPorId(TAREFA_ID))
                .thenReturn(Optional.of(tarefa));

        TarefaResponse response =
                tarefaService.buscarPorId(TAREFA_ID, USUARIO_ID);

        assertEquals(StatusTarefa.ATRASADA, response.getStatus());

        verify(tarefaRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Não deve atualizar status quando tarefa ainda não estiver vencida")
    void naoDeveAtualizarStatusQuandoTarefaAindaNaoEstiverVencida() {
        mockarTarefaValida();

        TarefaResponse response =
                tarefaService.buscarPorId(TAREFA_ID, USUARIO_ID);

        assertEquals(StatusTarefa.PENDENTE, response.getStatus());

        verify(tarefaRepository, never()).atualizar(any());
    }
    @Test
    @DisplayName("Deve listar próximas tarefas do Dashboard")
    void deveListarProximasTarefas() {

        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of(criarTarefaValida()));

        List<TarefaResponse> respostas =
                tarefaService.proximasTarefas(USUARIO_ID);

        assertEquals(1, respostas.size());
        assertEquals(TAREFA_ID, respostas.get(0).getId());

        verify(tarefaRepository)
                .listarPorUsuarioId(USUARIO_ID);
    }
    @Test
    @DisplayName("Não deve listar tarefas concluídas como próximas")
    void naoDeveListarTarefasConcluidasComoProximas() {

        Tarefa tarefa = criarTarefaValida();
        tarefa.setStatus(StatusTarefa.CONCLUIDA);

        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of(tarefa));

        List<TarefaResponse> respostas =
                tarefaService.proximasTarefas(USUARIO_ID);

        assertTrue(respostas.isEmpty());
    }
    @Test
    @DisplayName("Não deve listar tarefas atrasadas como próximas")
    void naoDeveListarTarefasAtrasadasComoProximas() {

        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of(criarTarefaAtrasadaPendente()));

        List<TarefaResponse> respostas =
                tarefaService.proximasTarefas(USUARIO_ID);

        assertTrue(respostas.isEmpty());
    }
    @Test
    @DisplayName("Deve contar tarefas pendentes")
    void deveContarTarefasPendentes() {

        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of(criarTarefaValida()));

        long quantidade =
                tarefaService.tarefasPendentes(USUARIO_ID);

        assertEquals(1, quantidade);
    }
    @Test
    @DisplayName("Deve contar tarefas concluídas")
    void deveContarTarefasConcluidas() {

        Tarefa tarefa = criarTarefaValida();
        tarefa.setStatus(StatusTarefa.CONCLUIDA);

        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of(tarefa));

        long quantidade =
                tarefaService.tarefasConcluidas(USUARIO_ID);

        assertEquals(1, quantidade);
    }
    @Test
    @DisplayName("Deve retornar zero tarefas pendentes")
    void deveRetornarZeroTarefasPendentes() {

        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of());

        long quantidade =
                tarefaService.tarefasPendentes(USUARIO_ID);

        assertEquals(0, quantidade);
    }
    @Test
    @DisplayName("Deve retornar zero tarefas concluídas")
    void deveRetornarZeroTarefasConcluidas() {

        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of());

        long quantidade =
                tarefaService.tarefasConcluidas(USUARIO_ID);

        assertEquals(0, quantidade);
    }

    private void mockarDisciplinaValida() {
        when(disciplinaRepository.buscarPorId(DISCIPLINA_ID))
                .thenReturn(Optional.of(criarDisciplinaValida()));
    }

    private void mockarDisciplinaInexistente() {
        when(disciplinaRepository.buscarPorId(DISCIPLINA_ID))
                .thenReturn(Optional.empty());
    }

    private void mockarDisciplinaDeOutroUsuario() {
        when(disciplinaRepository.buscarPorId(DISCIPLINA_ID))
                .thenReturn(Optional.of(criarDisciplinaDeOutroUsuario()));
    }

    private void mockarSalvarTarefa(Tarefa tarefa) {
        when(tarefaRepository.salvar(any(Tarefa.class)))
                .thenReturn(tarefa);
    }

    private void mockarTarefaValida() {
        when(tarefaRepository.buscarPorId(TAREFA_ID))
                .thenReturn(Optional.of(criarTarefaValida()));
    }

    private void mockarTarefaInexistente() {
        when(tarefaRepository.buscarPorId(TAREFA_ID))
                .thenReturn(Optional.empty());
    }

    private void mockarTarefaDeOutroUsuario() {
        when(tarefaRepository.buscarPorId(TAREFA_ID))
                .thenReturn(Optional.of(criarTarefaDeOutroUsuario()));
    }

    private void mockarListagemPorUsuario(Tarefa tarefa) {
        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of(tarefa));
    }

    private void mockarListagemPorDisciplina(Tarefa tarefa) {
        when(tarefaRepository.listarPorDisciplinaId(DISCIPLINA_ID))
                .thenReturn(List.of(tarefa));
    }

    private TarefaRequest criarRequestValido() {
        return new TarefaRequest(
                TITULO,
                DESCRICAO,
                DATA_ENTREGA,
                "ALTA",
                null,
                DISCIPLINA_ID
        );
    }

    private TarefaRequest criarRequestSemDisciplina() {
        return new TarefaRequest(
                TITULO,
                DESCRICAO,
                DATA_ENTREGA,
                "ALTA",
                null,
                null
        );
    }

    private Tarefa criarTarefaValida() {
        return new Tarefa(
                TAREFA_ID,
                TITULO,
                DESCRICAO,
                DATA_ENTREGA,
                PrioridadeTarefa.ALTA,
                StatusTarefa.PENDENTE,
                USUARIO_ID,
                DISCIPLINA_ID,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private Tarefa criarTarefaSemDisciplina() {
        return new Tarefa(
                TAREFA_ID,
                TITULO,
                DESCRICAO,
                DATA_ENTREGA,
                PrioridadeTarefa.ALTA,
                StatusTarefa.PENDENTE,
                USUARIO_ID,
                null,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private Tarefa criarTarefaDeOutroUsuario() {
        Tarefa tarefa = criarTarefaValida();
        tarefa.setUsuarioId(OUTRO_USUARIO_ID);
        return tarefa;
    }

    private Tarefa criarTarefaAtrasadaPendente() {
        return new Tarefa(
                TAREFA_ID,
                TITULO,
                DESCRICAO,
                HOJE.minusDays(1),
                PrioridadeTarefa.ALTA,
                StatusTarefa.PENDENTE,
                USUARIO_ID,
                DISCIPLINA_ID,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private Tarefa criarTarefaConcluidaVencida() {
        return new Tarefa(
                TAREFA_ID,
                TITULO,
                DESCRICAO,
                HOJE.minusDays(1),
                PrioridadeTarefa.ALTA,
                StatusTarefa.CONCLUIDA,
                USUARIO_ID,
                DISCIPLINA_ID,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private Tarefa criarTarefaJaAtrasada() {
        return new Tarefa(
                TAREFA_ID,
                TITULO,
                DESCRICAO,
                HOJE.minusDays(1),
                PrioridadeTarefa.ALTA,
                StatusTarefa.ATRASADA,
                USUARIO_ID,
                DISCIPLINA_ID,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private Disciplina criarDisciplinaValida() {
        return new Disciplina(
                DISCIPLINA_ID,
                "Programação Orientada a Objetos",
                "Rodrigo Silva",
                60,
                30,
                0,
                USUARIO_ID,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private Disciplina criarDisciplinaDeOutroUsuario() {
        Disciplina disciplina = criarDisciplinaValida();
        disciplina.setUsuarioId(OUTRO_USUARIO_ID);
        return disciplina;
    }

    // ------------------------------------------- concluir / reabrir (alterarStatus)

    @Test
    @DisplayName("Concluir grava CONCLUIDA e devolve a tarefa concluída")
    void concluirGravaConcluida() {
        mockarTarefaValida();

        TarefaResponse response =
                tarefaService.alterarStatus(TAREFA_ID, "CONCLUIDA", USUARIO_ID);

        assertEquals(StatusTarefa.CONCLUIDA, response.getStatus());

        ArgumentCaptor<Tarefa> captor = ArgumentCaptor.forClass(Tarefa.class);
        verify(tarefaRepository).atualizar(captor.capture());
        assertEquals(StatusTarefa.CONCLUIDA, captor.getValue().getStatus());
    }

    @Test
    @DisplayName("Aceita o status em minúsculas e com espaços ( concluida )")
    void alterarStatusAceitaMinusculas() {
        mockarTarefaValida();

        assertEquals(
                StatusTarefa.EM_ANDAMENTO,
                tarefaService.alterarStatus(TAREFA_ID, " em_andamento ", USUARIO_ID).getStatus()
        );
    }

    @Test
    @DisplayName("Reabrir uma tarefa concluída e vencida mostra ATRASADA (calculada pela data), gravando PENDENTE")
    void reabrirTarefaVencidaMostraAtrasada() {
        Tarefa tarefa = criarTarefaConcluidaVencida();
        when(tarefaRepository.buscarPorId(TAREFA_ID)).thenReturn(Optional.of(tarefa));

        // O objeto é alterado de novo só para exibir (ATRASADA); por isso o status
        // que vai para o banco é anotado NO MOMENTO da gravação.
        List<StatusTarefa> gravados = new ArrayList<>();
        doAnswer(invocacao -> {
            gravados.add(((Tarefa) invocacao.getArgument(0)).getStatus());
            return null;
        }).when(tarefaRepository).atualizar(any(Tarefa.class));

        TarefaResponse response =
                tarefaService.alterarStatus(TAREFA_ID, "PENDENTE", USUARIO_ID);

        assertEquals(StatusTarefa.ATRASADA, response.getStatus());
        assertEquals(List.of(StatusTarefa.PENDENTE), gravados, "no banco fica PENDENTE, nunca ATRASADA");
    }

    @Test
    @DisplayName("Concluir uma tarefa vencida mostra CONCLUIDA (e não atrasada)")
    void concluirTarefaVencida() {
        Tarefa tarefa = criarTarefaAtrasadaPendente();
        when(tarefaRepository.buscarPorId(TAREFA_ID)).thenReturn(Optional.of(tarefa));

        assertEquals(
                StatusTarefa.CONCLUIDA,
                tarefaService.alterarStatus(TAREFA_ID, "CONCLUIDA", USUARIO_ID).getStatus()
        );
    }

    @Test
    @DisplayName("Status vazio, nulo, inventado ou ATRASADA é recusado e nada é gravado")
    void alterarStatusRecusaStatusRuim() {
        for (String ruim : new String[]{null, "", "  ", "FEITA", "ATRASADA", "atrasada", "<script>"}) {
            assertThrows(
                    ValidationException.class,
                    () -> tarefaService.alterarStatus(TAREFA_ID, ruim, USUARIO_ID),
                    "deveria recusar [" + ruim + "]"
            );
        }

        verify(tarefaRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Não altera o status da tarefa de outra pessoa nem de uma que não existe")
    void alterarStatusSoDoDono() {
        mockarTarefaDeOutroUsuario();

        assertThrows(
                NotFoundException.class,
                () -> tarefaService.alterarStatus(TAREFA_ID, "CONCLUIDA", USUARIO_ID)
        );

        verify(tarefaRepository, never()).atualizar(any());
    }
}
