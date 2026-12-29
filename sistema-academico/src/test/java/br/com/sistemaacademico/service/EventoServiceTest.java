package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.EventoRequest;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Evento;
import br.com.sistemaacademico.repository.EventoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes unitários do EventoService")
class EventoServiceTest {

    @Mock
    private EventoRepository eventoRepository;

    @InjectMocks
    private EventoService eventoService;

    private static final Long EVENTO_ID = 1L;
    private static final Long USUARIO_ID = 10L;
    private static final Long OUTRO_USUARIO_ID = 99L;

    private static final String TITULO = "Prova de POO";
    private static final String DESCRICAO = "Estudar os conteúdos da unidade.";
    private static final String CATEGORIA = "PROVA";
    private static final LocalDateTime DATA_EVENTO =
            LocalDateTime.now().plusDays(2);

    private static final String TITULO_ATUALIZADO = "Trabalho de POO";
    private static final String DESCRICAO_ATUALIZADA = "Entrega final";
    private static final String CATEGORIA_ATUALIZADA = "TRABALHO";

    @Test
    @DisplayName("Deve cadastrar evento quando dados forem válidos")
    void deveCadastrarEventoQuandoDadosForemValidos() {

        mockarSalvarEvento(criarEventoValido());

        EventoResponse response =
                eventoService.cadastrar(criarRequestValido(),
                        USUARIO_ID);

        assertEquals(EVENTO_ID, response.getId());
        assertEquals(TITULO, response.getTitulo());
        assertEquals(DESCRICAO, response.getDescricao());
        assertEquals(CATEGORIA, response.getCategoria());
        assertEquals(DATA_EVENTO, response.getDataEvento());

        verify(eventoRepository,
                times(1)).salvar(any(Evento.class));
    }

    @Test
    @DisplayName("Deve salvar evento com usuário autenticado e dados tratados")
    void deveSalvarEventoComUsuarioAutenticadoEDadosTratados() {

        mockarSalvarEvento(criarEventoValido());

        eventoService.cadastrar(criarRequestComEspacos(),
                USUARIO_ID);

        ArgumentCaptor<Evento> captor =
                ArgumentCaptor.forClass(Evento.class);

        verify(eventoRepository).salvar(captor.capture());

        Evento eventoCapturado = captor.getValue();

        assertEquals(USUARIO_ID, eventoCapturado.getUsuarioId());
        assertEquals(TITULO, eventoCapturado.getTitulo());
        assertEquals(DESCRICAO, eventoCapturado.getDescricao());
        assertEquals(CATEGORIA, eventoCapturado.getCategoria());
        assertEquals(DATA_EVENTO, eventoCapturado.getDataEvento());
    }

    @Test
    @DisplayName("Deve cadastrar evento com descrição nula")
    void deveCadastrarEventoComDescricaoNula() {

        Evento evento = criarEventoComDescricaoNula();

        mockarSalvarEvento(evento);

        EventoResponse response =
                eventoService.cadastrar(criarRequestComDescricaoNula(),
                        USUARIO_ID);

        assertNull(response.getDescricao());

        verify(eventoRepository,
                times(1)).salvar(any(Evento.class));
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com usuário inválido")
    void deveLancarValidationExceptionAoCadastrarComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> eventoService.cadastrar(criarRequestValido(),
                        null)
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(eventoRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao cadastrar com request inválido")
    void deveLancarValidationExceptionAoCadastrarComRequestInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () ->
                        eventoService.cadastrar(criarRequestInvalidoSemTitulo(),
                                USUARIO_ID)
        );

        assertEquals("Título é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(eventoRepository);
    }

    @Test
    @DisplayName("Deve listar eventos do usuário")
    void deveListarEventosDoUsuario() {

        mockarListagemPorUsuario(criarEventoValido());

        List<EventoResponse> responses =
                eventoService.listarPorUsuario(USUARIO_ID);

        assertEquals(1, responses.size());
        assertEquals(EVENTO_ID, responses.get(0).getId());
        assertEquals(TITULO, responses.get(0).getTitulo());

        verify(eventoRepository,
                times(1)).listarPorUsuario(USUARIO_ID);
    }

    @Test
    @DisplayName("Deve retornar lista vazia ao listar eventos de usuário sem eventos")
    void deveRetornarListaVaziaAoListarEventosDeUsuarioSemEventos() {

        when(eventoRepository.listarPorUsuario(USUARIO_ID))
                .thenReturn(List.of());

        List<EventoResponse> responses =
                eventoService.listarPorUsuario(USUARIO_ID);

        assertTrue(responses.isEmpty());

        verify(eventoRepository,
                times(1)).listarPorUsuario(USUARIO_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao listar com usuário inválido")
    void deveLancarValidationExceptionAoListarComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> eventoService.listarPorUsuario(0L)
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(eventoRepository);
    }

    @Test
    @DisplayName("Deve buscar evento por ID quando pertencer ao usuário")
    void deveBuscarEventoPorIdQuandoPertencerAoUsuario() {

        mockarEventoValido();

        EventoResponse response =
                eventoService.buscarPorId(EVENTO_ID, USUARIO_ID);

        assertEquals(EVENTO_ID, response.getId());
        assertEquals(TITULO, response.getTitulo());

        verify(eventoRepository, times(1)).buscarPorId(EVENTO_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao buscar evento com usuário inválido")
    void deveLancarValidationExceptionAoBuscarEventoComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> eventoService.buscarPorId(EVENTO_ID, null)
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(eventoRepository);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao buscar evento com ID inválido")
    void deveLancarValidationExceptionAoBuscarEventoComIdInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> eventoService.buscarPorId(0L, USUARIO_ID)
        );

        assertEquals("ID do evento é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(eventoRepository);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao buscar evento inexistente")
    void deveLancarNotFoundExceptionAoBuscarEventoInexistente() {

        mockarEventoInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> eventoService.buscarPorId(
                        EVENTO_ID,
                        USUARIO_ID
                )
        );

        assertEquals("Evento não encontrado.",
                exception.getMessage());

        verify(eventoRepository,
                times(1)).buscarPorId(EVENTO_ID);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao buscar evento de outro usuário")
    void deveLancarNotFoundExceptionAoBuscarEventoDeOutroUsuario() {

        mockarEventoDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> eventoService.buscarPorId(
                        EVENTO_ID,
                        USUARIO_ID
                )
        );

        assertEquals(
                "Evento não encontrado.",
                exception.getMessage()
        );

        verify(eventoRepository,
                times(1)).buscarPorId(EVENTO_ID);
    }

    @Test
    @DisplayName("Deve atualizar evento quando pertencer ao usuário")
    void deveAtualizarEventoQuandoPertencerAoUsuario() {

        mockarEventoValido();

        when(eventoRepository.atualizar(any(Evento.class)))
                .thenReturn(criarEventoAtualizado());

        EventoResponse response =
                eventoService.atualizar(
                        EVENTO_ID,
                        criarRequestAtualizacaoValido(),
                        USUARIO_ID
                );

        assertEquals(TITULO_ATUALIZADO, response.getTitulo());
        assertEquals(DESCRICAO_ATUALIZADA, response.getDescricao());
        assertEquals(CATEGORIA_ATUALIZADA, response.getCategoria());

        verify(eventoRepository,
                times(1)).buscarPorId(EVENTO_ID);

        verify(eventoRepository,
                times(1)).atualizar(any(Evento.class));
    }

    @Test
    @DisplayName("Deve atualizar evento com dados tratados")
    void deveAtualizarEventoComDadosTratados() {

        mockarEventoValido();

        when(eventoRepository.atualizar(any(Evento.class)))
                .thenReturn(criarEventoAtualizado());

        eventoService.atualizar(
                EVENTO_ID,
                criarRequestAtualizacaoComEspacos(),
                USUARIO_ID
        );

        ArgumentCaptor<Evento> captor =
                ArgumentCaptor.forClass(Evento.class);

        verify(eventoRepository).atualizar(captor.capture());

        Evento eventoCapturado = captor.getValue();

        assertEquals(TITULO_ATUALIZADO,
                eventoCapturado.getTitulo());

        assertEquals(DESCRICAO_ATUALIZADA,
                eventoCapturado.getDescricao());

        assertEquals(CATEGORIA_ATUALIZADA,
                eventoCapturado.getCategoria());

        assertEquals(DATA_EVENTO,
                eventoCapturado.getDataEvento());
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao atualizar com request inválido")
    void deveLancarValidationExceptionAoAtualizarComRequestInvalido() {

        mockarEventoValido();

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> eventoService.atualizar(
                        EVENTO_ID,
                        criarRequestInvalidoSemTitulo(),
                        USUARIO_ID
                )
        );

        assertEquals("Título é obrigatório.",
                exception.getMessage());

        // O evento é buscado antes de validar (a regra da data depende dele),
        // mas nada é gravado.
        verify(eventoRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao atualizar evento inexistente")
    void deveLancarNotFoundExceptionAoAtualizarEventoInexistente() {

        mockarEventoInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> eventoService.atualizar(
                        EVENTO_ID,
                        criarRequestValido(),
                        USUARIO_ID
                )
        );

        assertEquals("Evento não encontrado.",
                exception.getMessage());

        verify(eventoRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao atualizar evento de outro usuário")
    void deveLancarNotFoundExceptionAoAtualizarEventoDeOutroUsuario() {

        mockarEventoDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> eventoService.atualizar(
                        EVENTO_ID,
                        criarRequestValido(),
                        USUARIO_ID
                )
        );

        assertEquals(
                "Evento não encontrado.",
                exception.getMessage()
        );

        verify(eventoRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("Deve excluir evento quando pertencer ao usuário")
    void deveExcluirEventoQuandoPertencerAoUsuario() {

        mockarEventoValido();

        eventoService.excluir(EVENTO_ID, USUARIO_ID);

        verify(eventoRepository,
                times(1)).excluir(EVENTO_ID);
    }

    @Test
    @DisplayName("Deve lançar ValidationException ao excluir evento com usuário inválido")
    void deveLancarValidationExceptionAoExcluirEventoComUsuarioInvalido() {

        ValidationException exception = assertThrows(
                ValidationException.class,
                () -> eventoService.excluir(EVENTO_ID, null)
        );

        assertEquals("Usuário autenticado é obrigatório.",
                exception.getMessage());

        verifyNoInteractions(eventoRepository);
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao excluir evento inexistente")
    void deveLancarNotFoundExceptionAoExcluirEventoInexistente() {

        mockarEventoInexistente();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> eventoService.excluir(EVENTO_ID, USUARIO_ID)
        );

        assertEquals("Evento não encontrado.",
                exception.getMessage());

        verify(eventoRepository, never()).excluir(any());
    }

    @Test
    @DisplayName("Deve lançar NotFoundException ao excluir evento de outro usuário")
    void deveLancarNotFoundExceptionAoExcluirEventoDeOutroUsuario() {

        mockarEventoDeOutroUsuario();

        NotFoundException exception = assertThrows(
                NotFoundException.class,
                () -> eventoService.excluir(EVENTO_ID, USUARIO_ID)
        );

        assertEquals(
                "Evento não encontrado.",
                exception.getMessage()
        );

        verify(eventoRepository, never()).excluir(any());
    }
    @Test
    @DisplayName("Deve listar eventos da semana para o Dashboard")
    void deveListarEventosDaSemana() {

        // Relógio fixo numa quarta-feira. Antes o evento era "daqui a 2 dias" a partir de hoje, e no
        // sábado e no domingo isso cai na semana SEGUINTE: o teste falhava só nesses dias.
        ZoneId recife = ZoneId.of("America/Recife");
        Agora.fixarParaTestes(Instant.parse("2026-11-11T15:00:00Z"), recife);

        List<EventoResponse> eventos;
        try {
            mockarListagemPorUsuario(new Evento(
                    EVENTO_ID, USUARIO_ID, TITULO, DESCRICAO, CATEGORIA,
                    LocalDateTime.of(2026, 11, 13, 10, 0) // sexta-feira da mesma semana
            ));

            eventos = eventoService.eventosDaSemana(USUARIO_ID);
        } finally {
            Agora.restaurarRelogio();
        }

        assertEquals(1, eventos.size());
        assertEquals(EVENTO_ID, eventos.get(0).getId());

        verify(eventoRepository)
                .listarPorUsuario(USUARIO_ID);
    }
    @Test
    @DisplayName("Deve retornar lista vazia quando não houver eventos da semana")
    void deveRetornarListaVaziaQuandoNaoHouverEventosDaSemana() {

        when(eventoRepository.listarPorUsuario(USUARIO_ID))
                .thenReturn(List.of());

        List<EventoResponse> eventos =
                eventoService.eventosDaSemana(USUARIO_ID);

        assertTrue(eventos.isEmpty());
    }
    @Test
    @DisplayName("Não deve listar eventos fora da semana")
    void naoDeveListarEventosForaDaSemana() {

        Evento evento = criarEventoValido();

        evento.setDataEvento(
                LocalDateTime.now().plusWeeks(2)
        );

        when(eventoRepository.listarPorUsuario(USUARIO_ID))
                .thenReturn(List.of(evento));

        List<EventoResponse> eventos =
                eventoService.eventosDaSemana(USUARIO_ID);

        assertTrue(eventos.isEmpty());
    }
    @Test
    @DisplayName("Deve lançar ValidationException ao consultar eventos da semana com usuário inválido")
    void deveLancarValidationExceptionAoConsultarEventosDaSemanaComUsuarioInvalido() {

        ValidationException exception =
                assertThrows(
                        ValidationException.class,
                        () -> eventoService.eventosDaSemana(null)
                );

        assertEquals(
                "Usuário autenticado é obrigatório.",
                exception.getMessage()
        );
    }
    private void mockarSalvarEvento(Evento evento) {
        when(eventoRepository.salvar(any(Evento.class)))
                .thenReturn(evento);
    }

    private void mockarEventoValido() {
        when(eventoRepository.buscarPorId(EVENTO_ID))
                .thenReturn(Optional.of(criarEventoValido()));
    }

    private void mockarEventoInexistente() {
        when(eventoRepository.buscarPorId(EVENTO_ID))
                .thenReturn(Optional.empty());
    }

    private void mockarEventoDeOutroUsuario() {
        when(eventoRepository.buscarPorId(EVENTO_ID))
                .thenReturn(Optional.of(criarEventoDeOutroUsuario()));
    }

    private void mockarListagemPorUsuario(Evento evento) {
        when(eventoRepository.listarPorUsuario(USUARIO_ID))
                .thenReturn(List.of(evento));
    }

    private EventoRequest criarRequestValido() {
        return new EventoRequest(
                TITULO,
                DESCRICAO,
                CATEGORIA,
                DATA_EVENTO
        );
    }

    private EventoRequest criarRequestComEspacos() {
        return new EventoRequest(
                " " + TITULO + " ",
                " " + DESCRICAO + " ",
                " prova ",
                DATA_EVENTO
        );
    }

    private EventoRequest criarRequestComDescricaoNula() {
        return new EventoRequest(
                TITULO,
                null,
                CATEGORIA,
                DATA_EVENTO
        );
    }

    private EventoRequest criarRequestInvalidoSemTitulo() {
        return new EventoRequest(
                "",
                DESCRICAO,
                CATEGORIA,
                DATA_EVENTO
        );
    }

    private EventoRequest criarRequestAtualizacaoValido() {
        return new EventoRequest(
                TITULO_ATUALIZADO,
                DESCRICAO_ATUALIZADA,
                "trabalho",
                DATA_EVENTO
        );
    }

    private EventoRequest criarRequestAtualizacaoComEspacos() {
        return new EventoRequest(
                " " + TITULO_ATUALIZADO + " ",
                " " + DESCRICAO_ATUALIZADA + " ",
                " trabalho ",
                DATA_EVENTO
        );
    }

    private Evento criarEventoValido() {
        return new Evento(
                EVENTO_ID,
                USUARIO_ID,
                TITULO,
                DESCRICAO,
                CATEGORIA,
                DATA_EVENTO
        );
    }

    private Evento criarEventoComDescricaoNula() {
        return new Evento(
                EVENTO_ID,
                USUARIO_ID,
                TITULO,
                null,
                CATEGORIA,
                DATA_EVENTO
        );
    }

    private Evento criarEventoAtualizado() {
        return new Evento(
                EVENTO_ID,
                USUARIO_ID,
                TITULO_ATUALIZADO,
                DESCRICAO_ATUALIZADA,
                CATEGORIA_ATUALIZADA,
                DATA_EVENTO
        );
    }

    private Evento criarEventoDeOutroUsuario() {
        Evento evento = criarEventoValido();
        evento.setUsuarioId(OUTRO_USUARIO_ID);
        return evento;
    }
}
