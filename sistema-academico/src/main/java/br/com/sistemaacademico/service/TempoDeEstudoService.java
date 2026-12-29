package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.AtividadePlanejadaResponse;
import br.com.sistemaacademico.dto.DiaDeEstudo;
import br.com.sistemaacademico.dto.DisciplinaDeEstudo;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EscalaDeEstudo;
import br.com.sistemaacademico.dto.SemanaDeEstudoResumo;
import br.com.sistemaacademico.dto.SemanaPlanejada;
import br.com.sistemaacademico.dto.TempoDeEstudo;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.model.SessaoEstudo;
import br.com.sistemaacademico.repository.AtividadePlanejadaRepository;
import br.com.sistemaacademico.repository.SessaoEstudoRepository;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * O "Tempo de estudo" da tela Progresso: o que a pessoa planejou estudar contra o que o cronômetro mediu.
 * Só lê (nada é gravado) e cada pessoa só enxerga o que é dela.
 */
public class TempoDeEstudoService {

    /** Quantas semanas aparecem no gráfico de evolução (a semana mostrada e as 7 anteriores). */
    public static final int SEMANAS_NO_GRAFICO = 8;

    /** Até quantos dias para trás se procura a sequência de dias seguidos. */
    public static final int DIAS_PARA_A_SEQUENCIA = 365;

    private static final DateTimeFormatter DIA_E_MES = DateTimeFormatter.ofPattern("dd/MM");

    private final AtividadePlanejadaRepository atividades;
    private final SessaoEstudoRepository sessoes;
    private final DisciplinaService disciplinaService;

    public TempoDeEstudoService(
            AtividadePlanejadaRepository atividades,
            SessaoEstudoRepository sessoes,
            DisciplinaService disciplinaService
    ) {
        this.atividades = atividades;
        this.sessoes = sessoes;
        this.disciplinaService = disciplinaService;
    }

    /** A semana (segunda a domingo) que contém {@code qualquerDiaDaSemana}, com tudo já somado. */
    public TempoDeEstudo semana(Long usuarioId, LocalDate qualquerDiaDaSemana) {
        if (usuarioId == null || usuarioId <= 0) {
            throw new ValidationException("Usuário inválido.");
        }

        LocalDate hoje = Agora.hoje();
        ZoneId zona = Agora.zona();

        LocalDate inicio = PlanejamentoService.segundaDaSemana(qualquerDiaDaSemana);
        LocalDate fim = inicio.plusDays(6);
        LocalDate inicioDoGrafico = inicio.minusWeeks(SEMANAS_NO_GRAFICO - 1L);

        // Uma consulta de atividades e uma de sessões cobrem a semana, o gráfico e a sequência.
        List<AtividadePlanejada> planejadas = atividades.listarPorPeriodo(usuarioId, inicioDoGrafico, fim);

        LocalDate sessoesDesde = inicioDoGrafico.isBefore(hoje.minusDays(DIAS_PARA_A_SEQUENCIA))
                ? inicioDoGrafico
                : hoje.minusDays(DIAS_PARA_A_SEQUENCIA);
        LocalDate sessoesAte = fim.isAfter(hoje) ? fim : hoje;

        List<SessaoEstudo> encerradas = sessoes.listarEncerradas(
                usuarioId,
                sessoesDesde.atStartOfDay(zona).toInstant(),
                sessoesAte.plusDays(1).atStartOfDay(zona).toInstant());

        Map<LocalDate, Integer> planejadoPorDia = CalculoDeEstudo.planejadoPorDia(planejadas);
        Map<LocalDate, Long> estudadoPorDia = CalculoDeEstudo.estudadoPorDia(encerradas, zona);

        // ---- os sete dias
        long maiorDoDia = 0;
        for (int i = 0; i < 7; i++) {
            LocalDate dia = inicio.plusDays(i);
            maiorDoDia = Math.max(maiorDoDia, Math.max(planejadoPorDia.getOrDefault(dia, 0) * 60L,
                    estudadoPorDia.getOrDefault(dia, 0L)));
        }

        // A régua do gráfico (0, 1h, 2h...): o topo dela, e não o maior valor, é o que vale 100% de altura.
        EscalaDeEstudo escalaDosDias = CalculoDeEstudo.escala(paraCimaEmMinutos(maiorDoDia));
        long topoDosDiasSeg = escalaDosDias.maximoMin() * 60L;

        List<DiaDeEstudo> dias = new ArrayList<>();
        int planejadoMin = 0;
        long estudadoSeg = 0;
        int diasEstudados = 0;

        for (int i = 0; i < 7; i++) {
            LocalDate dia = inicio.plusDays(i);
            int planejado = planejadoPorDia.getOrDefault(dia, 0);
            long estudado = estudadoPorDia.getOrDefault(dia, 0L);

            dias.add(new DiaDeEstudo(
                    dia,
                    dia.equals(hoje),
                    planejado,
                    estudado,
                    CalculoDeEstudo.percentual(planejado * 60L, topoDosDiasSeg),
                    CalculoDeEstudo.percentual(estudado, topoDosDiasSeg)));

            planejadoMin += planejado;
            estudadoSeg += estudado;

            if (estudado >= CalculoDeEstudo.MINIMO_PARA_CONTAR_O_DIA_EM_SEGUNDOS) {
                diasEstudados++;
            }
        }

        // ---- a sequência de dias seguidos (conta até hoje, mesmo que a semana mostrada seja outra)
        Set<LocalDate> diasComEstudo = new HashSet<>();
        estudadoPorDia.forEach((dia, segundos) -> {
            if (segundos >= CalculoDeEstudo.MINIMO_PARA_CONTAR_O_DIA_EM_SEGUNDOS) {
                diasComEstudo.add(dia);
            }
        });

        UltimasSemanas ultimas = ultimasSemanas(inicioDoGrafico, inicio, planejadoPorDia, estudadoPorDia);

        return new TempoDeEstudo(
                inicio,
                SemanaPlanejada.tituloDaSemana(inicio),
                inicio.minusWeeks(1),
                inicio.plusWeeks(1),
                !hoje.isBefore(inicio) && !hoje.isAfter(fim),
                dias,
                planejadoMin,
                estudadoSeg,
                CalculoDeEstudo.cumpridoPct(estudadoSeg / 60, planejadoMin),
                disciplinasDaSemana(usuarioId, encerradas, inicio, fim, zona),
                diasEstudados,
                CalculoDeEstudo.sequenciaAtual(diasComEstudo, hoje),
                ultimas.resumos(),
                escalaDosDias,
                ultimas.escala()
        );
    }

    // -------------------------------------------------------------- interno

    private List<DisciplinaDeEstudo> disciplinasDaSemana(
            Long usuarioId,
            List<SessaoEstudo> encerradas,
            LocalDate inicio,
            LocalDate fim,
            ZoneId zona
    ) {
        Map<Long, DisciplinaResponse> nomes = disciplinaService.listarPorUsuario(usuarioId).stream()
                .collect(Collectors.toMap(DisciplinaResponse::getId, d -> d, (a, b) -> a, LinkedHashMap::new));

        // A chave é o id da disciplina; sessão sem disciplina (ou de uma disciplina apagada) vira "Sem disciplina".
        Map<String, long[]> somaPorNome = new LinkedHashMap<>();

        for (SessaoEstudo s : encerradas) {
            LocalDate dia = s.getIniciadaEm().atZone(zona).toLocalDate();

            if (s.getEstudadoSeg() == null || dia.isBefore(inicio) || dia.isAfter(fim)) {
                continue;
            }

            DisciplinaResponse d = s.getDisciplinaId() == null ? null : nomes.get(s.getDisciplinaId());
            String nome = d == null ? "Sem disciplina" : d.getNome();
            long cor = d == null ? 0 : d.getId() % AtividadePlanejadaResponse.CORES;

            long[] valores = somaPorNome.computeIfAbsent(nome, k -> new long[]{0, cor});
            valores[0] += s.getEstudadoSeg();
        }

        long maior = somaPorNome.values().stream().mapToLong(v -> v[0]).max().orElse(0);

        return somaPorNome.entrySet().stream()
                .map(e -> new DisciplinaDeEstudo(
                        e.getKey(),
                        e.getValue()[0],
                        (int) e.getValue()[1],
                        CalculoDeEstudo.percentual(e.getValue()[0], maior)))
                .sorted(Comparator.comparingLong(DisciplinaDeEstudo::estudadoSeg).reversed())
                .toList();
    }

    /** O gráfico das semanas: as 8 colunas e a régua dele. */
    private record UltimasSemanas(List<SemanaDeEstudoResumo> resumos, EscalaDeEstudo escala) {
    }

    /** Segundos para minutos, arredondando para cima (59 s ainda ocupa 1 minuto na régua). */
    private static long paraCimaEmMinutos(long segundos) {
        return (segundos + 59) / 60;
    }

    private static UltimasSemanas ultimasSemanas(
            LocalDate inicioDoGrafico,
            LocalDate semanaSelecionada,
            Map<LocalDate, Integer> planejadoPorDia,
            Map<LocalDate, Long> estudadoPorDia
    ) {
        int[] planejadoMin = new int[SEMANAS_NO_GRAFICO];
        long[] estudadoSeg = new long[SEMANAS_NO_GRAFICO];

        for (int semana = 0; semana < SEMANAS_NO_GRAFICO; semana++) {
            for (int dia = 0; dia < 7; dia++) {
                LocalDate data = inicioDoGrafico.plusWeeks(semana).plusDays(dia);

                planejadoMin[semana] += planejadoPorDia.getOrDefault(data, 0);
                estudadoSeg[semana] += estudadoPorDia.getOrDefault(data, 0L);
            }
        }

        // O tamanho das colunas é em relação ao topo da régua, que cobre a maior semana do gráfico.
        long maior = 0;
        for (int semana = 0; semana < SEMANAS_NO_GRAFICO; semana++) {
            maior = Math.max(maior, Math.max(planejadoMin[semana] * 60L, estudadoSeg[semana]));
        }

        EscalaDeEstudo escala = CalculoDeEstudo.escala(paraCimaEmMinutos(maior));
        long topoSeg = escala.maximoMin() * 60L;

        List<SemanaDeEstudoResumo> semanas = new ArrayList<>();

        for (int semana = 0; semana < SEMANAS_NO_GRAFICO; semana++) {
            LocalDate inicioDaSemana = inicioDoGrafico.plusWeeks(semana);

            semanas.add(new SemanaDeEstudoResumo(
                    inicioDaSemana,
                    inicioDaSemana.format(DIA_E_MES),
                    planejadoMin[semana],
                    estudadoSeg[semana],
                    CalculoDeEstudo.percentual(planejadoMin[semana] * 60L, topoSeg),
                    CalculoDeEstudo.percentual(estudadoSeg[semana], topoSeg),
                    inicioDaSemana.equals(semanaSelecionada)));
        }

        return new UltimasSemanas(semanas, escala);
    }
}
