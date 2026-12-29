package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.DiaDeEstudo;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.TempoDeEstudo;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.model.ModoDeEstudo;
import br.com.sistemaacademico.model.SessaoEstudo;
import br.com.sistemaacademico.repository.AtividadePlanejadaRepository;
import br.com.sistemaacademico.repository.SessaoEstudoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("TempoDeEstudoService (planejado x estudado, constância e últimas semanas)")
class TempoDeEstudoServiceTest {

    /** Segunda-feira 16/11/2026, meio-dia em Recife (15:00 UTC). */
    private static final Instant AGORA = Instant.parse("2026-11-16T15:00:00Z");
    private static final ZoneId RECIFE = ZoneId.of("America/Recife");
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 16);

    private static final Long ANA = 1L;
    private static final Long CALCULO = 10L;      // 10 % 6 = cor 4
    private static final Long ALGORITMOS = 11L;   // 11 % 6 = cor 5

    private AtividadePlanejadaRepository atividades;
    private SessaoEstudoRepository sessoes;
    private DisciplinaService disciplinas;
    private TempoDeEstudoService servico;

    @BeforeEach
    void preparar() {
        Agora.fixarParaTestes(AGORA, RECIFE);

        atividades = mock(AtividadePlanejadaRepository.class);
        sessoes = mock(SessaoEstudoRepository.class);
        disciplinas = mock(DisciplinaService.class);
        servico = new TempoDeEstudoService(atividades, sessoes, disciplinas);

        when(disciplinas.listarPorUsuario(ANA)).thenReturn(List.of(
                disciplina(CALCULO, "Cálculo I"), disciplina(ALGORITMOS, "Algoritmos")));
        when(atividades.listarPorPeriodo(anyLong(), any(), any())).thenReturn(List.of());
        when(sessoes.listarEncerradas(anyLong(), any(), any())).thenReturn(List.of());
    }

    @AfterEach
    void restaurar() {
        Agora.restaurarRelogio();
    }

    // -------------------------------------------------------------- a semana

    @Test
    @DisplayName("A semana tem 7 dias de segunda a domingo, qualquer dia pedido vale, e marca hoje")
    void semanaDeSegundaADomingo() {
        for (LocalDate pedido : new LocalDate[]{HOJE, HOJE.plusDays(3), HOJE.plusDays(6)}) {
            TempoDeEstudo estudo = servico.semana(ANA, pedido);

            assertEquals(HOJE, estudo.inicio(), "pedido " + pedido);
            assertEquals(7, estudo.dias().size());
            assertEquals(HOJE.plusDays(6), estudo.dias().get(6).dia());
        }

        TempoDeEstudo estudo = servico.semana(ANA, HOJE);
        assertTrue(estudo.estaSemana());
        assertTrue(estudo.dias().get(0).hoje());
        assertFalse(estudo.dias().get(1).hoje());
        assertEquals("16 a 22 de novembro", estudo.titulo());
        assertEquals(HOJE.minusWeeks(1), estudo.semanaAnterior());
        assertEquals(HOJE.plusWeeks(1), estudo.proximaSemana());

        assertFalse(servico.semana(ANA, HOJE.minusWeeks(1)).estaSemana());
        assertFalse(servico.semana(ANA, HOJE.plusWeeks(1)).estaSemana());
    }

    @Test
    @DisplayName("Soma o planejado e o estudado da semana, calcula o cumprido e o tamanho de cada barra")
    void somasDaSemana() {
        when(atividades.listarPorPeriodo(ANA, LocalDate.of(2026, 9, 28), LocalDate.of(2026, 11, 22))).thenReturn(List.of(
                atividade(HOJE, 60), atividade(HOJE, 30),                       // segunda: 90 min
                atividade(HOJE.plusDays(1), null),                              // terça: sem duração, não conta
                atividade(HOJE.plusDays(2), 120)));                             // quarta: 120 min
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(
                sessao("2026-11-16T15:00:00Z", 1500, CALCULO),                  // segunda 12:00 local
                sessao("2026-11-16T20:00:00Z", 600, null)));                    // segunda 17:00 local

        TempoDeEstudo estudo = servico.semana(ANA, HOJE);

        assertEquals(210, estudo.planejadoMin());
        assertEquals(2100, estudo.estudadoSeg());
        assertEquals("3h 30min", estudo.planejadoTexto());
        assertEquals("35min", estudo.estudadoTexto());
        assertEquals(17, estudo.cumpridoPct(), "35 de 210 minutos = 16,7%");
        assertEquals(17, estudo.cumpridoBarra());
        assertTrue(estudo.temPlanejamento());
        assertFalse(estudo.semDados());

        // a maior barra do gráfico é a quarta (120 min = 7200 s)
        DiaDeEstudo segunda = estudo.dias().get(0);
        assertEquals(90, segunda.planejadoMin());
        assertEquals(2100, segunda.estudadoSeg());
        assertEquals(75, segunda.planejadoPct(), "5400 de 7200");
        assertEquals(29, segunda.estudadoPct(), "2100 de 7200");
        assertEquals("1h 30min", segunda.planejadoTexto());
        assertEquals("35min", segunda.estudadoTexto());

        DiaDeEstudo tercaSemDuracao = estudo.dias().get(1);
        assertEquals(0, tercaSemDuracao.planejadoMin());
        assertEquals("—", tercaSemDuracao.planejadoTexto());

        assertEquals(100, estudo.dias().get(2).planejadoPct(), "a quarta é a maior barra");
    }

    @Test
    @DisplayName("Entrega a régua do gráfico dos dias e a das semanas; as colunas são em relação ao TOPO da régua")
    void reguasDosGraficos() {
        when(atividades.listarPorPeriodo(any(), any(), any())).thenReturn(List.of(
                atividade(HOJE.plusDays(2), 120),            // o maior dia: 2h
                atividade(HOJE.minusWeeks(1), 420)));         // a maior semana (uma semana antes): 7h
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(sessao("2026-11-16T15:00:00Z", 3600, null)));

        TempoDeEstudo estudo = servico.semana(ANA, HOJE);

        assertEquals(120, estudo.escalaDosDias().maximoMin());
        assertEquals(List.of("0", "30min", "1h", "1h30", "2h"),
                estudo.escalaDosDias().marcas().stream().map(m -> m.texto()).toList());
        assertEquals(100, estudo.dias().get(2).planejadoPct(), "2h = o topo da régua dos dias");
        assertEquals(50, estudo.dias().get(0).estudadoPct(), "1h de 2h");

        assertEquals(480, estudo.escalaDasSemanas().maximoMin(), "7h cabe numa régua que vai até 8h");
        var anterior = estudo.ultimasSemanas().get(6);
        assertEquals(88, anterior.planejadoPct(), "420 de 480 minutos");
        assertEquals(13, estudo.ultimasSemanas().get(7).estudadoPct(), "1h de 8h");
    }

    @Test
    @DisplayName("Uma coluna com estudo mas altura zero na régua ainda aparece (a tela garante um mínimo); sem estudo, nada")
    void estudoPequenoNaoSome() {
        when(atividades.listarPorPeriodo(any(), any(), any())).thenReturn(List.of(atividade(HOJE, 600)));
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(sessao("2026-11-16T15:00:00Z", 60, null)));

        DiaDeEstudo segunda = servico.semana(ANA, HOJE).dias().get(0);

        // 1 min na régua de 10 h dá 0,17%: arredonda para 0%. A tela desenha a coluna mesmo assim (ela confere
        // "estudou" e o estilo dá no mínimo 4 px), por isso o estudo pequeno não some do gráfico.
        assertEquals(0, segunda.estudadoPct());
        assertTrue(segunda.estudou());
        assertEquals(60, segunda.estudadoSeg());
    }

    @Test
    @DisplayName("Estudou mais que o planejado: o número passa de 100%, mas a barra para em 100")
    void cumpridoPassaDeCem() {
        when(atividades.listarPorPeriodo(any(), any(), any())).thenReturn(List.of(atividade(HOJE, 30)));
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(sessao("2026-11-16T15:00:00Z", 3600, null)));

        TempoDeEstudo estudo = servico.semana(ANA, HOJE);

        assertEquals(200, estudo.cumpridoPct());
        assertEquals(100, estudo.cumpridoBarra());
    }

    @Test
    @DisplayName("Estudou sem planejar nada: não existe 'cumprido' (nulo), mas o estudo aparece")
    void estudouSemPlanejar() {
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(sessao("2026-11-16T15:00:00Z", 1800, null)));

        TempoDeEstudo estudo = servico.semana(ANA, HOJE);

        assertNull(estudo.cumpridoPct());
        assertEquals(0, estudo.cumpridoBarra());
        assertFalse(estudo.temPlanejamento());
        assertFalse(estudo.semDados());
        assertEquals("0min", estudo.planejadoTexto());
        assertEquals("30min", estudo.estudadoTexto());
    }

    @Test
    @DisplayName("Semana vazia: nada de divisão por zero, tudo zerado e 'sem dados'")
    void semanaVazia() {
        TempoDeEstudo estudo = servico.semana(ANA, HOJE);

        assertTrue(estudo.semDados());
        assertNull(estudo.cumpridoPct());
        assertEquals(0, estudo.diasEstudados());
        assertEquals(0, estudo.sequenciaAtual());
        assertEquals("nenhuma", estudo.sequenciaTexto());
        assertTrue(estudo.disciplinas().isEmpty());
        assertTrue(estudo.dias().stream().allMatch(d -> d.planejadoPct() == 0 && d.estudadoPct() == 0));
        assertTrue(estudo.ultimasSemanas().stream().allMatch(s -> s.planejadoPct() == 0 && s.estudadoPct() == 0));
    }

    // ----------------------------------------------------------- constância

    @Test
    @DisplayName("Constância: dias estudados na semana mostrada e a sequência até hoje (independente da semana mostrada)")
    void constancia() {
        // sex 13, sáb 14, dom 15 e seg 16 (hoje); o buraco é na quinta 12
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(
                sessao("2026-11-13T15:00:00Z", 1800, null),
                sessao("2026-11-14T15:00:00Z", 1200, null),
                sessao("2026-11-15T15:00:00Z", 900, null),
                sessao("2026-11-16T15:00:00Z", 600, null),
                sessao("2026-11-11T15:00:00Z", 600, null)));

        TempoDeEstudo estaSemana = servico.semana(ANA, HOJE);
        assertEquals(1, estaSemana.diasEstudados(), "só a segunda faz parte da semana 16 a 22");
        assertEquals(4, estaSemana.sequenciaAtual(), "sex, sáb, dom e seg");
        assertEquals("4 dias", estaSemana.sequenciaTexto());

        TempoDeEstudo semanaPassada = servico.semana(ANA, HOJE.minusWeeks(1));
        assertEquals(4, semanaPassada.diasEstudados(), "qua 11, sex 13, sáb 14 e dom 15... e a quinta não");
        assertEquals(4, semanaPassada.sequenciaAtual(), "a sequência é sempre contada até hoje");
    }

    @Test
    @DisplayName("Hoje ainda sem estudo não quebra a sequência; um dia vazio antes de ontem quebra")
    void sequenciaSemEstudarHoje() {
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(
                sessao("2026-11-15T15:00:00Z", 900, null),
                sessao("2026-11-14T15:00:00Z", 900, null)));

        TempoDeEstudo estudo = servico.semana(ANA, HOJE);

        assertEquals(2, estudo.sequenciaAtual());
        assertEquals("2 dias", estudo.sequenciaTexto());

        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(sessao("2026-11-13T15:00:00Z", 900, null)));
        assertEquals(0, servico.semana(ANA, HOJE).sequenciaAtual(), "ontem e hoje sem estudo");
    }

    @Test
    @DisplayName("Sequência de um dia fala 'dia' no singular")
    void sequenciaDeUmDia() {
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(sessao("2026-11-16T15:00:00Z", 900, null)));

        assertEquals("1 dia", servico.semana(ANA, HOJE).sequenciaTexto());
    }

    // ------------------------------------------------------------ disciplinas

    @Test
    @DisplayName("Por disciplina: soma na semana, a mais estudada primeiro, barra relativa à maior, cor fixa por disciplina")
    void porDisciplina() {
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(
                sessao("2026-11-16T15:00:00Z", 1800, CALCULO),
                sessao("2026-11-17T15:00:00Z", 1200, CALCULO),     // terça (a semana inclui o dia, mesmo no futuro do relógio)
                sessao("2026-11-16T20:00:00Z", 1500, ALGORITMOS),
                sessao("2026-11-16T22:00:00Z", 300, null),
                sessao("2026-11-13T15:00:00Z", 9999, ALGORITMOS))); // semana passada: fica de fora

        var lista = servico.semana(ANA, HOJE).disciplinas();

        assertEquals(3, lista.size());
        assertEquals("Cálculo I", lista.get(0).nome());
        assertEquals(3000, lista.get(0).estudadoSeg());
        assertEquals(100, lista.get(0).percentual());
        assertEquals(4, lista.get(0).cor(), "10 % 6");
        assertEquals("50min", lista.get(0).estudadoTexto());

        assertEquals("Algoritmos", lista.get(1).nome());
        assertEquals(1500, lista.get(1).estudadoSeg());
        assertEquals(50, lista.get(1).percentual());
        assertEquals(5, lista.get(1).cor());

        assertEquals("Sem disciplina", lista.get(2).nome());
        assertEquals(300, lista.get(2).estudadoSeg());
        assertEquals(10, lista.get(2).percentual());
    }

    @Test
    @DisplayName("Sessão de uma disciplina que foi apagada (ou de outra pessoa) cai em 'Sem disciplina'")
    void disciplinaApagada() {
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(sessao("2026-11-16T15:00:00Z", 1800, 999L)));

        var lista = servico.semana(ANA, HOJE).disciplinas();

        assertEquals(1, lista.size());
        assertEquals("Sem disciplina", lista.get(0).nome());
    }

    // ------------------------------------------------------ últimas semanas

    @Test
    @DisplayName("Últimas 8 semanas: termina na semana mostrada, em ordem, com a selecionada marcada e barras relativas à maior")
    void ultimasSemanas() {
        when(atividades.listarPorPeriodo(any(), any(), any())).thenReturn(List.of(
                atividade(HOJE.minusWeeks(7), 120),   // a semana mais antiga
                atividade(HOJE, 60)));
        when(sessoes.listarEncerradas(any(), any(), any())).thenReturn(List.of(
                sessao("2026-11-16T15:00:00Z", 1800, null),
                sessao("2026-11-10T15:00:00Z", 3600, null)));   // terça 10/11: semana de 9/11

        var semanas = servico.semana(ANA, HOJE).ultimasSemanas();

        assertEquals(8, semanas.size());
        assertEquals(LocalDate.of(2026, 9, 28), semanas.get(0).inicio());
        assertEquals("28/09", semanas.get(0).rotulo());
        assertEquals(HOJE, semanas.get(7).inicio());
        assertEquals("16/11", semanas.get(7).rotulo());

        assertEquals(1, semanas.stream().filter(s -> s.selecionada()).count());
        assertTrue(semanas.get(7).selecionada());

        // a maior barra é 3600 s: a semana mais antiga (120 min planejados = 7200 s) é o teto, na verdade
        assertEquals(120, semanas.get(0).planejadoMin());
        assertEquals(100, semanas.get(0).planejadoPct(), "120 min = 7200 s é o maior valor do gráfico");
        assertEquals(25, semanas.get(7).estudadoPct(), "1800 de 7200");
        assertEquals(50, semanas.get(6).estudadoPct(), "3600 de 7200");
        assertEquals("1h", semanas.get(6).estudadoTexto());
        assertEquals("—", semanas.get(1).estudadoTexto());
    }

    @Test
    @DisplayName("Mudar a semana mostrada muda a janela das 8 semanas, que sempre termina nela")
    void janelaAcompanhaASemana() {
        var semanas = servico.semana(ANA, HOJE.minusWeeks(10)).ultimasSemanas();

        assertEquals(HOJE.minusWeeks(17), semanas.get(0).inicio());
        assertEquals(HOJE.minusWeeks(10), semanas.get(7).inicio());
        assertTrue(semanas.get(7).selecionada());
    }

    // ------------------------------------------------- o que vai ao banco

    @Test
    @DisplayName("Faz uma consulta de atividades e uma de sessões, cobrindo as 8 semanas, o ano da sequência e a semana toda")
    void consultasAoBanco() {
        servico.semana(ANA, HOJE);

        verify(atividades).listarPorPeriodo(ANA, LocalDate.of(2026, 9, 28), LocalDate.of(2026, 11, 22));
        // desde: 1 ano antes de hoje (o mais antigo entre isso e a janela do gráfico); até: o fim da semana + 1 dia
        verify(sessoes).listarEncerradas(ANA, Instant.parse("2025-11-16T03:00:00Z"), Instant.parse("2026-11-23T03:00:00Z"));
    }

    @Test
    @DisplayName("Olhando uma semana do futuro, as sessões vão até hoje (a sequência continua certa)")
    void semanaDoFuturoCobreAteHoje() {
        servico.semana(ANA, HOJE.plusWeeks(2));

        // a semana mostrada vai de 30/11 a 6/12; a janela de sessões vai até o fim dela
        verify(sessoes).listarEncerradas(ANA, Instant.parse("2025-11-16T03:00:00Z"), Instant.parse("2026-12-07T03:00:00Z"));
    }

    @Test
    @DisplayName("Semana muito antiga: as sessões começam na janela do gráfico, e a sequência (até hoje) é zerada")
    void semanaMuitoAntiga() {
        TempoDeEstudo estudo = servico.semana(ANA, LocalDate.of(2024, 3, 13));

        assertEquals(0, estudo.sequenciaAtual());
        verify(sessoes).listarEncerradas(any(), any(), any());
    }

    @Test
    @DisplayName("Usuário inválido nem chega ao banco")
    void usuarioInvalido() {
        assertThrows(ValidationException.class, () -> servico.semana(null, HOJE));
        assertThrows(ValidationException.class, () -> servico.semana(0L, HOJE));

        verifyNoInteractions(atividades, sessoes);
    }

    // --------------------------------------------------------------- apoio

    private static AtividadePlanejada atividade(LocalDate dia, Integer duracaoMin) {
        AtividadePlanejada a = new AtividadePlanejada();
        a.setUsuarioId(ANA);
        a.setDia(dia);
        a.setDuracaoMin(duracaoMin);
        return a;
    }

    private static SessaoEstudo sessao(String iniciadaEm, int estudadoSeg, Long disciplinaId) {
        SessaoEstudo s = new SessaoEstudo();
        s.setUsuarioId(ANA);
        s.setModo(ModoDeEstudo.LIVRE);
        s.setDisciplinaId(disciplinaId);
        s.setIniciadaEm(Instant.parse(iniciadaEm));
        s.setFinalizadaEm(Instant.parse(iniciadaEm).plusSeconds(estudadoSeg));
        s.setEstudadoSeg(estudadoSeg);
        return s;
    }

    private static DisciplinaResponse disciplina(Long id, String nome) {
        return new DisciplinaResponse(id, nome, "Prof", 60, 30, 0, 100.0, null, null);
    }
}
