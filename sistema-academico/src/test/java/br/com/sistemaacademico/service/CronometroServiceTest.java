package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.AtividadeParaEstudar;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EstadoDoCronometro;
import br.com.sistemaacademico.dto.ResultadoDoEncerramento;
import br.com.sistemaacademico.dto.SessaoAtiva;
import br.com.sistemaacademico.exception.RepositoryException;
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
import org.mockito.ArgumentCaptor;

import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("CronometroService (o relógio guardado no servidor)")
class CronometroServiceTest {

    /** 15:00 UTC = 12:00 em Recife (UTC-3), segunda-feira 16/11/2026. */
    private static final Instant AGORA = Instant.parse("2026-11-16T15:00:00Z");
    private static final ZoneId RECIFE = ZoneId.of("America/Recife");

    private static final Long ANA = 1L;
    private static final Long CALCULO = 10L;

    private SessaoEstudoRepository repositorio;
    private AtividadePlanejadaRepository atividades;
    private DisciplinaService disciplinas;
    private CronometroService servico;

    @BeforeEach
    void preparar() {
        Agora.fixarParaTestes(AGORA, RECIFE);

        repositorio = mock(SessaoEstudoRepository.class);
        atividades = mock(AtividadePlanejadaRepository.class);
        disciplinas = mock(DisciplinaService.class);
        servico = new CronometroService(repositorio, atividades, disciplinas);

        when(disciplinas.listarPorUsuario(ANA)).thenReturn(List.of(disciplina(CALCULO, "Cálculo I")));
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.empty());
        when(repositorio.listarEncerradas(eq(ANA), any(), any())).thenReturn(List.of());
    }

    @AfterEach
    void restaurar() {
        Agora.restaurarRelogio();
    }

    // -------------------------------------------------------------- iniciar

    @Test
    @DisplayName("Inicia o Livre já rodando, a partir de agora, e grava a pessoa e a disciplina")
    void iniciaLivre() {
        stubSalvar();

        SessaoAtiva ativa = servico.iniciar(ANA, ModoDeEstudo.LIVRE, null, null, null, CALCULO);

        ArgumentCaptor<SessaoEstudo> gravada = ArgumentCaptor.forClass(SessaoEstudo.class);
        verify(repositorio).salvar(gravada.capture());

        assertEquals(ANA, gravada.getValue().getUsuarioId());
        assertEquals(ModoDeEstudo.LIVRE, gravada.getValue().getModo());
        assertEquals(CALCULO, gravada.getValue().getDisciplinaId());
        assertEquals(AGORA, gravada.getValue().getIniciadaEm());
        assertEquals(AGORA, gravada.getValue().getRetomadaEm(), "já começa rodando");
        assertEquals(0, gravada.getValue().getAcumuladoSeg());

        assertTrue(ativa.rodando());
        assertEquals("Cálculo I", ativa.disciplinaNome());
        assertEquals("00:00", ativa.getRelogioTexto());
        assertFalse(ativa.contaParaBaixo());
    }

    @Test
    @DisplayName("Regressiva: aceita 1 a 720 minutos e começa mostrando o tempo escolhido")
    void iniciaRegressiva() {
        stubSalvar();

        SessaoAtiva ativa = servico.iniciar(ANA, ModoDeEstudo.REGRESSIVA, 30, null, null, null);

        assertEquals("30:00", ativa.getRelogioTexto());
        assertTrue(ativa.contaParaBaixo());
        assertEquals("regressiva de 30 min", ativa.getConfiguracaoTexto());

        servico.iniciar(ANA, ModoDeEstudo.REGRESSIVA, 1, null, null, null);
        servico.iniciar(ANA, ModoDeEstudo.REGRESSIVA, 720, null, null, null);
    }

    @Test
    @DisplayName("Regressiva sem tempo, zero ou passando de 720 minutos é recusada")
    void regressivaInvalida() {
        for (Integer minutos : new Integer[]{null, 0, -5, 721}) {
            assertThrows(ValidationException.class,
                    () -> servico.iniciar(ANA, ModoDeEstudo.REGRESSIVA, minutos, null, null, null), "minutos=" + minutos);
        }

        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Pomodoro: foco de 1 a 180 e pausa de 1 a 60; começa na fase de foco, ciclo 1")
    void pomodoro() {
        stubSalvar();

        SessaoAtiva ativa = servico.iniciar(ANA, ModoDeEstudo.POMODORO, null, 25, 5, null);

        assertEquals("FOCO", ativa.fase());
        assertEquals(1, ativa.ciclo());
        assertEquals("25:00", ativa.getRelogioTexto());
        assertEquals("25 min de foco e 5 de pausa", ativa.getConfiguracaoTexto());

        servico.iniciar(ANA, ModoDeEstudo.POMODORO, null, 180, 60, null);
        servico.iniciar(ANA, ModoDeEstudo.POMODORO, null, 1, 1, null);

        for (int[] ruim : new int[][]{{0, 5}, {181, 5}, {25, 0}, {25, 61}, {-1, -1}}) {
            assertThrows(ValidationException.class,
                    () -> servico.iniciar(ANA, ModoDeEstudo.POMODORO, null, ruim[0], ruim[1], null),
                    "foco=" + ruim[0] + " pausa=" + ruim[1]);
        }

        assertThrows(ValidationException.class, () -> servico.iniciar(ANA, ModoDeEstudo.POMODORO, null, null, 5, null));
        assertThrows(ValidationException.class, () -> servico.iniciar(ANA, ModoDeEstudo.POMODORO, null, 25, null, null));
    }

    @Test
    @DisplayName("Sem modo, ou com disciplina de outra pessoa, nada é gravado")
    void modoEDisciplinaInvalidos() {
        assertThrows(ValidationException.class, () -> servico.iniciar(ANA, null, null, null, null, null));
        assertThrows(ValidationException.class, () -> servico.iniciar(ANA, ModoDeEstudo.LIVRE, null, null, null, 777L));

        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Só um cronômetro por vez: se já há um em andamento, recusa")
    void jaTemUmEmAndamento() {
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(livre(0, AGORA)));

        var erro = assertThrows(ValidationException.class,
                () -> servico.iniciar(ANA, ModoDeEstudo.LIVRE, null, null, null, null));

        assertTrue(erro.getMessage().contains("Já existe um cronômetro em andamento"));
        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Dois pedidos ao mesmo tempo: se o banco recusar por unicidade, vira a mesma mensagem; outro erro sobe")
    void corridaNoBanco() {
        RepositoryException unicidade = new RepositoryException("x", new SQLException("duplicado", "23505"));
        RepositoryException outro = new RepositoryException("y", new SQLException("caiu", "08006"));

        when(repositorio.salvar(any())).thenThrow(unicidade);
        assertThrows(ValidationException.class, () -> servico.iniciar(ANA, ModoDeEstudo.LIVRE, null, null, null, null));

        doThrow(outro).when(repositorio).salvar(any());
        assertSame(outro, assertThrows(RepositoryException.class,
                () -> servico.iniciar(ANA, ModoDeEstudo.LIVRE, null, null, null, null)));
    }

    @Test
    @DisplayName("Usuário inválido nem chega ao banco")
    void usuarioInvalido() {
        assertThrows(ValidationException.class, () -> servico.estado(null));
        assertThrows(ValidationException.class, () -> servico.iniciar(0L, ModoDeEstudo.LIVRE, null, null, null, null));
        assertThrows(ValidationException.class, () -> servico.pausar(-1L));
        assertThrows(ValidationException.class, () -> servico.retomar(null));
        assertThrows(ValidationException.class, () -> servico.finalizar(0L));

        verifyNoInteractions(repositorio);
    }

    // ---------------------------------------------------------------- estado

    @Test
    @DisplayName("Sem sessão: nenhuma ativa, histórico vazio, zero estudado")
    void estadoVazio() {
        EstadoDoCronometro estado = servico.estado(ANA);

        assertNull(estado.ativa());
        assertTrue(estado.hoje().isEmpty());
        assertEquals(0, estado.estudadoHojeSeg());
        assertEquals("0min", estado.getEstudadoHojeTexto());
    }

    @Test
    @DisplayName("Livre rodando: guardado + trecho que está correndo")
    void estadoLivreRodando() {
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(livre(100, AGORA.minusSeconds(50))));

        SessaoAtiva ativa = servico.estado(ANA).ativa();

        assertTrue(ativa.rodando());
        assertEquals(150, ativa.decorridoSeg());
        assertEquals(150, ativa.relogioSeg());
        assertEquals(150, ativa.estudadoSeg());
    }

    @Test
    @DisplayName("Pomodoro na pausa: o relógio mostra o que falta da pausa e o estudo não conta a pausa")
    void estadoPomodoroNaPausa() {
        SessaoEstudo s = pomodoro(25, 5, 1600, null);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(s));

        SessaoAtiva ativa = servico.estado(ANA).ativa();

        assertFalse(ativa.rodando(), "sem retomada = pausada");
        assertEquals("PAUSA", ativa.fase());
        assertEquals("Pausa", ativa.getFaseRotulo());
        assertTrue(ativa.emPausaDoPomodoro());
        assertEquals(200, ativa.relogioSeg());
        assertEquals(1500, ativa.estudadoSeg());
    }

    @Test
    @DisplayName("Regressiva que acabou com a pessoa fora: é encerrada no instante certo e some das ativas")
    void regressivaTerminouSozinha() {
        SessaoEstudo s = regressiva(10, 0, AGORA.minusSeconds(700));
        s.setId(5L);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(s));

        EstadoDoCronometro estado = servico.estado(ANA);

        assertNull(estado.ativa());
        // terminou 100 s atrás: retomada + 600 s
        verify(repositorio).finalizar(5L, ANA, AGORA.minusSeconds(100), 600, 600);
    }

    @Test
    @DisplayName("Regressiva ainda no tempo: continua ativa, mostrando o que falta")
    void regressivaNoTempo() {
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(regressiva(10, 0, AGORA.minusSeconds(100))));

        SessaoAtiva ativa = servico.estado(ANA).ativa();

        assertEquals(500, ativa.relogioSeg());
        assertEquals("08:20", ativa.getRelogioTexto());
        verify(repositorio, never()).finalizar(anyLong(), anyLong(), any(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("Regressiva PAUSADA nunca termina sozinha, por mais tempo que passe")
    void regressivaPausadaNaoTermina() {
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(regressiva(10, 300, null)));

        SessaoAtiva ativa = servico.estado(ANA).ativa();

        assertFalse(ativa.rodando());
        assertEquals(300, ativa.relogioSeg());
        verify(repositorio, never()).finalizar(anyLong(), anyLong(), any(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("Relógio esquecido ligado: ao passar de 12 horas é encerrado em exatamente 12 horas")
    void limiteDeDozeHoras() {
        SessaoEstudo s = livre(0, AGORA.minusSeconds(13 * 3600));
        s.setId(6L);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(s));

        assertNull(servico.estado(ANA).ativa());

        long dozeHoras = 12L * 3600;
        verify(repositorio).finalizar(6L, ANA, AGORA.minusSeconds(13 * 3600).plusSeconds(dozeHoras), dozeHoras, dozeHoras);
    }

    @Test
    @DisplayName("Histórico de hoje: janela do dia no fuso do sistema, hora local, disciplina, duração e total")
    void historicoDeHoje() {
        SessaoEstudo manha = encerrada(CALCULO, ModoDeEstudo.POMODORO, Instant.parse("2026-11-16T12:05:00Z"), 1500);
        SessaoEstudo tarde = encerrada(null, ModoDeEstudo.LIVRE, Instant.parse("2026-11-16T14:00:00Z"), 5400);
        when(repositorio.listarEncerradas(eq(ANA), any(), any())).thenReturn(List.of(manha, tarde));
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(livre(0, AGORA.minusSeconds(600))));

        EstadoDoCronometro estado = servico.estado(ANA);

        // o dia de Recife vai de 03:00Z de hoje até 03:00Z de amanhã
        verify(repositorio).listarEncerradas(ANA, Instant.parse("2026-11-16T03:00:00Z"), Instant.parse("2026-11-17T03:00:00Z"));

        assertEquals(2, estado.hoje().size());
        assertEquals("09:05", estado.hoje().get(0).horaInicio());
        assertEquals("Pomodoro", estado.hoje().get(0).modoNome());
        assertEquals("Cálculo I", estado.hoje().get(0).disciplinaNome());
        assertEquals("25min", estado.hoje().get(0).duracaoTexto());
        assertEquals("11:00", estado.hoje().get(1).horaInicio());
        assertNull(estado.hoje().get(1).disciplinaNome());
        assertEquals("1h 30min", estado.hoje().get(1).duracaoTexto());

        // 1500 + 5400 + 600 (a sessão em andamento, 10 min)
        assertEquals(7500, estado.estudadoHojeSeg());
        assertEquals("2h 5min", estado.getEstudadoHojeTexto());
    }

    // ------------------------------------------------- pausar, retomar, encerrar

    @Test
    @DisplayName("Pausar e retomar chamam o banco com a hora de agora; sem cronômetro, avisam")
    void pausaERetoma() {
        SessaoEstudo s = livre(0, AGORA.minusSeconds(60));
        s.setId(7L);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(s));
        when(repositorio.buscarPorId(7L, ANA)).thenReturn(Optional.of(s));

        servico.pausar(ANA);
        verify(repositorio).pausar(7L, ANA, AGORA);

        servico.retomar(ANA);
        verify(repositorio).retomar(7L, ANA, AGORA);

        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.empty());
        assertThrows(ValidationException.class, () -> servico.pausar(ANA));
        assertThrows(ValidationException.class, () -> servico.retomar(ANA));
    }

    @Test
    @DisplayName("Encerrar com menos de 1 minuto de estudo descarta a sessão em vez de guardar")
    void encerrarCurtoDescarta() {
        SessaoEstudo s = livre(0, AGORA.minusSeconds(59));
        s.setId(8L);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(s));

        ResultadoDoEncerramento resultado = servico.finalizar(ANA);

        assertFalse(resultado.guardada());
        assertEquals("Menos de 1 minuto de estudo: a sessão não foi guardada.", resultado.getMensagem());
        verify(repositorio).excluir(8L, ANA);
        verify(repositorio, never()).finalizar(anyLong(), anyLong(), any(), anyLong(), anyLong());
    }

    @Test
    @DisplayName("Encerrar com 1 minuto exato já guarda a sessão")
    void encerrarComUmMinutoGuarda() {
        SessaoEstudo s = livre(0, AGORA.minusSeconds(60));
        s.setId(8L);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(s));

        assertTrue(servico.finalizar(ANA).guardada());
        verify(repositorio).finalizar(8L, ANA, AGORA, 60, 60);
        verify(repositorio, never()).excluir(anyLong(), anyLong());
    }

    @Test
    @DisplayName("Encerrar o Livre guarda o tempo corrido e diz quanto foi")
    void encerrarLivre() {
        SessaoEstudo s = livre(300, AGORA.minusSeconds(1200));
        s.setId(9L);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(s));

        ResultadoDoEncerramento resultado = servico.finalizar(ANA);

        verify(repositorio).finalizar(9L, ANA, AGORA, 1500, 1500);
        assertEquals("Sessão guardada: 25min de estudo.", resultado.getMensagem());
    }

    @Test
    @DisplayName("Encerrar o Pomodoro pausado: o tempo corrido inclui a pausa, o estudado não")
    void encerrarPomodoro() {
        SessaoEstudo s = pomodoro(25, 5, 1700, null);
        s.setId(11L);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(s));

        servico.finalizar(ANA);

        verify(repositorio).finalizar(11L, ANA, AGORA, 1700, 1500);
    }

    @Test
    @DisplayName("Encerrar a regressiva depois do alvo (clique atrasado) vale o alvo, no instante em que acabou")
    void encerrarRegressivaAtrasado() {
        SessaoEstudo s = regressiva(10, 0, AGORA.minusSeconds(900));
        s.setId(12L);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(s));

        servico.finalizar(ANA);

        verify(repositorio).finalizar(12L, ANA, AGORA.minusSeconds(300), 600, 600);
    }

    @Test
    @DisplayName("Encerrar sem cronômetro em andamento avisa")
    void encerrarSemNada() {
        assertThrows(ValidationException.class, () -> servico.finalizar(ANA));

        verify(repositorio, never()).finalizar(anyLong(), anyLong(), any(), anyLong(), anyLong());
        verify(repositorio, never()).excluir(anyLong(), anyLong());
    }

    // ------------------------------------------- ligado a uma atividade

    private static final Long ATIVIDADE = 50L;

    private AtividadePlanejada atividadeDaAna(boolean concluida, Long disciplinaId, Integer duracaoMin) {
        AtividadePlanejada a = new AtividadePlanejada();
        a.setId(ATIVIDADE);
        a.setUsuarioId(ANA);
        a.setTitulo("Estudar derivação");
        a.setDisciplinaId(disciplinaId);
        a.setDuracaoMin(duracaoMin);
        a.setConcluida(concluida);
        return a;
    }

    private SessaoEstudo livreLigadaAAtividade(int segundosAtras) {
        SessaoEstudo s = livre(0, AGORA.minusSeconds(segundosAtras));
        s.setId(70L);
        s.setAtividadeId(ATIVIDADE);
        return s;
    }

    @Test
    @DisplayName("Iniciar a partir de uma atividade grava o vínculo e usa a disciplina dela quando nenhuma foi escolhida")
    void iniciaLigadoAAtividade() {
        stubSalvar();
        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.of(atividadeDaAna(false, CALCULO, 60)));

        SessaoAtiva ativa = servico.iniciar(ANA, ModoDeEstudo.LIVRE, null, null, null, null, ATIVIDADE);

        ArgumentCaptor<SessaoEstudo> gravada = ArgumentCaptor.forClass(SessaoEstudo.class);
        verify(repositorio).salvar(gravada.capture());

        assertEquals(ATIVIDADE, gravada.getValue().getAtividadeId());
        assertEquals(CALCULO, gravada.getValue().getDisciplinaId(), "herda a disciplina da atividade");
        assertEquals(ATIVIDADE, ativa.atividadeId());
        assertEquals("Estudar derivação", ativa.atividadeTitulo());
        assertTrue(ativa.ligadaAUmaAtividade());
        assertEquals("Cálculo I", ativa.disciplinaNome());
    }

    @Test
    @DisplayName("Se a pessoa escolheu uma disciplina, ela vale mais do que a da atividade")
    void disciplinaEscolhidaVence() {
        stubSalvar();
        when(disciplinas.listarPorUsuario(ANA)).thenReturn(List.of(disciplina(CALCULO, "Cálculo I"), disciplina(11L, "Algoritmos")));
        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.of(atividadeDaAna(false, CALCULO, null)));

        servico.iniciar(ANA, ModoDeEstudo.LIVRE, null, null, null, 11L, ATIVIDADE);

        ArgumentCaptor<SessaoEstudo> gravada = ArgumentCaptor.forClass(SessaoEstudo.class);
        verify(repositorio).salvar(gravada.capture());
        assertEquals(11L, gravada.getValue().getDisciplinaId());
    }

    @Test
    @DisplayName("Atividade que não é da pessoa (ou não existe) é 'inválida', e atividade já concluída é recusada")
    void atividadeInvalidaOuConcluida() {
        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.empty());

        var invalida = assertThrows(ValidationException.class,
                () -> servico.iniciar(ANA, ModoDeEstudo.LIVRE, null, null, null, null, ATIVIDADE));
        assertEquals("Atividade inválida.", invalida.getMessage());

        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.of(atividadeDaAna(true, null, null)));

        var concluida = assertThrows(ValidationException.class,
                () -> servico.iniciar(ANA, ModoDeEstudo.LIVRE, null, null, null, null, ATIVIDADE));
        assertEquals("Essa atividade já está concluída.", concluida.getMessage());

        verify(repositorio, never()).salvar(any());
    }

    @Test
    @DisplayName("Sessão sem atividade continua funcionando como antes (o vínculo fica vazio)")
    void semAtividadeContinuaIgual() {
        stubSalvar();

        SessaoAtiva ativa = servico.iniciar(ANA, ModoDeEstudo.LIVRE, null, null, null, null);

        ArgumentCaptor<SessaoEstudo> gravada = ArgumentCaptor.forClass(SessaoEstudo.class);
        verify(repositorio).salvar(gravada.capture());
        assertNull(gravada.getValue().getAtividadeId());
        assertFalse(ativa.ligadaAUmaAtividade());
        verifyNoInteractions(atividades);
    }

    @Test
    @DisplayName("Encerrar e CONCLUIR: a atividade é marcada como feita e a mensagem avisa")
    void encerrarEConcluir() {
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(livreLigadaAAtividade(1500)));
        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.of(atividadeDaAna(false, null, null)));
        when(atividades.marcarConcluida(ATIVIDADE, ANA, true)).thenReturn(true);

        ResultadoDoEncerramento resultado = servico.finalizar(ANA, true);

        verify(atividades).marcarConcluida(ATIVIDADE, ANA, true);
        assertTrue(resultado.atividadeConcluida());
        assertEquals("Sessão guardada: 25min de estudo. Atividade \"Estudar derivação\" concluída.", resultado.getMensagem());
    }

    @Test
    @DisplayName("Encerrar e DEIXAR PENDENTE: a atividade não é tocada e a mensagem diz que continua pendente")
    void encerrarEDeixarPendente() {
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(livreLigadaAAtividade(1500)));
        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.of(atividadeDaAna(false, null, null)));

        ResultadoDoEncerramento resultado = servico.finalizar(ANA, false);

        verify(atividades, never()).marcarConcluida(anyLong(), anyLong(), org.mockito.ArgumentMatchers.anyBoolean());
        assertFalse(resultado.atividadeConcluida());
        assertEquals("Sessão guardada: 25min de estudo. Atividade \"Estudar derivação\" continua pendente.", resultado.getMensagem());
    }

    @Test
    @DisplayName("O encerramento sem a escolha (finalizar simples) nunca conclui a atividade")
    void finalizarSimplesNaoConclui() {
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(livreLigadaAAtividade(1500)));
        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.of(atividadeDaAna(false, null, null)));

        servico.finalizar(ANA);

        verify(atividades, never()).marcarConcluida(anyLong(), anyLong(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    @DisplayName("Pediu para concluir mas a sessão foi curta demais para guardar: a sessão some, a atividade é concluída")
    void concluirMesmoComSessaoCurta() {
        SessaoEstudo curta = livreLigadaAAtividade(20);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(curta));
        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.of(atividadeDaAna(false, null, null)));
        when(atividades.marcarConcluida(ATIVIDADE, ANA, true)).thenReturn(true);

        ResultadoDoEncerramento resultado = servico.finalizar(ANA, true);

        verify(repositorio).excluir(70L, ANA);
        verify(atividades).marcarConcluida(ATIVIDADE, ANA, true);
        assertFalse(resultado.guardada());
        assertTrue(resultado.atividadeConcluida());
    }

    @Test
    @DisplayName("Se a atividade foi apagada no meio do estudo, encerrar funciona normal e não tenta concluir nada")
    void atividadeApagadaNoMeioDoEstudo() {
        SessaoEstudo sessao = livre(0, AGORA.minusSeconds(1500));
        sessao.setId(70L); // o banco zera o vínculo quando a atividade é apagada
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(sessao));

        ResultadoDoEncerramento resultado = servico.finalizar(ANA, true);

        assertEquals("Sessão guardada: 25min de estudo.", resultado.getMensagem());
        verify(atividades, never()).marcarConcluida(anyLong(), anyLong(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    @DisplayName("Regressiva que acaba sozinha NUNCA conclui a atividade ligada: ela só ganha o tempo estudado")
    void fimSozinhoNaoConclui() {
        SessaoEstudo s = regressiva(10, 0, AGORA.minusSeconds(700));
        s.setId(5L);
        s.setAtividadeId(ATIVIDADE);
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.of(s));

        assertNull(servico.estado(ANA).ativa());

        verify(repositorio).finalizar(5L, ANA, AGORA.minusSeconds(100), 600, 600);
        verify(atividades, never()).marcarConcluida(anyLong(), anyLong(), org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    @DisplayName("O histórico de hoje mostra a atividade de cada sessão")
    void historicoMostraAAtividade() {
        SessaoEstudo ligada = encerrada(CALCULO, ModoDeEstudo.LIVRE, Instant.parse("2026-11-16T12:05:00Z"), 1500);
        ligada.setAtividadeId(ATIVIDADE);
        SessaoEstudo solta = encerrada(null, ModoDeEstudo.LIVRE, Instant.parse("2026-11-16T14:00:00Z"), 600);
        when(repositorio.listarEncerradas(eq(ANA), any(), any())).thenReturn(List.of(ligada, solta));
        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.of(atividadeDaAna(false, null, null)));

        EstadoDoCronometro estado = servico.estado(ANA);

        assertEquals("Estudar derivação", estado.hoje().get(0).atividadeTitulo());
        assertNull(estado.hoje().get(1).atividadeTitulo());
    }

    @Test
    @DisplayName("'Começar a estudar': a atividade vem com título, disciplina e duração; a Regressiva sugerida respeita os limites")
    void atividadeParaEstudar() {
        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.of(atividadeDaAna(false, CALCULO, 90)));

        AtividadeParaEstudar pronta = servico.atividadeParaEstudar(ANA, ATIVIDADE).orElseThrow();

        assertEquals("Estudar derivação", pronta.titulo());
        assertEquals(CALCULO, pronta.disciplinaId());
        assertEquals(90, pronta.regressivaSugeridaMin());

        assertNull(new AtividadeParaEstudar(1L, "x", null, null).regressivaSugeridaMin(), "sem duração: fica o Livre");
        assertNull(new AtividadeParaEstudar(1L, "x", null, 0).regressivaSugeridaMin());
        assertNull(new AtividadeParaEstudar(1L, "x", null, 721).regressivaSugeridaMin(), "mais que 12 horas não cabe");
        assertEquals(720, new AtividadeParaEstudar(1L, "x", null, 720).regressivaSugeridaMin());
    }

    @Test
    @DisplayName("Atividade concluída, de outra pessoa, inexistente ou sem id não aparece para estudar")
    void atividadeNaoDisponivelParaEstudar() {
        when(atividades.buscarPorId(ATIVIDADE, ANA)).thenReturn(Optional.of(atividadeDaAna(true, null, null)));
        assertTrue(servico.atividadeParaEstudar(ANA, ATIVIDADE).isEmpty(), "já concluída");

        when(atividades.buscarPorId(99L, ANA)).thenReturn(Optional.empty());
        assertTrue(servico.atividadeParaEstudar(ANA, 99L).isEmpty(), "de outra pessoa ou inexistente");

        assertTrue(servico.atividadeParaEstudar(ANA, null).isEmpty());
        assertThrows(ValidationException.class, () -> servico.atividadeParaEstudar(0L, ATIVIDADE));
    }

    // --------------------------------------------------------------- apoio

    private void stubSalvar() {
        when(repositorio.salvar(any())).thenAnswer(i -> {
            SessaoEstudo s = i.getArgument(0);
            s.setId(99L);
            return s;
        });
    }

    private static SessaoEstudo livre(int acumulado, Instant retomadaEm) {
        SessaoEstudo s = new SessaoEstudo();
        s.setId(1L);
        s.setUsuarioId(ANA);
        s.setModo(ModoDeEstudo.LIVRE);
        s.setIniciadaEm(AGORA.minusSeconds(3600));
        s.setAcumuladoSeg(acumulado);
        s.setRetomadaEm(retomadaEm);
        return s;
    }

    private static SessaoEstudo regressiva(int alvoMin, int acumulado, Instant retomadaEm) {
        SessaoEstudo s = livre(acumulado, retomadaEm);
        s.setModo(ModoDeEstudo.REGRESSIVA);
        s.setAlvoMin(alvoMin);
        return s;
    }

    private static SessaoEstudo pomodoro(int focoMin, int pausaMin, int acumulado, Instant retomadaEm) {
        SessaoEstudo s = livre(acumulado, retomadaEm);
        s.setModo(ModoDeEstudo.POMODORO);
        s.setFocoMin(focoMin);
        s.setPausaMin(pausaMin);
        return s;
    }

    private static SessaoEstudo encerrada(Long disciplinaId, ModoDeEstudo modo, Instant iniciadaEm, int estudadoSeg) {
        SessaoEstudo s = livre(estudadoSeg, null);
        s.setModo(modo);
        s.setDisciplinaId(disciplinaId);
        s.setIniciadaEm(iniciadaEm);
        s.setFinalizadaEm(iniciadaEm.plusSeconds(estudadoSeg));
        s.setEstudadoSeg(estudadoSeg);
        return s;
    }

    private static DisciplinaResponse disciplina(Long id, String nome) {
        return new DisciplinaResponse(id, nome, "Prof", 60, 30, 0, 100.0, null, null);
    }
}
