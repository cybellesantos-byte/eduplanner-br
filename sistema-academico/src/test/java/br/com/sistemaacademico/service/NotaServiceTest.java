package br.com.sistemaacademico.service;

import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.repository.NotaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Notas por avaliação")
class NotaServiceTest {

    private static final Long USUARIO = 1L;
    private static final Long DISCIPLINA = 10L;

    private DisciplinaService disciplinaService;
    private NotaRepository repositorio;
    private NotaService servico;

    @BeforeEach
    void preparar() {
        disciplinaService = mock(DisciplinaService.class);
        repositorio = mock(NotaRepository.class);
        servico = new NotaService(disciplinaService, repositorio);
    }

    @Test
    @DisplayName("Aceita vírgula, grava a nota e recalcula a média")
    void lancaComVirgula() {
        servico.lancar(DISCIPLINA, "  Prova 1 ", "8,5", "", USUARIO);

        verify(repositorio).salvar(DISCIPLINA, "Prova 1", new BigDecimal("8.5"), BigDecimal.ONE);
        verify(repositorio).recalcularMedia(DISCIPLINA);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "-1", "10,01", "11", "7,123"})
    @DisplayName("Recusa nota inválida sem gravar nada")
    void recusaValorInvalido(String valor) {
        assertThrows(ValidationException.class, () -> servico.lancar(DISCIPLINA, "Prova", valor, "1", USUARIO));
        verify(repositorio, never()).salvar(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Grava o peso informado, com vírgula")
    void gravaPeso() {
        servico.lancar(DISCIPLINA, "Prova", "7", "2,5", USUARIO);

        verify(repositorio).salvar(DISCIPLINA, "Prova", new BigDecimal("7"), new BigDecimal("2.5"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc", "101", "1,234"})
    @DisplayName("Recusa peso inválido sem gravar nada")
    void recusaPesoInvalido(String peso) {
        assertThrows(ValidationException.class, () -> servico.lancar(DISCIPLINA, "Prova", "7", peso, USUARIO));
        verify(repositorio, never()).salvar(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Exige o nome da avaliação")
    void exigeDescricao() {
        assertThrows(ValidationException.class, () -> servico.lancar(DISCIPLINA, "   ", "7", "1", USUARIO));
        verify(repositorio, never()).salvar(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Disciplina de outra pessoa: não lança nem apaga")
    void disciplinaDeOutraPessoa() {
        when(disciplinaService.buscarPorId(DISCIPLINA, USUARIO)).thenThrow(new NotFoundException("não"));

        assertThrows(NotFoundException.class, () -> servico.lancar(DISCIPLINA, "Prova", "7", "1", USUARIO));
        assertThrows(NotFoundException.class, () -> servico.excluir(DISCIPLINA, 5L, USUARIO));
        verify(repositorio, never()).salvar(any(), any(), any(), any());
        verify(repositorio, never()).excluir(any(), any());
    }

    @Test
    @DisplayName("Apagar nota que não é desta disciplina dá \"não encontrada\"")
    void apagarNotaInexistente() {
        assertThrows(NotFoundException.class, () -> servico.excluir(DISCIPLINA, 5L, USUARIO));
        verify(repositorio, never()).recalcularMedia(any());
    }
}
