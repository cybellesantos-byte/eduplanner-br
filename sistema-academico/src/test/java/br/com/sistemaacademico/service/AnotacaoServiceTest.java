package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.AnotacaoRequest;
import br.com.sistemaacademico.dto.AnotacaoResponse;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Anotacao;
import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.repository.AnotacaoRepository;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes unitários do AnotacaoService")
class AnotacaoServiceTest {

    @Mock
    private AnotacaoRepository anotacaoRepository;

    @Mock
    private DisciplinaRepository disciplinaRepository;

    @InjectMocks
    private AnotacaoService anotacaoService;

    private static final Long ANOTACAO_ID = 1L;
    private static final Long USUARIO_ID = 10L;
    private static final Long OUTRO_USUARIO_ID = 99L;
    private static final Long DISCIPLINA_ID = 5L;

    private static final String TITULO = "Resumo da aula";
    private static final String CONTEUDO = "Conteúdo válido da anotação.";

    private static final String TITULO_ATUALIZADO = "Resumo atualizado";
    private static final String CONTEUDO_ATUALIZADO = "Conteúdo atualizado da anotação.";

    @Test
    @DisplayName("Deve cadastrar anotação quando dados forem válidos")
    void deveCadastrarAnotacaoQuandoDadosForemValidos() {

        mockarDisciplinaValida();
        mockarSalvarAnotacao(criarAnotacaoValida());

        AnotacaoResponse response =
                anotacaoService.cadastrar(criarRequestValido(), USUARIO_ID);

        assertEquals(ANOTACAO_ID, response.getId());
        assertEquals(TITULO, response.getTitulo());
        assertEquals(CONTEUDO, response.getConteudo());
        assertEquals(DISCIPLINA_ID, response.getDisciplinaId());

        verify(disciplinaRepository,
                times(1)).buscarPorId(DISCIPLINA_ID);

        verify(anotacaoRepository,
                times(1)).salvar(any(Anotacao.class));
    }

    @Test
    @DisplayName("Deve salvar anotação com usuário autenticado e dados tratados")
    void deveSalvarAnotacaoComUsuarioAutenticadoEDadosTratados() {

        mockarDisciplinaValida();
        mockarSalvarAnotacao(criarAnotacaoValida());

        anotacaoService.cadastrar(criarRequestComEspacos(),
                USUARIO_ID);

        ArgumentCaptor<Anotacao> captor =
                ArgumentCaptor.forClass(Anotacao.class);

        verify(anotacaoRepository).salvar(captor.capture());

        Anotacao anotacaoCapturada = captor.getValue();

        assertEquals(USUARIO_ID, anotacaoCapturada.getUsuarioId());
        assertEquals(TITULO, anotacaoCapturada.getTitulo());
        assertEquals(CONTEUDO, anotacaoCapturada.getConteudo());
        assertEquals(DISCIPLINA_ID,
                anotacaoCapturada.getDisciplinaId());
    }

    @Test
    @DisplayName("Deve cadastrar anotação sem disciplina quando disciplinaId for nulo")
    void deveCadastrarAnotacaoSemDisciplinaQuandoDisciplinaIdForNulo() {

        mockarSalvarAnotacao(criarAnotacaoSemDisciplina());

        AnotacaoResponse response =
                anotacaoService.cadastrar(criarRequestSemDisciplina(), USUARIO_ID);

        assertEquals(ANOTACAO_ID, response.getId());
        assertNull(response.getDisciplinaId());

        verifyNoInteractions(disciplinaRepository);

        verify(anotacaoRepository,
                times(1)).salvar(any(Anotacao.class));
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com usuário inválido")
    void deveLancarValidationExceptionAoCadastrarComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        anotacaoService.cadastrar(criarRequestValido(), null)
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(anotacaoRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com request inválido")
    void deveLancarValidationExceptionAoCadastrarComRequestInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        anotacaoService.cadastrar(
                                criarRequestInvalidoSemTitulo(),
                                USUARIO_ID
                        )
        );

        assertEquals("Título é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(anotacaoRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com disciplina inexistente")
    void deveLancarValidationExceptionAoCadastrarComDisciplinaInexistente() {

        mockarDisciplinaInexistente();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        anotacaoService.cadastrar(criarRequestValido(), USUARIO_ID)
        );

        assertEquals("Disciplina informada não encontrada.",
                exception.getMessage());

        verify(disciplinaRepository,
                times(1)).buscarPorId(DISCIPLINA_ID);

        verifyNoInteractions(anotacaoRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com disciplina de outro usuário")
    void deveLancarValidationExceptionAoCadastrarComDisciplinaDeOutroUsuario() {

        mockarDisciplinaDeOutroUsuario();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        anotacaoService.cadastrar(criarRequestValido(), USUARIO_ID)
        );

        assertEquals(
                "Disciplina informada não encontrada.",
                exception.getMessage()
        );

        verify(disciplinaRepository,
                times(1)).buscarPorId(DISCIPLINA_ID);

        verifyNoInteractions(anotacaoRepository);
    }

    @Test
    @DisplayName("Deve listar anotações do usuário")
    void deveListarAnotacoesDoUsuario() {

        mockarListagemPorUsuario(criarAnotacaoValida());

        List<AnotacaoResponse> responses =
                anotacaoService.listarPorUsuario(USUARIO_ID);

        assertEquals(1, responses.size());
        assertEquals(ANOTACAO_ID, responses.get(0).getId());
        assertEquals(TITULO, responses.get(0).getTitulo());

        verify(anotacaoRepository,
                times(1)).listarPorUsuarioId(USUARIO_ID);
    }

    @Test
    @DisplayName("Deve retornar lista vazia ao listar anotações de usuário sem anotações")
    void deveRetornarListaVaziaAoListarAnotacoesDeUsuarioSemAnotacoes() {

        when(anotacaoRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of());

        List<AnotacaoResponse> responses =
                anotacaoService.listarPorUsuario(USUARIO_ID);

        assertTrue(responses.isEmpty());

        verify(anotacaoRepository,
                times(1)).listarPorUsuarioId(USUARIO_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao listar com usuário inválido")
    void deveLancarValidationExceptionAoListarComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> anotacaoService.listarPorUsuario(0L)
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(anotacaoRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve listar anotações por disciplina quando disciplina pertencer ao usuário")
    void deveListarAnotacoesPorDisciplinaQuandoDisciplinaPertencerAoUsuario() {

        mockarDisciplinaValida();

        when(anotacaoRepository.listarPorDisciplinaId(DISCIPLINA_ID))
                .thenReturn(List.of(criarAnotacaoValida()));

        List<AnotacaoResponse> responses =
                anotacaoService.listarPorDisciplina(DISCIPLINA_ID,
                        USUARIO_ID);

        assertEquals(1, responses.size());
        assertEquals(ANOTACAO_ID, responses.get(0).getId());
        assertEquals(DISCIPLINA_ID,
                responses.get(0).getDisciplinaId());

        verify(disciplinaRepository,
                times(1)).buscarPorId(DISCIPLINA_ID);

        verify(anotacaoRepository,
                times(1)).listarPorDisciplinaId(DISCIPLINA_ID);
    }

    @Test
    @DisplayName("Deve filtrar anotações de outro usuário ao listar por disciplina")
    void deveFiltrarAnotacoesDeOutroUsuarioAoListarPorDisciplina() {

        mockarDisciplinaValida();

        when(anotacaoRepository.listarPorDisciplinaId(DISCIPLINA_ID))
                .thenReturn(List.of(
                        criarAnotacaoValida(),
                        criarAnotacaoDeOutroUsuario()
                ));

        List<AnotacaoResponse> responses =
                anotacaoService.listarPorDisciplina(DISCIPLINA_ID,
                        USUARIO_ID);

        assertEquals(1, responses.size());

        assertEquals(USUARIO_ID,
                criarAnotacaoValida().getUsuarioId());

        verify(anotacaoRepository,
                times(1)).listarPorDisciplinaId(DISCIPLINA_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao listar por disciplina com usuário inválido")
    void deveLancarValidationExceptionAoListarPorDisciplinaComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        anotacaoService.listarPorDisciplina(DISCIPLINA_ID, null)
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(anotacaoRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao listar por disciplina com ID inválido")
    void deveLancarValidationExceptionAoListarPorDisciplinaComIdInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> anotacaoService.listarPorDisciplina(
                        0L,
                        USUARIO_ID
                )
        );

        assertEquals("ID da disciplina é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(anotacaoRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao listar anotações de disciplina de outro usuário")
    void deveLancarValidationExceptionAoListarAnotacoesDeDisciplinaDeOutroUsuario() {

        mockarDisciplinaDeOutroUsuario();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        anotacaoService.listarPorDisciplina(DISCIPLINA_ID, USUARIO_ID)
        );

        assertEquals(
                "Disciplina informada não encontrada.",
                exception.getMessage()
        );

        verify(disciplinaRepository,
                times(1)).buscarPorId(DISCIPLINA_ID);

        verifyNoInteractions(anotacaoRepository);
    }

    @Test
    @DisplayName("Deve buscar anotação por ID quando pertencer ao usuário")
    void deveBuscarAnotacaoPorIdQuandoPertencerAoUsuario() {

        mockarAnotacaoValida();

        AnotacaoResponse response =
                anotacaoService.buscarPorId(
                        ANOTACAO_ID,
                        USUARIO_ID
                );

        assertEquals(ANOTACAO_ID, response.getId());
        assertEquals(TITULO, response.getTitulo());

        verify(anotacaoRepository,
                times(1)).buscarPorId(ANOTACAO_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao buscar anotação com usuário inválido")
    void deveLancarValidationExceptionAoBuscarAnotacaoComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> anotacaoService.buscarPorId(ANOTACAO_ID, null)
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(anotacaoRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao buscar anotação com ID inválido")
    void deveLancarValidationExceptionAoBuscarAnotacaoComIdInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> anotacaoService.buscarPorId(0L, USUARIO_ID)
        );

        assertEquals("ID da anotação é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(anotacaoRepository);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao buscar anotação inexistente")
    void deveLancarNotFoundExceptionAoBuscarAnotacaoInexistente() {

        mockarAnotacaoInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> anotacaoService.buscarPorId(
                        ANOTACAO_ID,
                        USUARIO_ID
                )
        );

        assertEquals("Anotação não encontrada.",
                exception.getMessage());

        verify(anotacaoRepository,
                times(1)).buscarPorId(ANOTACAO_ID);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao buscar anotação de outro usuário")
    void deveLancarNotFoundExceptionAoBuscarAnotacaoDeOutroUsuario() {

        mockarAnotacaoDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> anotacaoService.buscarPorId(
                        ANOTACAO_ID,
                        USUARIO_ID
                )
        );

        assertEquals(
                "Anotação não encontrada.",
                exception.getMessage()
        );

        verify(anotacaoRepository,
                times(1)).buscarPorId(ANOTACAO_ID);
    }

    @Test
    @DisplayName("Deve atualizar anotação quando pertencer ao usuário")
    void deveAtualizarAnotacaoQuandoPertencerAoUsuario() {

        mockarDisciplinaValida();
        mockarAnotacaoValida();

        AnotacaoResponse response =
                anotacaoService.atualizar(
                        ANOTACAO_ID,
                        criarRequestAtualizacaoValido(),
                        USUARIO_ID
                );

        assertEquals(TITULO_ATUALIZADO, response.getTitulo());
        assertEquals(CONTEUDO_ATUALIZADO, response.getConteudo());
        assertEquals(DISCIPLINA_ID, response.getDisciplinaId());

        verify(disciplinaRepository,
                times(1)).buscarPorId(DISCIPLINA_ID);

        verify(anotacaoRepository,
                times(1)).atualizar(any(Anotacao.class));
    }

    @Test
    @DisplayName("Deve atualizar anotação com dados tratados")
    void deveAtualizarAnotacaoComDadosTratados() {

        mockarDisciplinaValida();
        mockarAnotacaoValida();

        anotacaoService.atualizar(
                ANOTACAO_ID,
                criarRequestAtualizacaoComEspacos(),
                USUARIO_ID
        );

        ArgumentCaptor<Anotacao> captor =
                ArgumentCaptor.forClass(Anotacao.class);

        verify(anotacaoRepository).atualizar(captor.capture());

        Anotacao anotacaoCapturada = captor.getValue();

        assertEquals(TITULO_ATUALIZADO,
                anotacaoCapturada.getTitulo());
        assertEquals(CONTEUDO_ATUALIZADO,
                anotacaoCapturada.getConteudo());
        assertEquals(DISCIPLINA_ID,
                anotacaoCapturada.getDisciplinaId());
    }

    @Test
    @DisplayName("Deve atualizar anotação removendo vínculo com disciplina")
    void deveAtualizarAnotacaoRemovendoVinculoComDisciplina() {

        mockarAnotacaoValida();

        AnotacaoResponse response =
                anotacaoService.atualizar(
                        ANOTACAO_ID,
                        criarRequestAtualizacaoSemDisciplina(),
                        USUARIO_ID
                );

        assertNull(response.getDisciplinaId());

        verifyNoInteractions(disciplinaRepository);

        verify(anotacaoRepository,
                times(1)).atualizar(any(Anotacao.class));
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao atualizar com request inválido")
    void deveLancarValidationExceptionAoAtualizarComRequestInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> anotacaoService.atualizar(
                        ANOTACAO_ID,
                        criarRequestInvalidoSemTitulo(),
                        USUARIO_ID
                )
        );

        assertEquals("Título é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(anotacaoRepository);
        verifyNoInteractions(disciplinaRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao atualizar com disciplina inexistente")
    void deveLancarValidationExceptionAoAtualizarComDisciplinaInexistente() {

        mockarDisciplinaInexistente();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> anotacaoService.atualizar(
                        ANOTACAO_ID,
                        criarRequestValido(),
                        USUARIO_ID
                )
        );

        assertEquals("Disciplina informada não encontrada.",
                exception.getMessage());

        verifyNoInteractions(anotacaoRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao atualizar com disciplina de outro usuário")
    void deveLancarValidationExceptionAoAtualizarComDisciplinaDeOutroUsuario() {

        mockarDisciplinaDeOutroUsuario();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> anotacaoService.atualizar(
                        ANOTACAO_ID,
                        criarRequestValido(),
                        USUARIO_ID
                )
        );

        assertEquals(
                "Disciplina informada não encontrada.",
                exception.getMessage()
        );

        verifyNoInteractions(anotacaoRepository);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao atualizar anotação inexistente")
    void deveLancarNotFoundExceptionAoAtualizarAnotacaoInexistente() {

        mockarDisciplinaValida();
        mockarAnotacaoInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> anotacaoService.atualizar(
                        ANOTACAO_ID,
                        criarRequestValido(),
                        USUARIO_ID
                )
        );

        assertEquals("Anotação não encontrada.",
                exception.getMessage());

        verify(anotacaoRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao atualizar anotação de outro usuário")
    void deveLancarNotFoundExceptionAoAtualizarAnotacaoDeOutroUsuario() {

        mockarDisciplinaValida();
        mockarAnotacaoDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> anotacaoService.atualizar(
                        ANOTACAO_ID,
                        criarRequestValido(),
                        USUARIO_ID
                )
        );

        assertEquals(
                "Anotação não encontrada.",
                exception.getMessage()
        );

        verify(anotacaoRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve excluir anotação quando pertencer ao usuário")
    void deveExcluirAnotacaoQuandoPertencerAoUsuario() {

        mockarAnotacaoValida();

        anotacaoService.excluir(ANOTACAO_ID, USUARIO_ID);

        verify(anotacaoRepository,
                times(1)).excluir(ANOTACAO_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao excluir com usuário inválido")
    void deveLancarValidationExceptionAoExcluirComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> anotacaoService.excluir(ANOTACAO_ID, null)
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(anotacaoRepository);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao excluir anotação inexistente")
    void deveLancarNotFoundExceptionAoExcluirAnotacaoInexistente() {

        mockarAnotacaoInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> anotacaoService.excluir(
                        ANOTACAO_ID,
                        USUARIO_ID
                )
        );

        assertEquals("Anotação não encontrada.",
                exception.getMessage());

        verify(anotacaoRepository, never()).excluir(any());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao excluir anotação de outro usuário")
    void deveLancarNotFoundExceptionAoExcluirAnotacaoDeOutroUsuario() {

        mockarAnotacaoDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> anotacaoService.excluir(
                        ANOTACAO_ID,
                        USUARIO_ID
                )
        );

        assertEquals(
                "Anotação não encontrada.",
                exception.getMessage()
        );

        verify(anotacaoRepository, never()).excluir(any());
    }

    @Test
    @DisplayName("Deve listar últimas anotações para o Dashboard")
    void deveListarUltimasAnotacoes() {

        mockarListagemPorUsuario(
                criarAnotacaoValida()
        );

        List<AnotacaoResponse> respostas =
                anotacaoService.ultimasAnotacoes(
                        USUARIO_ID
                );

        assertEquals(1, respostas.size());
        assertEquals(
                ANOTACAO_ID,
                respostas.get(0).getId()
        );

        verify(anotacaoRepository)
                .listarPorUsuarioId(USUARIO_ID);
    }
    @Test
    @DisplayName("Deve ordenar últimas anotações da mais recente para a mais antiga")
    void deveOrdenarUltimasAnotacoesDaMaisRecenteParaAMaisAntiga() {

        Anotacao antiga = criarAnotacao(
                1L,
                "Anotação antiga",
                LocalDateTime.now().minusDays(3)
        );

        Anotacao recente = criarAnotacao(
                2L,
                "Anotação recente",
                LocalDateTime.now().minusHours(1)
        );

        when(anotacaoRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of(
                        antiga,
                        recente
                ));

        List<AnotacaoResponse> respostas =
                anotacaoService.ultimasAnotacoes(
                        USUARIO_ID
                );

        assertEquals(2, respostas.size());
        assertEquals(
                2L,
                respostas.get(0).getId()
        );
        assertEquals(
                1L,
                respostas.get(1).getId()
        );
    }
    @Test
    @DisplayName("Deve limitar últimas anotações em cinco")
    void deveLimitarUltimasAnotacoesEmCinco() {

        List<Anotacao> anotacoes = List.of(
                criarAnotacao(1L, "Anotação 1", LocalDateTime.now()),
                criarAnotacao(2L, "Anotação 2", LocalDateTime.now().minusHours(1)),
                criarAnotacao(3L, "Anotação 3", LocalDateTime.now().minusHours(2)),
                criarAnotacao(4L, "Anotação 4", LocalDateTime.now().minusHours(3)),
                criarAnotacao(5L, "Anotação 5", LocalDateTime.now().minusHours(4)),
                criarAnotacao(6L, "Anotação 6", LocalDateTime.now().minusHours(5))
        );

        when(anotacaoRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(anotacoes);

        List<AnotacaoResponse> respostas =
                anotacaoService.ultimasAnotacoes(
                        USUARIO_ID
                );

        assertEquals(5, respostas.size());
    }
    @Test
    @DisplayName("Deve retornar lista vazia quando não houver últimas anotações")
    void deveRetornarListaVaziaQuandoNaoHouverUltimasAnotacoes() {

        when(anotacaoRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of());

        List<AnotacaoResponse> respostas =
                anotacaoService.ultimasAnotacoes(
                        USUARIO_ID
                );

        assertTrue(respostas.isEmpty());
    }
    @Test
    @DisplayName("Deve lançar ValidationException ao consultar últimas anotações com usuário inválido")
    void deveLancarValidationExceptionAoConsultarUltimasAnotacoesComUsuarioInvalido() {

        ValidationException exception =
                assertThrows(
                        ValidationException.class,
                        () -> anotacaoService.ultimasAnotacoes(null)
                );

        assertEquals(
                "Usuário autenticado é obrigatório.",
                exception.getMessage()
        );

        verifyNoInteractions(anotacaoRepository);
    }
    private Anotacao criarAnotacao(
            Long id,
            String titulo,
            LocalDateTime dataAtualizacao
    ) {
        return new Anotacao(
                id,
                titulo,
                CONTEUDO,
                USUARIO_ID,
                DISCIPLINA_ID,
                dataAtualizacao.minusDays(1),
                dataAtualizacao
        );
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

    private void mockarSalvarAnotacao(Anotacao anotacao) {
        when(anotacaoRepository.salvar(any(Anotacao.class)))
                .thenReturn(anotacao);
    }

    private void mockarAnotacaoValida() {
        when(anotacaoRepository.buscarPorId(ANOTACAO_ID))
                .thenReturn(Optional.of(criarAnotacaoValida()));
    }

    private void mockarAnotacaoInexistente() {
        when(anotacaoRepository.buscarPorId(ANOTACAO_ID))
                .thenReturn(Optional.empty());
    }

    private void mockarAnotacaoDeOutroUsuario() {
        when(anotacaoRepository.buscarPorId(ANOTACAO_ID))
                .thenReturn(Optional.of(criarAnotacaoDeOutroUsuario()));
    }

    private void mockarListagemPorUsuario(Anotacao anotacao) {
        when(anotacaoRepository.listarPorUsuarioId(USUARIO_ID))
                .thenReturn(List.of(anotacao));
    }

    private AnotacaoRequest criarRequestValido() {
        return new AnotacaoRequest(
                TITULO,
                CONTEUDO,
                DISCIPLINA_ID
        );
    }

    private AnotacaoRequest criarRequestComEspacos() {
        return new AnotacaoRequest(
                " " + TITULO + " ",
                " " + CONTEUDO + " ",
                DISCIPLINA_ID
        );
    }

    private AnotacaoRequest criarRequestSemDisciplina() {
        return new AnotacaoRequest(
                TITULO,
                CONTEUDO,
                null
        );
    }

    private AnotacaoRequest criarRequestInvalidoSemTitulo() {
        return new AnotacaoRequest(
                "",
                CONTEUDO,
                DISCIPLINA_ID
        );
    }

    private AnotacaoRequest criarRequestAtualizacaoValido() {
        return new AnotacaoRequest(
                TITULO_ATUALIZADO,
                CONTEUDO_ATUALIZADO,
                DISCIPLINA_ID
        );
    }

    private AnotacaoRequest criarRequestAtualizacaoComEspacos() {
        return new AnotacaoRequest(
                " " + TITULO_ATUALIZADO + " ",
                " " + CONTEUDO_ATUALIZADO + " ",
                DISCIPLINA_ID
        );
    }

    private AnotacaoRequest criarRequestAtualizacaoSemDisciplina() {
        return new AnotacaoRequest(
                TITULO_ATUALIZADO,
                CONTEUDO_ATUALIZADO,
                null
        );
    }

    private Anotacao criarAnotacaoValida() {
        return new Anotacao(
                ANOTACAO_ID,
                TITULO,
                CONTEUDO,
                USUARIO_ID,
                DISCIPLINA_ID,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private Anotacao criarAnotacaoSemDisciplina() {
        return new Anotacao(
                ANOTACAO_ID,
                TITULO,
                CONTEUDO,
                USUARIO_ID,
                null,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    private Anotacao criarAnotacaoDeOutroUsuario() {
        Anotacao anotacao = criarAnotacaoValida();
        anotacao.setUsuarioId(OUTRO_USUARIO_ID);
        return anotacao;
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
}
