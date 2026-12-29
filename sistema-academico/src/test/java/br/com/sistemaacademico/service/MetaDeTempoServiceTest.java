package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.MetaDeTempoResponse;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.MetaDeTempo;
import br.com.sistemaacademico.model.SessaoEstudo;
import br.com.sistemaacademico.repository.MetaDeTempoRepository;
import br.com.sistemaacademico.repository.SessaoEstudoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("MetaDeTempoService (o estudado vem do cronômetro; uma meta por disciplina)")
class MetaDeTempoServiceTest {

    private static final ZoneId RECIFE = ZoneId.of("America/Recife");

    /** Quarta-feira: a semana vai de 16 a 22 de novembro de 2026. */
    private static final LocalDate QUARTA = LocalDate.of(2026, 11, 18);
    private static final LocalDate SEGUNDA = LocalDate.of(2026, 11, 16);

    private static final Long ANA = 1L;
    private static final Long CALCULO = 10L;
    private static final Long ALGORITMOS = 11L;

    private MetaDeTempoRepository repositorio;
    private SessaoEstudoRepository sessoes;
    private DisciplinaService disciplinas;
    private MetaDeTempoService servico;

    @BeforeEach
    void preparar() {
        Agora.fixarParaTestes(QUARTA.atTime(12, 0).atZone(RECIFE).toInstant(), RECIFE);

        repositorio = mock(MetaDeTempoRepository.class);
        sessoes = mock(SessaoEstudoRepository.class);
        disciplinas = mock(DisciplinaService.class);
        servico = new MetaDeTempoService(repositorio, sessoes, disciplinas);

        when(disciplinas.listarPorUsuario(ANA)).thenReturn(List.of(
                disciplina(CALCULO, "Cálculo"), disciplina(ALGORITMOS, "Algoritmos")));
        when(repositorio.salvar(any())).thenAnswer(i -> i.getArgument(0));
    }

    @AfterEach
    void restaurar() {
        Agora.restaurarRelogio();
    }

    // ------------------------------------------------------------ o estudado

    @Test
    @DisplayName("A meta geral soma todo o estudo da semana; a de disciplina, só o daquela disciplina")
    void somaDaSemana() {
        when(repositorio.listarPorUsuario(ANA)).thenReturn(List.of(
                new MetaDeTempo(1L, ANA, null, 600),
                new MetaDeTempo(2L, ANA, CALCULO, 240)));

        when(sessoes.listarEncerradas(ANA, inicioDa(SEGUNDA), inicioDa(SEGUNDA.plusWeeks(1)))).thenReturn(List.of(
                sessao(CALCULO, 3600),
                sessao(CALCULO, 1800),
                sessao(ALGORITMOS, 1200),
                sessao(null, 600),
                sessao(CALCULO, null)));   // em andamento: não conta

        List<MetaDeTempoResponse> metas = servico.daSemana(ANA);

        MetaDeTempoResponse geral = metas.get(0);
        assertEquals("Geral (todo o estudo)", geral.nome());
        assertEquals(7200, geral.estudadoSeg(), "1h + 30min + 20min + 10min");
        assertEquals("2h", geral.estudadoTexto());
        assertEquals(20, geral.percentual());
        assertEquals("faltam 8h", geral.faltaTexto());

        MetaDeTempoResponse deCalculo = metas.get(1);
        assertEquals("Cálculo", deCalculo.nome());
        assertEquals(5400, deCalculo.estudadoSeg(), "só as sessões de Cálculo");
        assertEquals("1h 30min", deCalculo.estudadoTexto());
        assertEquals(37, deCalculo.percentual());
        assertFalse(deCalculo.cumprida());
    }

    @Test
    @DisplayName("Passar da meta conta como cumprida e a barra para em 100%")
    void metaCumprida() {
        when(repositorio.listarPorUsuario(ANA)).thenReturn(List.of(new MetaDeTempo(1L, ANA, null, 60)));
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(sessao(null, 5400)));

        MetaDeTempoResponse meta = servico.daSemana(ANA).get(0);

        assertTrue(meta.cumprida());
        assertEquals(100, meta.percentual());
        assertEquals("meta cumprida", meta.faltaTexto());
    }

    @Test
    @DisplayName("Sem metas, nem consulta as sessões")
    void semMetas() {
        when(repositorio.listarPorUsuario(ANA)).thenReturn(List.of());

        assertTrue(servico.daSemana(ANA).isEmpty());
        verify(sessoes, never()).listarEncerradas(any(), any(), any());
    }

    // ------------------------------------------------------------- as regras

    @Test
    @DisplayName("A meta vai de 30 minutos a 168 horas por semana")
    void limites() {
        when(repositorio.listarPorUsuario(ANA)).thenReturn(List.of());

        for (Integer invalido : new Integer[]{null, 29, 10081}) {
            assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, null, invalido), "" + invalido);
        }

        assertEquals(30, servico.cadastrar(ANA, null, 30).getMinutosPorSemana());
        assertEquals(10080, servico.cadastrar(ANA, CALCULO, 10080).getMinutosPorSemana());
    }

    @Test
    @DisplayName("Disciplina de outra pessoa é recusada")
    void disciplinaDeOutraPessoa() {
        when(repositorio.listarPorUsuario(ANA)).thenReturn(List.of());

        ValidationException erro = assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, 999L, 60));

        assertEquals("Disciplina inválida.", erro.getMessage());
        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Uma só meta geral e uma meta por disciplina")
    void semRepetir() {
        when(repositorio.listarPorUsuario(ANA)).thenReturn(List.of(
                new MetaDeTempo(1L, ANA, null, 600),
                new MetaDeTempo(2L, ANA, CALCULO, 240)));

        assertEquals("Você já tem uma meta geral. Edite a que existe.",
                assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, null, 60)).getMessage());
        assertEquals("Essa disciplina já tem uma meta. Edite a que existe.",
                assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, CALCULO, 60)).getMessage());

        // outra disciplina pode
        assertEquals(ALGORITMOS, servico.cadastrar(ANA, ALGORITMOS, 60).getDisciplinaId());
    }

    @Test
    @DisplayName("Duas metas criadas ao mesmo tempo: o índice único do banco recusa e a pessoa vê a mensagem amigável, não um erro 500")
    void corridaNoBancoViraMensagemAmigavel() {
        // a conferência do serviço passou (lista vazia), mas outro pedido gravou antes: o banco diz 23505
        when(repositorio.listarPorUsuario(ANA)).thenReturn(List.of());
        RepositoryException duplicada =
                new RepositoryException("Erro ao salvar meta.", new SQLException("duplicate key", "23505"));
        when(repositorio.salvar(any())).thenThrow(duplicada);

        assertEquals("Essa disciplina já tem uma meta. Edite a que existe.",
                assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, CALCULO, 60)).getMessage());
        assertEquals("Você já tem uma meta geral. Edite a que existe.",
                assertThrows(ValidationException.class, () -> servico.cadastrar(ANA, null, 60)).getMessage());
    }

    @Test
    @DisplayName("Outros erros do banco continuam sendo erro (só a duplicidade é traduzida)")
    void outrosErrosDoBancoNaoSaoEngolidos() {
        when(repositorio.listarPorUsuario(ANA)).thenReturn(List.of());
        when(repositorio.salvar(any())).thenThrow(
                new RepositoryException("Erro ao salvar meta.", new SQLException("conexão caiu", "08006")));

        assertThrows(RepositoryException.class, () -> servico.cadastrar(ANA, CALCULO, 60));
    }

    @Test
    @DisplayName("Editar a própria meta sem trocar a disciplina não conta como repetida; trocar para uma ocupada, sim")
    void editar() {
        MetaDeTempo geral = new MetaDeTempo(1L, ANA, null, 600);
        when(repositorio.listarPorUsuario(ANA)).thenReturn(List.of(geral, new MetaDeTempo(2L, ANA, CALCULO, 240)));
        when(repositorio.buscarPorId(1L, ANA)).thenReturn(Optional.of(geral));
        when(repositorio.atualizar(any())).thenReturn(true);

        servico.atualizar(1L, ANA, null, 720);
        assertEquals(720, geral.getMinutosPorSemana());

        assertThrows(ValidationException.class, () -> servico.atualizar(1L, ANA, CALCULO, 720));
    }

    @Test
    @DisplayName("Meta de outra pessoa: 'não encontrada' ao editar e ao excluir")
    void donoDaMeta() {
        when(repositorio.buscarPorId(5L, ANA)).thenReturn(Optional.empty());
        when(repositorio.excluir(5L, ANA)).thenReturn(false);

        assertThrows(NotFoundException.class, () -> servico.atualizar(5L, ANA, null, 60));
        assertThrows(NotFoundException.class, () -> servico.excluir(5L, ANA));
    }

    private static Instant inicioDa(LocalDate dia) {
        return dia.atStartOfDay(RECIFE).toInstant();
    }

    private static SessaoEstudo sessao(Long disciplinaId, Integer estudadoSeg) {
        SessaoEstudo s = new SessaoEstudo();
        s.setUsuarioId(ANA);
        s.setDisciplinaId(disciplinaId);
        s.setIniciadaEm(QUARTA.atTime(9, 0).atZone(RECIFE).toInstant());
        s.setEstudadoSeg(estudadoSeg);
        return s;
    }

    private static DisciplinaResponse disciplina(Long id, String nome) {
        return new DisciplinaResponse(id, nome, "Prof", 60, 30, 0, 100.0, null, null);
    }
}
