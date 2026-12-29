package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.DisciplinaRequest;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.enums.SituacaoDeFaltas;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("DisciplinaService: faltas permitidas")
class FaltasPermitidasServiceTest {

    private static final Long ANA = 1L;
    private static final Long DISCIPLINA = 10L;

    private DisciplinaRepository repositorio;
    private DisciplinaService servico;

    @BeforeEach
    void preparar() {
        repositorio = mock(DisciplinaRepository.class);
        servico = new DisciplinaService(repositorio);

        when(repositorio.salvar(any())).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    @DisplayName("Cadastrar guarda o limite informado; sem limite, fica vazio")
    void cadastra() {
        assertEquals(15, servico.cadastrar(pedido(15), ANA).getFaltasPermitidas());
        assertNull(servico.cadastrar(pedido(null), ANA).getFaltasPermitidas());
    }

    @Test
    @DisplayName("Limite acima do total de aulas é recusado e nada é salvo")
    void recusaLimiteInvalido() {
        assertThrows(ValidationException.class, () -> servico.cadastrar(pedido(31), ANA));
        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Atualizar troca o limite; atualizar sem limite remove o que existia")
    void atualiza() {
        Disciplina existente = disciplina(2, 10);
        when(repositorio.buscarPorId(DISCIPLINA)).thenReturn(Optional.of(existente));

        assertEquals(20, servico.atualizar(DISCIPLINA, pedido(20), ANA).getFaltasPermitidas());
        assertEquals(20, existente.getFaltasPermitidas());

        assertNull(servico.atualizar(DISCIPLINA, pedido(null), ANA).getFaltasPermitidas());
        assertNull(existente.getFaltasPermitidas());
    }

    @Test
    @DisplayName("Reduzir o total de aulas abaixo do limite é recusado")
    void totalMenorQueOLimite() {
        when(repositorio.buscarPorId(DISCIPLINA)).thenReturn(Optional.of(disciplina(0, 10)));

        DisciplinaRequest pedido = new DisciplinaRequest("Cálculo", "Prof. A", 60, 8);
        pedido.setFaltasPermitidas(10);

        assertThrows(ValidationException.class, () -> servico.atualizar(DISCIPLINA, pedido, ANA));
        verify(repositorio, never()).atualizar(any());
    }

    @Test
    @DisplayName("Lançar uma falta mantém o limite e a situação acompanha: passar do limite só avisa")
    void lancarFaltaMantemOLimite() {
        Disciplina existente = disciplina(2, 3);
        when(repositorio.buscarPorId(DISCIPLINA)).thenReturn(Optional.of(existente));
        when(repositorio.somarFaltas(DISCIPLINA, ANA, 1)).thenReturn(true);

        DisciplinaResponse noLimite = servico.ajustarFaltas(DISCIPLINA, 1, ANA);
        assertEquals(3, noLimite.getFaltasPermitidas());
        assertEquals(SituacaoDeFaltas.NO_LIMITE, noLimite.getSituacaoFaltas());

        DisciplinaResponse acima = servico.ajustarFaltas(DISCIPLINA, 1, ANA);
        assertEquals(SituacaoDeFaltas.EXCEDIDO, acima.getSituacaoFaltas(), "não bloqueia, só avisa");

        // a soma vai pelo banco e só mexe na coluna das faltas: o limite nem é tocado
        verify(repositorio, org.mockito.Mockito.times(2)).somarFaltas(DISCIPLINA, ANA, 1);
        assertEquals(3, existente.getFaltasPermitidas(), "o limite não se perde ao lançar falta");
    }

    private static DisciplinaRequest pedido(Integer permitidas) {
        DisciplinaRequest pedido = new DisciplinaRequest("Cálculo", "Prof. A", 60, 30);
        pedido.setFaltasPermitidas(permitidas);
        return pedido;
    }

    private static Disciplina disciplina(int faltas, Integer permitidas) {
        Disciplina d = new Disciplina(DISCIPLINA, "Cálculo", "Prof. A", 60, 30, faltas, ANA,
                LocalDateTime.of(2026, 1, 1, 8, 0), LocalDateTime.of(2026, 1, 1, 8, 0));
        d.setFaltasPermitidas(permitidas);
        return d;
    }
}
