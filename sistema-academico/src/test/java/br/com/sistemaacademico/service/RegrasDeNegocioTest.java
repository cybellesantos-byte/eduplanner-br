package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.DashboardAtividadesResponse;
import br.com.sistemaacademico.dto.DisciplinaRequest;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EventoRequest;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusDisciplina;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.model.Evento;
import br.com.sistemaacademico.model.Tarefa;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import br.com.sistemaacademico.repository.EventoRepository;
import br.com.sistemaacademico.repository.TarefaRepository;
import br.com.sistemaacademico.validator.EventoValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Regras de negócio corrigidas (R1, R2, R5, 404 e média)")
class RegrasDeNegocioTest {

    private static final Long USUARIO_ID = 7L;

    @Mock
    private DisciplinaRepository disciplinaRepository;

    @Mock
    private TarefaRepository tarefaRepository;

    @Mock
    private EventoRepository eventoRepository;

    // ================================================================ R1

    private Disciplina disciplina(int totalAulas, int faltas) {
        return new Disciplina(
                1L, "Banco de Dados", "Professor Silva", 60, totalAulas, faltas,
                StatusDisciplina.EM_ANDAMENTO, null, USUARIO_ID,
                LocalDateTime.now(), LocalDateTime.now()
        );
    }

    private DisciplinaRequest pedidoDeDisciplina(int totalAulas) {
        return new DisciplinaRequest(
                "Banco de Dados", "Professor Silva", 60, totalAulas,
                StatusDisciplina.EM_ANDAMENTO, null
        );
    }

    @Test
    @DisplayName("R1: reduzir o total de aulas abaixo das faltas já registradas é recusado")
    void reduzirAulasAbaixoDasFaltasERecusado() {
        DisciplinaService service = new DisciplinaService(disciplinaRepository);
        when(disciplinaRepository.buscarPorId(1L)).thenReturn(Optional.of(disciplina(30, 20)));

        ValidationException erro = assertThrows(
                ValidationException.class,
                () -> service.atualizar(1L, pedidoDeDisciplina(10), USUARIO_ID)
        );

        assertTrue(erro.getMessage().contains("(10)"), erro.getMessage());
        assertTrue(erro.getMessage().contains("(20)"), erro.getMessage());
        verify(disciplinaRepository, never()).atualizar(any());
    }

    @Test
    @DisplayName("R1: total de aulas igual às faltas é aceito (limite)")
    void aulasIguaisAsFaltasEAceito() {
        DisciplinaService service = new DisciplinaService(disciplinaRepository);
        when(disciplinaRepository.buscarPorId(1L)).thenReturn(Optional.of(disciplina(30, 20)));

        DisciplinaResponse resposta = assertDoesNotThrow(
                () -> service.atualizar(1L, pedidoDeDisciplina(20), USUARIO_ID)
        );

        assertEquals(0.0, resposta.getPercentualFrequencia());
    }

    @Test
    @DisplayName("R1: aumentar o total de aulas continua permitido")
    void aumentarAsAulasEPermitido() {
        DisciplinaService service = new DisciplinaService(disciplinaRepository);
        when(disciplinaRepository.buscarPorId(1L)).thenReturn(Optional.of(disciplina(30, 20)));

        assertDoesNotThrow(() -> service.atualizar(1L, pedidoDeDisciplina(40), USUARIO_ID));
        verify(disciplinaRepository).atualizar(any());
    }

    @Test
    @DisplayName("404: disciplina que não existe vira NotFoundException, e não erro de validação")
    void disciplinaInexistenteEhNaoEncontrada() {
        DisciplinaService service = new DisciplinaService(disciplinaRepository);
        when(disciplinaRepository.buscarPorId(99L)).thenReturn(Optional.empty());

        NotFoundException erro = assertThrows(
                NotFoundException.class,
                () -> service.buscarPorId(99L, USUARIO_ID)
        );

        assertEquals("Disciplina não encontrada.", erro.getMessage());
    }

    @Test
    @DisplayName("Média: a resposta sempre traz 2 casas decimais (8.5 vira 8.50)")
    void mediaSempreComDuasCasas() {
        DisciplinaService service = new DisciplinaService(disciplinaRepository);
        when(disciplinaRepository.salvar(any())).thenAnswer(i -> i.getArgument(0));

        DisciplinaResponse resposta = service.cadastrar(
                new DisciplinaRequest(
                        "Banco de Dados", "Professor Silva", 60, 30,
                        StatusDisciplina.EM_ANDAMENTO, new BigDecimal("8.5")
                ),
                USUARIO_ID
        );

        assertEquals("8.50", resposta.getMedia().toPlainString());
    }

    @Test
    @DisplayName("Média nula continua nula")
    void mediaNulaContinuaNula() {
        DisciplinaService service = new DisciplinaService(disciplinaRepository);
        when(disciplinaRepository.salvar(any())).thenAnswer(i -> i.getArgument(0));

        DisciplinaResponse resposta = service.cadastrar(pedidoDeDisciplina(30), USUARIO_ID);

        assertEquals(null, resposta.getMedia());
    }

    // ================================================================ R2

    private Tarefa tarefa(long id, StatusTarefa status) {
        return new Tarefa(
                id, "Tarefa " + id, null, LocalDate.now().plusDays(10),
                PrioridadeTarefa.MEDIA, status, USUARIO_ID, null,
                LocalDateTime.now(), LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("R2: 'pendentes' é tudo o que não foi concluído (pendente, em andamento e atrasada)")
    void pendentesContaTudoQueNaoEstaConcluido() {
        TarefaService service = new TarefaService(tarefaRepository, disciplinaRepository);
        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID)).thenReturn(List.of(
                tarefa(1, StatusTarefa.CONCLUIDA),
                tarefa(2, StatusTarefa.PENDENTE),
                tarefa(3, StatusTarefa.EM_ANDAMENTO),
                tarefa(4, StatusTarefa.EM_ANDAMENTO),
                tarefa(5, StatusTarefa.ATRASADA)
        ));

        assertEquals(4, service.tarefasPendentes(USUARIO_ID));
        assertEquals(1, service.tarefasConcluidas(USUARIO_ID));
    }

    @Test
    @DisplayName("R2: com 1 concluída em 5 tarefas, o progresso geral é 20% (antes mostrava 50%)")
    void progressoGeralReflteTodasAsTarefas() {
        TarefaService tarefaService = new TarefaService(tarefaRepository, disciplinaRepository);
        when(tarefaRepository.listarPorUsuarioId(USUARIO_ID)).thenReturn(List.of(
                tarefa(1, StatusTarefa.CONCLUIDA),
                tarefa(2, StatusTarefa.PENDENTE),
                tarefa(3, StatusTarefa.EM_ANDAMENTO),
                tarefa(4, StatusTarefa.EM_ANDAMENTO),
                tarefa(5, StatusTarefa.ATRASADA)
        ));

        ProgressoService progresso = new ProgressoService(
                tarefaService
        );
        assertEquals(20, progresso.obterProgressoGeral(USUARIO_ID));
    }

    // ================================================================ R5

    private EventoRequest pedidoDeEvento(String titulo, String descricao, LocalDateTime data) {
        return new EventoRequest(titulo, descricao, "PROVA", data);
    }

    @Test
    @DisplayName("R5: corrigir a descrição de um evento que já passou é permitido (a data não mudou)")
    void editarEventoPassadoSemMudarADataEPermitido() {
        LocalDateTime dataPassada = LocalDateTime.now().minusDays(2).withNano(0);

        assertDoesNotThrow(() -> EventoValidator.validarAtualizacao(
                pedidoDeEvento("Prova de POO", "descrição corrigida", dataPassada),
                dataPassada
        ));
    }

    @Test
    @DisplayName("R5: a data é comparada em segundos (milissegundos a mais não contam como mudança)")
    void comparacaoDeDataIgnoraFracoesDeSegundo() {
        LocalDateTime dataNoBanco = LocalDateTime.now().minusDays(2).withNano(0);

        assertDoesNotThrow(() -> EventoValidator.validarAtualizacao(
                pedidoDeEvento("Prova de POO", null, dataNoBanco.plusNanos(123_000_000)),
                dataNoBanco
        ));
    }

    @Test
    @DisplayName("R5: mudar a data de um evento para o passado continua proibido")
    void mudarADataParaOPassadoEProibido() {
        LocalDateTime dataFutura = LocalDateTime.now().plusDays(5);

        ValidationException erro = assertThrows(
                ValidationException.class,
                () -> EventoValidator.validarAtualizacao(
                        pedidoDeEvento("Prova de POO", null, LocalDateTime.now().minusDays(1)),
                        dataFutura
                )
        );

        assertEquals("A nova data do evento não pode estar no passado.", erro.getMessage());
    }

    @Test
    @DisplayName("R5: mudar a data para o futuro é permitido")
    void mudarADataParaOFuturoEPermitido() {
        assertDoesNotThrow(() -> EventoValidator.validarAtualizacao(
                pedidoDeEvento("Prova de POO", null, LocalDateTime.now().plusDays(3)),
                LocalDateTime.now().minusDays(2)
        ));
    }

    @Test
    @DisplayName("R5: as outras validações da edição continuam valendo (título, categoria, data)")
    void demaisValidacoesContinuam() {
        LocalDateTime data = LocalDateTime.now().plusDays(1);

        assertThrows(ValidationException.class, () -> EventoValidator.validarAtualizacao(
                pedidoDeEvento("  ", null, data), data));
        assertThrows(ValidationException.class, () -> EventoValidator.validarAtualizacao(
                new EventoRequest("Prova", null, "INEXISTENTE", data), data));
        assertThrows(ValidationException.class, () -> EventoValidator.validarAtualizacao(
                pedidoDeEvento("Prova", null, null), data));
        assertThrows(ValidationException.class, () -> EventoValidator.validarAtualizacao(
                null, data));
    }

    @Test
    @DisplayName("R5: pelo serviço, editar só a descrição de um evento passado grava a alteração")
    void servicoEditaEventoPassado() {
        EventoService service = new EventoService(eventoRepository);
        LocalDateTime dataPassada = LocalDateTime.now().minusDays(2).withNano(0);
        Evento existente = new Evento(5L, USUARIO_ID, "Prova de POO", "original", "PROVA", dataPassada);

        when(eventoRepository.buscarPorId(5L)).thenReturn(Optional.of(existente));
        when(eventoRepository.atualizar(any())).thenAnswer(i -> i.getArgument(0));

        var resposta = service.atualizar(
                5L,
                pedidoDeEvento("Prova de POO", "corrigida depois", dataPassada),
                USUARIO_ID
        );

        assertEquals("corrigida depois", resposta.getDescricao());
        verify(eventoRepository).atualizar(any());
    }

    @Test
    @DisplayName("404: evento que não existe vira NotFoundException")
    void eventoInexistenteEhNaoEncontrado() {
        EventoService service = new EventoService(eventoRepository);
        when(eventoRepository.buscarPorId(99L)).thenReturn(Optional.empty());

        assertThrows(
                NotFoundException.class,
                () -> service.atualizar(
                        99L,
                        pedidoDeEvento("Prova", null, LocalDateTime.now().plusDays(1)),
                        USUARIO_ID
                )
        );
    }
}
