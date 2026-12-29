package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.AtividadePlanejadaResponse;
import br.com.sistemaacademico.dto.EscalaDeEstudo;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.model.SessaoEstudo;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * As contas do "Tempo de estudo", sem banco e sem tela: só números. Por isso dá para testar cada regra isolada.
 *
 * Planejado = soma da duração das atividades planejadas (atividade sem duração não entra).
 * Estudado  = soma do tempo estudado nas sessões ENCERRADAS, no dia em que a sessão COMEÇOU.
 */
public final class CalculoDeEstudo {

    /** Menos que isso não é "dia de estudo" (o cronômetro nem guarda sessões menores). */
    public static final long MINIMO_PARA_CONTAR_O_DIA_EM_SEGUNDOS = 60;

    private CalculoDeEstudo() {
        throw new UnsupportedOperationException("Classe utilitária não pode ser instanciada.");
    }

    /** Minutos planejados em cada dia. Dia sem atividade com duração não aparece no mapa. */
    public static Map<LocalDate, Integer> planejadoPorDia(List<AtividadePlanejada> atividades) {
        Map<LocalDate, Integer> porDia = new HashMap<>();

        for (AtividadePlanejada a : atividades) {
            if (a.getDuracaoMin() != null) {
                porDia.merge(a.getDia(), a.getDuracaoMin(), Integer::sum);
            }
        }

        return porDia;
    }

    /**
     * Segundos estudados em cada dia, no fuso dado. Uma sessão conta inteira no dia em que começou
     * (mesmo que atravesse a meia-noite): é simples de explicar e não perde nem repete tempo.
     */
    public static Map<LocalDate, Long> estudadoPorDia(List<SessaoEstudo> sessoes, ZoneId zona) {
        Map<LocalDate, Long> porDia = new HashMap<>();

        for (SessaoEstudo s : sessoes) {
            if (s.getEstudadoSeg() == null) {
                continue; // sessão ainda em andamento: não tem tempo estudado gravado
            }

            porDia.merge(s.getIniciadaEm().atZone(zona).toLocalDate(), s.getEstudadoSeg().longValue(), Long::sum);
        }

        return porDia;
    }

    /**
     * Quantos dias seguidos, até hoje, a pessoa estudou. Hoje ainda não "quebra" a sequência: se hoje ainda não
     * houve estudo, conta a partir de ontem. Um dia sem estudo (que não seja hoje) zera.
     */
    public static int sequenciaAtual(Set<LocalDate> diasComEstudo, LocalDate hoje) {
        LocalDate dia = diasComEstudo.contains(hoje) ? hoje : hoje.minusDays(1);
        int sequencia = 0;

        while (diasComEstudo.contains(dia)) {
            sequencia++;
            dia = dia.minusDays(1);
        }

        return sequencia;
    }

    /** O tamanho de uma barra (0 a 100) em relação à maior da lista. Sem máximo, 0. */
    public static int percentual(long valor, long maximo) {
        if (maximo <= 0 || valor <= 0) {
            return 0;
        }

        return (int) Math.round(100.0 * valor / maximo);
    }

    /** Os "passos" possíveis da régua de um gráfico, em minutos: valores fáceis de ler. */
    private static final int[] PASSOS_DA_REGUA = {5, 10, 15, 20, 30, 60, 120, 180, 240, 360, 480, 720, 1440};

    /** No máximo quantos "degraus" a régua tem (4 degraus = 5 linhas, contando o zero): sem poluir o gráfico. */
    private static final int DEGRAUS_NA_REGUA = 4;

    /**
     * A régua de um gráfico para valores de até {@code maiorMin} minutos: escolhe o menor passo "redondo" que
     * cobre o maior valor com no máximo 4 degraus, e arredonda o topo para cima. Ex.: 120 min vira 0, 30min, 1h,
     * 1h30 e 2h; 420 min vira 0, 2h, 4h, 6h e 8h. Sem nenhum valor, a régua vai de 0 a 1h (nunca fica vazia nem
     * divide por zero).
     */
    public static EscalaDeEstudo escala(long maiorMin) {
        long alvo = Math.max(maiorMin, 1);
        int passo = PASSOS_DA_REGUA[PASSOS_DA_REGUA.length - 1];

        if (maiorMin <= 0) {
            passo = 30; // sem dados: de 0 a 1 hora, em dois degraus
            alvo = 60;
        } else {
            for (int candidato : PASSOS_DA_REGUA) {
                if (Math.ceil((double) alvo / candidato) <= DEGRAUS_NA_REGUA) {
                    passo = candidato;
                    break;
                }
            }
        }

        int degraus = (int) Math.max(1, Math.ceil((double) alvo / passo));
        int topo = degraus * passo;

        List<EscalaDeEstudo.MarcaDaEscala> marcas = new ArrayList<>();
        for (int i = 0; i <= degraus; i++) {
            int minutos = i * passo;

            marcas.add(new EscalaDeEstudo.MarcaDaEscala(
                    minutos == 0 ? "0" : AtividadePlanejadaResponse.textoCompacto(minutos),
                    (int) Math.round(100.0 * minutos / topo)));
        }

        return new EscalaDeEstudo(topo, marcas);
    }

    /** Estudado / planejado, em %. Nada planejado: nulo (não existe "cumprido" de zero). Pode passar de 100. */
    public static Integer cumpridoPct(long estudadoMin, long planejadoMin) {
        if (planejadoMin <= 0) {
            return null;
        }

        return (int) Math.round(100.0 * estudadoMin / planejadoMin);
    }
}
