package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.EventoRequest;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.model.Evento;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import br.com.sistemaacademico.repository.EventoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Evento ligado a uma disciplina")
class EventoComDisciplinaTest {

    private static final Long DONO = 1L;
    private static final Long OUTRA_PESSOA = 2L;
    private static final Long DISCIPLINA = 10L;

    private EventoRepository eventos;
    private DisciplinaRepository disciplinas;
    private EventoService servico;

    @BeforeEach
    void preparar() {
        eventos = mock(EventoRepository.class);
        disciplinas = mock(DisciplinaRepository.class);
        servico = new EventoService(eventos, disciplinas);
        when(eventos.salvar(any(Evento.class))).thenAnswer(i -> i.getArgument(0));
    }

    private static EventoRequest pedido(Long disciplinaId) {
        EventoRequest request = new EventoRequest("Prova 1", null, "PROVA", Agora.agora().plusDays(10));
        request.setDisciplinaId(disciplinaId);
        return request;
    }

    private void disciplinaDe(Long usuarioId) {
        Disciplina disciplina = mock(Disciplina.class);
        when(disciplina.getUsuarioId()).thenReturn(usuarioId);
        when(disciplinas.buscarPorId(DISCIPLINA)).thenReturn(Optional.of(disciplina));
    }

    @Test
    @DisplayName("com disciplina da própria pessoa: salva ligado a ela")
    void salvaComADisciplinaDaPessoa() {
        disciplinaDe(DONO);

        EventoResponse salvo = servico.cadastrar(pedido(DISCIPLINA), DONO);

        ArgumentCaptor<Evento> capturado = ArgumentCaptor.forClass(Evento.class);
        verify(eventos).salvar(capturado.capture());
        assertEquals(DISCIPLINA, capturado.getValue().getDisciplinaId());
        assertEquals(DISCIPLINA, salvo.getDisciplinaId());
    }

    @Test
    @DisplayName("disciplina de outra pessoa é recusada e nada é salvo")
    void recusaDisciplinaDeOutraPessoa() {
        disciplinaDe(OUTRA_PESSOA);

        assertThrows(ValidationException.class, () -> servico.cadastrar(pedido(DISCIPLINA), DONO));

        verify(eventos, never()).salvar(any());
    }

    @Test
    @DisplayName("disciplina que não existe é recusada")
    void recusaDisciplinaInexistente() {
        when(disciplinas.buscarPorId(DISCIPLINA)).thenReturn(Optional.empty());

        assertThrows(ValidationException.class, () -> servico.cadastrar(pedido(DISCIPLINA), DONO));

        verify(eventos, never()).salvar(any());
    }

    @Test
    @DisplayName("sem disciplina continua valendo (ela é opcional)")
    void semDisciplinaFunciona() {
        servico.cadastrar(pedido(null), DONO);

        ArgumentCaptor<Evento> capturado = ArgumentCaptor.forClass(Evento.class);
        verify(eventos).salvar(capturado.capture());
        assertNull(capturado.getValue().getDisciplinaId());
    }

    @Test
    @DisplayName("listar por disciplina traz só os dela, do mais próximo ao mais distante")
    void listaSoOsDaDisciplinaEmOrdem() {
        LocalDateTime base = Agora.agora().plusDays(1);
        when(eventos.listarPorUsuario(DONO)).thenReturn(List.of(
                evento(1L, "Depois", base.plusDays(5), DISCIPLINA),
                evento(2L, "De outra", base.plusDays(1), 99L),
                evento(3L, "Sem disciplina", base.plusDays(2), null),
                evento(4L, "Antes", base.plusDays(1), DISCIPLINA)));

        List<EventoResponse> lista = servico.listarPorDisciplina(DISCIPLINA, DONO);

        assertEquals(List.of("Antes", "Depois"), lista.stream().map(EventoResponse::getTitulo).toList());
    }

    private static Evento evento(Long id, String titulo, LocalDateTime quando, Long disciplinaId) {
        Evento evento = new Evento(id, DONO, titulo, null, "PROVA", quando);
        evento.setDisciplinaId(disciplinaId);
        return evento;
    }
}
