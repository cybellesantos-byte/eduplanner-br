package br.com.sistemaacademico.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * A seção "Tempo de estudo" da tela Progresso: planejado x estudado de uma semana, por dia e por disciplina,
 * a constância e as últimas semanas.
 *
 * @param planejadoMin    soma da duração das atividades planejadas na semana (atividade sem duração não entra)
 * @param estudadoSeg     soma do tempo estudado nas sessões encerradas que começaram na semana
 * @param cumpridoPct     estudado / planejado, em %, ou nulo se nada foi planejado (pode passar de 100)
 * @param diasEstudados   em quantos dos 7 dias da semana houve estudo
 * @param sequenciaAtual  quantos dias seguidos, até hoje, a pessoa estudou (hoje ainda não "quebra" a sequência)
 * @param ultimasSemanas  as 8 semanas que terminam na semana mostrada, da mais antiga à mais nova
 * @param escalaDosDias   a régua do gráfico dos 7 dias (0, 1h, 2h...)
 * @param escalaDasSemanas a régua do gráfico das 8 semanas
 */
public record TempoDeEstudo(
        LocalDate inicio,
        String titulo,
        LocalDate semanaAnterior,
        LocalDate proximaSemana,
        boolean estaSemana,
        List<DiaDeEstudo> dias,
        int planejadoMin,
        long estudadoSeg,
        Integer cumpridoPct,
        List<DisciplinaDeEstudo> disciplinas,
        int diasEstudados,
        int sequenciaAtual,
        List<SemanaDeEstudoResumo> ultimasSemanas,
        EscalaDeEstudo escalaDosDias,
        EscalaDeEstudo escalaDasSemanas
) {

    public String planejadoTexto() {
        return planejadoMin <= 0 ? "0min" : AtividadePlanejadaResponse.textoDeDuracao(planejadoMin);
    }

    public String estudadoTexto() {
        return AtividadePlanejadaResponse.textoDeDuracao((int) (estudadoSeg / 60));
    }

    /** O tamanho da barra do "cumprido": de 0 a 100 (o número pode passar de 100, a barra não). */
    public int cumpridoBarra() {
        return cumpridoPct == null ? 0 : Math.min(100, cumpridoPct);
    }

    /** Nada planejado e nada estudado na semana. */
    public boolean semDados() {
        return planejadoMin <= 0 && estudadoSeg < 60;
    }

    public boolean temPlanejamento() {
        return planejadoMin > 0;
    }

    /** "3 dias", "1 dia" ou "nenhuma". */
    public String sequenciaTexto() {
        if (sequenciaAtual <= 0) {
            return "nenhuma";
        }

        return sequenciaAtual == 1 ? "1 dia" : sequenciaAtual + " dias";
    }
}
