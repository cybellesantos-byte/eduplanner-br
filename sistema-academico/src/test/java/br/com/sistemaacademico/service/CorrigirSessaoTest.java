package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EstadoDoCronometro;
import br.com.sistemaacademico.dto.SessaoDoDia;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.ModoDeEstudo;
import br.com.sistemaacademico.model.SessaoEstudo;
import br.com.sistemaacademico.repository.AtividadePlanejadaRepository;
import br.com.sistemaacademico.repository.SessaoEstudoRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("Corrigir e excluir uma sessão de estudo (quem esqueceu o cronômetro ligado)")
class CorrigirSessaoTest {

    /** 12:00 em Recife, segunda-feira 16/11/2026. A janela de 7 dias vai de 10/11 a 16/11. */
    private static final Instant AGORA = Instant.parse("2026-11-16T15:00:00Z");
    private static final ZoneId RECIFE = ZoneId.of("America/Recife");
    private static final Long ANA = 1L;
    private static final Long CALCULO = 10L;

    private SessaoEstudoRepository repositorio;
    private CronometroService servico;

    @BeforeEach
    void preparar() {
        Agora.fixarParaTestes(AGORA, RECIFE);
        repositorio = mock(SessaoEstudoRepository.class);
        DisciplinaService disciplinas = mock(DisciplinaService.class);
        DisciplinaResponse calculo = mock(DisciplinaResponse.class);
        when(calculo.getId()).thenReturn(CALCULO);
        when(calculo.getNome()).thenReturn("Cálculo I");
        when(disciplinas.listarPorUsuario(ANA)).thenReturn(List.of(calculo));
        when(repositorio.buscarEmAndamento(ANA)).thenReturn(Optional.empty());
        when(repositorio.corrigir(any(), any(), anyInt(), any())).thenReturn(true);
        when(repositorio.excluir(any(), any())).thenReturn(true);
        servico = new CronometroService(repositorio, mock(AtividadePlanejadaRepository.class), disciplinas);
    }

    @AfterEach
    void restaurar() {
        Agora.restaurarRelogio();
    }

    private static SessaoEstudo sessao(Long id, String inicio, int estudadoSeg) {
        SessaoEstudo s = new SessaoEstudo();
        s.setId(id);
        s.setUsuarioId(ANA);
        s.setModo(ModoDeEstudo.LIVRE);
        s.setIniciadaEm(Instant.parse(inicio));
        s.setFinalizadaEm(Instant.parse(inicio).plusSeconds(estudadoSeg));
        s.setEstudadoSeg(estudadoSeg);
        return s;
    }

    private void existe(SessaoEstudo sessao) {
        when(repositorio.buscarPorId(sessao.getId(), ANA)).thenReturn(Optional.of(sessao));
    }

    @Test
    @DisplayName("diminuir o tempo e trocar a disciplina é aceito")
    void diminui() {
        existe(sessao(5L, "2026-11-16T12:00:00Z", 3 * 3600 + 20));

        servico.corrigirSessao(ANA, 5L, 40, CALCULO);

        verify(repositorio).corrigir(5L, ANA, 2400, CALCULO);
    }

    @Test
    @DisplayName("sem mudar os minutos, os segundos originais ficam (dá para trocar só a disciplina)")
    void mantemOsSegundos() {
        existe(sessao(5L, "2026-11-16T12:00:00Z", 1820));

        servico.corrigirSessao(ANA, 5L, 30, null);

        verify(repositorio).corrigir(5L, ANA, 1820, null);
    }

    @Test
    @DisplayName("não dá para aumentar, zerar nem deixar sem número")
    void naoAumenta() {
        existe(sessao(5L, "2026-11-16T12:00:00Z", 1800));

        for (Integer minutos : new Integer[]{31, 600, 0, -5, null}) {
            assertThrows(ValidationException.class, () -> servico.corrigirSessao(ANA, 5L, minutos, null),
                    "aceitou " + minutos);
        }

        verify(repositorio, never()).corrigir(any(), any(), anyInt(), any());
    }

    @Test
    @DisplayName("disciplina que não é da pessoa é recusada")
    void disciplinaAlheia() {
        existe(sessao(5L, "2026-11-16T12:00:00Z", 1800));

        assertThrows(ValidationException.class, () -> servico.corrigirSessao(ANA, 5L, 10, 999L));

        verify(repositorio, never()).corrigir(any(), any(), anyInt(), any());
    }

    @Test
    @DisplayName("sessão de outra pessoa ou inexistente é 'não encontrada' para corrigir e excluir")
    void deOutraPessoa() {
        when(repositorio.buscarPorId(eq(9L), eq(ANA))).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> servico.corrigirSessao(ANA, 9L, 1, null));
        assertThrows(NotFoundException.class, () -> servico.excluirSessao(ANA, 9L));

        verify(repositorio, never()).excluir(any(), any());
    }

    @Test
    @DisplayName("a janela é de 7 dias: o dia 10/11 ainda vale, o dia 9/11 não")
    void janelaDeSeteDias() {
        existe(sessao(1L, "2026-11-10T03:00:00Z", 600));   // 00:00 de 10/11 em Recife
        existe(sessao(2L, "2026-11-10T02:59:00Z", 600));   // 23:59 de 09/11 em Recife

        assertDoesNotThrow(() -> servico.excluirSessao(ANA, 1L));
        assertThrows(ValidationException.class, () -> servico.excluirSessao(ANA, 2L));
        assertThrows(ValidationException.class, () -> servico.corrigirSessao(ANA, 2L, 5, null));

        verify(repositorio).excluir(1L, ANA);
        verify(repositorio, never()).excluir(2L, ANA);
    }

    @Test
    @DisplayName("sessão em andamento não é corrigida nem excluída por aqui")
    void emAndamento() {
        SessaoEstudo rodando = sessao(5L, "2026-11-16T12:00:00Z", 600);
        rodando.setFinalizadaEm(null);
        existe(rodando);

        assertThrows(ValidationException.class, () -> servico.corrigirSessao(ANA, 5L, 5, null));
        assertThrows(ValidationException.class, () -> servico.excluirSessao(ANA, 5L));

        verify(repositorio, never()).excluir(any(), any());
    }

    @Test
    @DisplayName("a tela separa hoje dos dias anteriores, os mais recentes primeiro, e só hoje entra no total")
    void historico() {
        Instant inicioDeHoje = Instant.parse("2026-11-16T03:00:00Z");
        when(repositorio.listarEncerradas(eq(ANA), eq(inicioDeHoje), any()))
                .thenReturn(List.of(sessao(1L, "2026-11-16T12:00:00Z", 600)));
        when(repositorio.listarEncerradas(eq(ANA), eq(Instant.parse("2026-11-10T03:00:00Z")), eq(inicioDeHoje)))
                .thenReturn(List.of(sessao(2L, "2026-11-12T12:00:00Z", 1200), sessao(3L, "2026-11-15T12:00:00Z", 300)));

        EstadoDoCronometro estado = servico.estado(ANA);

        assertEquals(600, estado.estudadoHojeSeg());
        assertEquals(List.of(1L), estado.hoje().stream().map(SessaoDoDia::id).toList());
        assertEquals(List.of("Ontem", "12/11"), estado.anteriores().stream().map(SessaoDoDia::dia).toList());
    }
}
