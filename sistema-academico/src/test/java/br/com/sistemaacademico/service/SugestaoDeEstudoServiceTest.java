package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.dto.SugestaoDeEstudo;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusDisciplina;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.model.AtividadePlanejada;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SugestaoDeEstudoServiceTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 14, 10, 0);
    private static final LocalDate HOJE = AGORA.toLocalDate();

    private static DisciplinaResponse disciplina(long id, String nome, String media, StatusDisciplina status) {
        return new DisciplinaResponse(id, nome, "Prof", 60, 30, 0, 100.0, status,
                media == null ? null : new BigDecimal(media));
    }

    private static EventoResponse prova(long disciplinaId, int dias) {
        EventoResponse evento = mock(EventoResponse.class);
        when(evento.getDisciplinaId()).thenReturn(disciplinaId);
        when(evento.getCategoria()).thenReturn("PROVA");
        when(evento.categoriaTexto()).thenReturn("Prova");
        when(evento.getDataEvento()).thenReturn(AGORA.plusDays(dias));
        return evento;
    }

    private static TarefaResponse tarefa(long disciplinaId, int dias, StatusTarefa status) {
        return new TarefaResponse(1L, "Lista", null, HOJE.plusDays(dias), PrioridadeTarefa.MEDIA, status, disciplinaId);
    }

    @Test
    void provaProximaVemNaFrenteECarregaOsMotivos() {
        var sugestoes = SugestaoDeEstudoService.calcular(
                List.of(disciplina(1, "Redes", "5.5", StatusDisciplina.EM_ANDAMENTO),
                        disciplina(2, "Calculo", null, StatusDisciplina.EM_ANDAMENTO)),
                List.of(), List.of(prova(2, 3)), Map.of("Redes", 7200L), AGORA);

        assertEquals(List.of("Calculo", "Redes"), sugestoes.stream().map(SugestaoDeEstudo::disciplina).toList());
        assertEquals("Prova em 3 dias · nada estudado nesta semana", sugestoes.get(0).motivosTexto());
        assertTrue(sugestoes.get(1).motivosTexto().startsWith("Média 5,5"));
    }

    @Test
    void tarefaAtrasadaEDaSemanaContam_concluidaNao() {
        var sugestoes = SugestaoDeEstudoService.calcular(
                List.of(disciplina(1, "Redes", null, StatusDisciplina.EM_ANDAMENTO)),
                List.of(tarefa(1, -2, StatusTarefa.PENDENTE), tarefa(1, 1, StatusTarefa.PENDENTE),
                        tarefa(1, -5, StatusTarefa.CONCLUIDA)),
                List.of(), Map.of("Redes", 7200L), AGORA);

        assertEquals("1 tarefa atrasada · tarefa para entregar amanhã", sugestoes.get(0).motivosTexto());
    }

    @Test
    void semMotivoOuConcluidaNaoAparece_eNoMaximoTres() {
        assertTrue(SugestaoDeEstudoService.calcular(
                List.of(disciplina(1, "Ok", "9", StatusDisciplina.EM_ANDAMENTO),
                        disciplina(2, "Fim", "3", StatusDisciplina.CONCLUIDA)),
                List.of(tarefa(1, 30, StatusTarefa.PENDENTE)), List.of(prova(1, 40)), Map.of(), AGORA).isEmpty());

        var muitas = java.util.stream.LongStream.rangeClosed(1, 5)
                .mapToObj(i -> disciplina(i, "D" + i, "4", StatusDisciplina.EM_ANDAMENTO)).toList();
        assertEquals(3, SugestaoDeEstudoService.calcular(muitas, List.of(), List.of(), Map.of(), AGORA).size());
    }

    private static AtividadePlanejada atividade(String titulo, int dias, boolean concluida) {
        AtividadePlanejada a = new AtividadePlanejada();
        a.setTitulo(titulo);
        a.setDisciplinaId(1L);
        a.setDia(HOJE.plusDays(dias));
        a.setConcluida(concluida);
        return a;
    }

    @Test
    void planoMostraTudoDeHojeESoOQueFicouPorFazerDeAntes() {
        var plano = SugestaoDeEstudoService.separar(
                List.of(atividade("feita ontem", -1, true), atividade("esquecida", -2, false),
                        atividade("de hoje", 0, false), atividade("de hoje feita", 0, true),
                        atividade("de hoje", -3, false), atividade("Esquecida", -5, false)),
                Map.of(1L, "Redes"), HOJE);

        assertEquals(List.of("de hoje", "de hoje feita"), plano.hoje().stream().map(i -> i.titulo()).toList());
        assertEquals(List.of("esquecida"), plano.paraTras().stream().map(i -> i.titulo()).toList());
        assertEquals("Redes", plano.hoje().get(0).detalhe());
    }
}
