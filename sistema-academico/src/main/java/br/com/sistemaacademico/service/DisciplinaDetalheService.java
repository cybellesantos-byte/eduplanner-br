package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.AnotacaoResponse;
import br.com.sistemaacademico.dto.DisciplinaDeEstudo;
import br.com.sistemaacademico.dto.DisciplinaDetalhe;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.enums.StatusTarefa;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/** Junta, para uma disciplina, o que as outras telas já guardam sobre ela. Só leitura. */
public class DisciplinaDetalheService {

    public static final int LIMITE_DE_EVENTOS = 5;
    public static final int LIMITE_DE_ANOTACOES = 5;

    private final DisciplinaService disciplinaService;
    private final TarefaService tarefaService;
    private final EventoService eventoService;
    private final AnotacaoService anotacaoService;
    private final TempoDeEstudoService tempoDeEstudoService;
    private final MetaDeTempoService metaDeTempoService;
    private final MetaDeQuantidadeService metaDeQuantidadeService;

    public DisciplinaDetalheService(
            DisciplinaService disciplinaService,
            TarefaService tarefaService,
            EventoService eventoService,
            AnotacaoService anotacaoService,
            TempoDeEstudoService tempoDeEstudoService,
            MetaDeTempoService metaDeTempoService,
            MetaDeQuantidadeService metaDeQuantidadeService
    ) {
        this.disciplinaService = disciplinaService;
        this.tarefaService = tarefaService;
        this.eventoService = eventoService;
        this.anotacaoService = anotacaoService;
        this.tempoDeEstudoService = tempoDeEstudoService;
        this.metaDeTempoService = metaDeTempoService;
        this.metaDeQuantidadeService = metaDeQuantidadeService;
    }

    /** Dá "não encontrada" se a disciplina não existe ou é de outra pessoa. */
    public DisciplinaDetalhe montar(Long disciplinaId, Long usuarioId) {
        DisciplinaResponse disciplina = disciplinaService.buscarPorId(disciplinaId, usuarioId);

        LocalDate hoje = Agora.hoje();
        LocalDateTime agora = Agora.agora();

        List<TarefaResponse> tarefas = tarefaService.listarPorDisciplina(disciplinaId, usuarioId);

        List<TarefaResponse> pendentes = tarefas.stream()
                .filter(t -> t.getStatus() != StatusTarefa.CONCLUIDA)
                .sorted(Comparator.comparing(TarefaResponse::getDataEntrega,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        List<EventoResponse> proximos = eventoService.listarPorDisciplina(disciplinaId, usuarioId).stream()
                .filter(e -> !e.getDataEvento().isBefore(agora))
                .limit(LIMITE_DE_EVENTOS)
                .toList();

        List<AnotacaoResponse> anotacoes = anotacaoService.listarPorDisciplina(disciplinaId, usuarioId).stream()
                .sorted(Comparator.comparing(AnotacaoResponse::getId).reversed())
                .limit(LIMITE_DE_ANOTACOES)
                .toList();

        long estudado = tempoDeEstudoService.semana(usuarioId, hoje).disciplinas().stream()
                .filter(d -> d.nome().equals(disciplina.getNome()))
                .mapToLong(DisciplinaDeEstudo::estudadoSeg)
                .sum();

        return new DisciplinaDetalhe(
                disciplina,
                pendentes,
                tarefas.size() - pendentes.size(),
                proximos,
                anotacoes,
                estudado,
                metaDeTempoService.daSemana(usuarioId).stream()
                        .filter(m -> disciplinaId.equals(m.disciplinaId()))
                        .toList(),
                metaDeQuantidadeService.listarPorUsuario(usuarioId).stream()
                        .filter(m -> disciplinaId.equals(m.disciplinaId()))
                        .toList()
        );
    }
}
