package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.MetaDeQuantidadeResponse;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.MetaDeQuantidade;
import br.com.sistemaacademico.repository.MetaDeQuantidadeRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("MetaDeQuantidadeService (\"ler 100 páginas\": prazo e disciplina opcionais)")
class MetaDeQuantidadeServiceTest {

    private static final ZoneId RECIFE = ZoneId.of("America/Recife");
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 18);

    private static final Long ANA = 1L;
    private static final Long CALCULO = 10L;

    private MetaDeQuantidadeRepository repositorio;
    private DisciplinaService disciplinas;
    private MetaDeQuantidadeService servico;

    @BeforeEach
    void preparar() {
        Agora.fixarParaTestes(HOJE.atTime(12, 0).atZone(RECIFE).toInstant(), RECIFE);

        repositorio = mock(MetaDeQuantidadeRepository.class);
        disciplinas = mock(DisciplinaService.class);
        servico = new MetaDeQuantidadeService(repositorio, disciplinas);

        when(disciplinas.listarPorUsuario(ANA)).thenReturn(List.of(
                new DisciplinaResponse(CALCULO, "Cálculo", "Prof", 60, 30, 0, 100.0, null, null)));
        when(repositorio.salvar(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void restaurar() {
        Agora.restaurarRelogio();
    }

    // ------------------------------------------------------------ cadastrar

    @Test
    @DisplayName("Cria meta sem prazo e sem disciplina, com o texto aparado e o feito começando em zero")
    void criaSemPrazoNemDisciplina() {
        MetaDeQuantidade meta = servico.cadastrar(ANA, "  Ler o livro  ", " páginas ", 100, null, null);

        assertEquals("Ler o livro", meta.getTitulo());
        assertEquals("páginas", meta.getUnidade());
        assertEquals(100, meta.getAlvo());
        assertEquals(0, meta.getAtual());
        assertNull(meta.getPrazo());
        assertNull(meta.getDisciplinaId());
    }

    @Test
    @DisplayName("Aceita prazo e disciplina da própria pessoa")
    void criaComPrazoEDisciplina() {
        LocalDate prazo = HOJE.plusDays(30);

        MetaDeQuantidade meta = servico.cadastrar(ANA, "Exercícios", "exercícios", 50, prazo, CALCULO);

        assertEquals(prazo, meta.getPrazo());
        assertEquals(CALCULO, meta.getDisciplinaId());
    }

    @Test
    @DisplayName("Recusa título vazio ou longo, unidade vazia ou longa, quantidade fora de 1 a 1.000.000 e disciplina alheia")
    void recusaEntradasRuins() {
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, "   ", "p", 10, null, null));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, null, "p", 10, null, null));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, "a".repeat(121), "p", 10, null, null));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, "Ler", " ", 10, null, null));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, "Ler", "u".repeat(31), 10, null, null));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, "Ler", "p", 0, null, null));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, "Ler", "p", -3, null, null));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, "Ler", "p", 1_000_001, null, null));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, "Ler", "p", null, null, null));
        assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, "Ler", "p", 10, null, 999L));
        assertThrows(ValidationException.class, () -> servico.cadastrar(null, "Ler", "p", 10, null, null));

        verify(repositorio, never()).salvar(any());

        // os limites exatos passam
        servico.cadastrar(ANA, "a".repeat(120), "u".repeat(30), 1_000_000, null, null);
        servico.cadastrar(ANA, "Ler", "p", 1, null, null);
    }

    // ------------------------------------------------------------ atualizar

    @Test
    @DisplayName("Editar não mexe no que já foi feito; meta de outra pessoa é tratada como inexistente")
    void editar() {
        MetaDeQuantidade existente = new MetaDeQuantidade(5L, ANA, "Ler", "páginas", 100, 40, null, null);
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.of(existente));
        when(repositorio.atualizar(any())).thenReturn(true);

        servico.atualizar(5L, ANA, "Ler o livro todo", "páginas", 200, HOJE.plusDays(5), CALCULO);

        assertEquals("Ler o livro todo", existente.getTitulo());
        assertEquals(200, existente.getAlvo());
        assertEquals(40, existente.getAtual(), "o feito não pode mudar ao editar");
        assertEquals(CALCULO, existente.getDisciplinaId());

        assertThrows(NotFoundException.class, () -> servico.atualizar(6L, ANA, "x", "p", 1, null, null));
        verify(repositorio, never()).atualizar(new MetaDeQuantidade(6L, ANA, "x", "p", 1, 0, null, null));
    }

    // ------------------------------------------------------------ somar

    @Test
    @DisplayName("Somar entrega o valor ao repositório (que soma no banco); zero, vazio e valores enormes são recusados")
    void somar() {
        when(repositorio.somar(5L, ANA, 20)).thenReturn(
                Optional.of(new MetaDeQuantidade(5L, ANA, "Ler", "páginas", 100, 20, null, null)));

        assertEquals(20, servico.somar(5L, ANA, 20).getAtual());

        assertThrows(ValidationException.class, () -> servico.somar(5L, ANA, 0));
        assertThrows(ValidationException.class, () -> servico.somar(5L, ANA, null));
        assertThrows(ValidationException.class, () -> servico.somar(5L, ANA, 1_000_001));
        assertThrows(ValidationException.class, () -> servico.somar(5L, ANA, -1_000_001));
        assertThrows(ValidationException.class, () -> servico.somar(5L, ANA, Integer.MIN_VALUE));
        verify(repositorio, never()).somar(any(), any(), org.mockito.ArgumentMatchers.eq(0));
    }

    @Test
    @DisplayName("Somar em meta que não é da pessoa dá \"não encontrada\"")
    void somarEmMetaAlheia() {
        when(repositorio.somar(anyLong(), any(), anyInt())).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> servico.somar(5L, ANA, 1));
    }

    // ------------------------------------------------------------ excluir

    @Test
    @DisplayName("Excluir meta inexistente ou alheia dá \"não encontrada\"")
    void excluir() {
        when(repositorio.excluir(5L, ANA)).thenReturn(true);

        servico.excluir(5L, ANA);

        assertThrows(NotFoundException.class, () -> servico.excluir(6L, ANA));
    }

    // ------------------------------------------------------------ listar

    @Test
    @DisplayName("Lista com o nome da disciplina, as em andamento antes das cumpridas, e marca a atrasada")
    void listar() {
        when(repositorio.listarPorUsuario(ANA)).thenReturn(List.of(
                new MetaDeQuantidade(1L, ANA, "Cumprida", "p", 10, 10, null, null),
                new MetaDeQuantidade(2L, ANA, "Atrasada", "p", 10, 3, HOJE.minusDays(1), CALCULO),
                new MetaDeQuantidade(3L, ANA, "Hoje", "p", 10, 0, HOJE, null),
                new MetaDeQuantidade(4L, ANA, "Cumprida com prazo vencido", "p", 10, 12, HOJE.minusDays(9), null)));

        List<MetaDeQuantidadeResponse> lista = servico.listarPorUsuario(ANA);

        assertEquals(List.of("Atrasada", "Hoje", "Cumprida", "Cumprida com prazo vencido"),
                lista.stream().map(MetaDeQuantidadeResponse::titulo).toList());

        assertEquals("Cálculo", lista.get(0).disciplinaNome());
        assertTrue(lista.get(0).atrasada());
        assertFalse(lista.get(1).atrasada(), "o prazo de hoje ainda não passou");
        assertFalse(lista.get(3).atrasada(), "meta cumprida nunca fica atrasada");
    }

    @Test
    @DisplayName("Textos e barra: \"20 de 100 páginas\", faltam 80, 20%; passar da meta não estoura a barra")
    void textos() {
        MetaDeQuantidadeResponse r = new MetaDeQuantidadeResponse(1L, "Ler", "páginas", 100, 20, null, null, null, false);

        assertEquals("20 de 100 páginas", r.progressoTexto());
        assertEquals("faltam 80", r.faltaTexto());
        assertEquals(20, r.percentual());
        assertFalse(r.cumprida());
        assertNull(r.prazoTexto());
        assertEquals("", r.prazoCampo());

        MetaDeQuantidadeResponse cheia = new MetaDeQuantidadeResponse(1L, "Ler", "páginas", 100, 150,
                LocalDate.of(2030, 5, 7), null, null, false);

        assertEquals(100, cheia.percentual());
        assertEquals("meta cumprida", cheia.faltaTexto());
        assertEquals("07/05/2030", cheia.prazoTexto());
        assertEquals("2030-05-07", cheia.prazoCampo());
    }

    private static long anyLong() {
        return org.mockito.ArgumentMatchers.anyLong();
    }
}
