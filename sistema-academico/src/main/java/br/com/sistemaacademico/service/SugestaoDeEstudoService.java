package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.DisciplinaDeEstudo;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.dto.PlanoDeHoje;
import br.com.sistemaacademico.dto.ItemDoPlano;
import br.com.sistemaacademico.dto.SugestaoDeEstudo;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.enums.StatusDisciplina;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.repository.AtividadePlanejadaRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * "O que estudar hoje": põe na frente as disciplinas em andamento que mais precisam de atenção. Cada motivo soma
 * pontos; quanto mais perto o prazo, mais pontos. Pouco estudo na semana só pesa quando já existe outro motivo.
 * Mostra também o que o Planejamento tem para hoje e o que ficou para trás. Só lê o que as outras telas já guardam.
 */
public class SugestaoDeEstudoService {

    public static final int LIMITE_DE_SUGESTOES = 3;
    static final int DIAS_DE_EVENTO = 14;
    static final int DIAS_DE_TAREFA = 7;
    static final int DIAS_PARA_TRAS = 7;
    private static final BigDecimal MEDIA_DE_ATENCAO = BigDecimal.valueOf(7);
    private static final long POUCO_ESTUDO_SEG = 60 * 60;

    private final DisciplinaService disciplinaService;
    private final TarefaService tarefaService;
    private final EventoService eventoService;
    private final TempoDeEstudoService tempoDeEstudoService;
    private final AtividadePlanejadaRepository atividades;

    public SugestaoDeEstudoService(DisciplinaService disciplinaService, TarefaService tarefaService,
                                   EventoService eventoService, TempoDeEstudoService tempoDeEstudoService,
                                   AtividadePlanejadaRepository atividades) {
        this.atividades = atividades;
        this.disciplinaService = disciplinaService;
        this.tarefaService = tarefaService;
        this.eventoService = eventoService;
        this.tempoDeEstudoService = tempoDeEstudoService;
    }

    public List<SugestaoDeEstudo> sugerir(Long usuarioId) {
        List<DisciplinaResponse> disciplinas = disciplinaService.listarPorUsuario(usuarioId);

        if (disciplinas.isEmpty()) {
            return List.of();
        }

        LocalDateTime agora = Agora.agora();
        Map<String, Long> estudado = tempoDeEstudoService.semana(usuarioId, agora.toLocalDate()).disciplinas().stream()
                .collect(Collectors.toMap(DisciplinaDeEstudo::nome, DisciplinaDeEstudo::estudadoSeg, Long::sum));

        return calcular(disciplinas, tarefaService.listarPorUsuario(usuarioId),
                eventoService.listarPorUsuario(usuarioId), estudado, agora);
    }

    public PlanoDeHoje planoDeHoje(Long usuarioId) {
        LocalDate hoje = Agora.hoje();
        Map<Long, String> nomes = disciplinaService.listarPorUsuario(usuarioId).stream()
                .collect(Collectors.toMap(DisciplinaResponse::getId, DisciplinaResponse::getNome));

        return separar(atividades.listarPorPeriodo(usuarioId, hoje.minusDays(DIAS_PARA_TRAS), hoje), nomes, hoje);
    }

    /**
     * Hoje entra tudo (o feito aparece riscado). Dos dias anteriores, só o que não foi concluído, sem repetir: o que
     * já está no plano de hoje não aparece de novo, e de itens com o mesmo nome fica só o mais recente.
     */
    static PlanoDeHoje separar(List<AtividadePlanejada> lista, Map<Long, String> nomes, LocalDate hoje) {
        List<ItemDoPlano> deHoje = new ArrayList<>();
        Map<String, ItemDoPlano> paraTras = new LinkedHashMap<>();

        for (AtividadePlanejada a : lista) {
            ItemDoPlano item = new ItemDoPlano(a.getId(), a.getTitulo(), nomes.get(a.getDisciplinaId()), a.getDia(),
                    a.getHoraInicio(), a.getDuracaoMin(), a.isConcluida());

            if (a.getDia().equals(hoje)) {
                deHoje.add(item);
            } else if (a.getDia().isBefore(hoje) && !a.isConcluida()) {
                paraTras.merge(chave(item), item, (antigo, novo) -> novo.dia().isAfter(antigo.dia()) ? novo : antigo);
            }
        }

        deHoje.forEach(item -> paraTras.remove(chave(item)));

        return new PlanoDeHoje(deHoje, List.copyOf(paraTras.values()));
    }

    private static String chave(ItemDoPlano item) {
        return String.valueOf(item.titulo()).trim().toLowerCase();
    }

    static List<SugestaoDeEstudo> calcular(List<DisciplinaResponse> disciplinas, List<TarefaResponse> tarefas,
                                           List<EventoResponse> eventos, Map<String, Long> estudadoSeg,
                                           LocalDateTime agora) {
        LocalDate hoje = agora.toLocalDate();
        List<SugestaoDeEstudo> sugestoes = new ArrayList<>();

        for (DisciplinaResponse disciplina : disciplinas) {
            if (disciplina.getStatus() == StatusDisciplina.CONCLUIDA) {
                continue;
            }

            List<String> motivos = new ArrayList<>();
            int pontos = 0;

            EventoResponse proximo = eventos.stream()
                    .filter(e -> Objects.equals(e.getDisciplinaId(), disciplina.getId()))
                    .filter(e -> !e.getDataEvento().isBefore(agora)
                            && ChronoUnit.DAYS.between(hoje, e.getDataEvento().toLocalDate()) <= DIAS_DE_EVENTO)
                    // a prova pesa mais que um evento qualquer que venha antes dela
                    .min(Comparator.comparing((EventoResponse e) -> !"PROVA".equals(e.getCategoria()))
                            .thenComparing(EventoResponse::getDataEvento))
                    .orElse(null);

            if (proximo != null) {
                int dias = (int) ChronoUnit.DAYS.between(hoje, proximo.getDataEvento().toLocalDate());
                boolean prova = "PROVA".equals(proximo.getCategoria());
                pontos += prova ? 100 - 5 * dias : 50 - 2 * dias;
                motivos.add(proximo.categoriaTexto().toLowerCase() + " " + quando(dias));
            }

            List<LocalDate> entregas = tarefas.stream()
                    .filter(t -> Objects.equals(t.getDisciplinaId(), disciplina.getId()))
                    .filter(t -> t.getStatus() != StatusTarefa.CONCLUIDA && t.getDataEntrega() != null)
                    .map(TarefaResponse::getDataEntrega)
                    .sorted()
                    .toList();

            long atrasadas = entregas.stream().filter(data -> data.isBefore(hoje)).count();
            if (atrasadas > 0) {
                pontos += 50;
                motivos.add(atrasadas == 1 ? "1 tarefa atrasada" : atrasadas + " tarefas atrasadas");
            }

            LocalDate entrega = entregas.stream()
                    .filter(data -> !data.isBefore(hoje) && !data.isAfter(hoje.plusDays(DIAS_DE_TAREFA)))
                    .findFirst()
                    .orElse(null);
            if (entrega != null) {
                int dias = (int) ChronoUnit.DAYS.between(hoje, entrega);
                pontos += 40 - 3 * dias;
                motivos.add("tarefa para entregar " + quando(dias));
            }

            if (disciplina.getMedia() != null && disciplina.getMedia().compareTo(MEDIA_DE_ATENCAO) < 0) {
                pontos += 25;
                motivos.add("média " + DisciplinaResponse.formatarNota(disciplina.getMedia()));
            }

            if (pontos == 0) {
                continue;
            }

            long segundos = estudadoSeg.getOrDefault(disciplina.getNome(), 0L);
            if (segundos < POUCO_ESTUDO_SEG) {
                pontos += 15;
                motivos.add(segundos < 60 ? "nada estudado nesta semana" : "pouco estudo nesta semana");
            }

            sugestoes.add(new SugestaoDeEstudo(disciplina.getId(), disciplina.getNome(), disciplina.getCor(),
                    pontos, motivos));
        }

        return sugestoes.stream()
                .sorted(Comparator.comparingInt(SugestaoDeEstudo::pontos).reversed()
                        .thenComparing(SugestaoDeEstudo::disciplina))
                .limit(LIMITE_DE_SUGESTOES)
                .toList();
    }

    private static String quando(int dias) {
        return dias == 0 ? "hoje" : dias == 1 ? "amanhã" : "em " + dias + " dias";
    }
}
