package br.com.sistemaacademico.dto;

import br.com.sistemaacademico.enums.SituacaoDeFaltas;
import br.com.sistemaacademico.enums.StatusDisciplina;

import java.math.BigDecimal;

public class DisciplinaResponse {

    private final Long id;
    private final String nome;
    private final String professor;
    private final Integer cargaHoraria;
    private final Integer totalAulas;
    private final Integer faltas;
    private final Double percentualFrequencia;
    private final StatusDisciplina status;
    private final BigDecimal media;
    private final Integer faltasPermitidas;
    private Integer cor;

    public DisciplinaResponse(
            Long id,
            String nome,
            String professor,
            Integer cargaHoraria,
            Integer totalAulas,
            Integer faltas,
            Double percentualFrequencia,
            StatusDisciplina status,
            BigDecimal media
    ) {
        this(id, nome, professor, cargaHoraria, totalAulas, faltas, percentualFrequencia, status, media, null);
    }

    public DisciplinaResponse(
            Long id,
            String nome,
            String professor,
            Integer cargaHoraria,
            Integer totalAulas,
            Integer faltas,
            Double percentualFrequencia,
            StatusDisciplina status,
            BigDecimal media,
            Integer faltasPermitidas
    ) {
        this.id = id;
        this.nome = nome;
        this.professor = professor;
        this.cargaHoraria = cargaHoraria;
        this.totalAulas = totalAulas;
        this.faltas = faltas;
        this.percentualFrequencia = percentualFrequencia;
        this.status = status;
        this.media = media;
        this.faltasPermitidas = faltasPermitidas;
    }

    /** Cor escolhida pela pessoa (0 a 5); nulo = automática. */
    public Integer getCor() {
        return cor;
    }

    public DisciplinaResponse comCor(Integer escolhida) {
        this.cor = escolhida;
        return this;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getProfessor() {
        return professor;
    }

    public Integer getCargaHoraria() {
        return cargaHoraria;
    }

    public Integer getTotalAulas() {
        return totalAulas;
    }

    public Integer getFaltas() {
        return faltas;
    }

    public Double getPercentualFrequencia() {
        return percentualFrequencia;
    }

    public StatusDisciplina getStatus() {
        return status;
    }

    public BigDecimal getMedia() {
        return media;
    }

    /** Largura da barra da média: a média vai de 0 a 10, a barra de 0 a 100 (sem média, 0). */
    public int mediaPercentual() {
        if (media == null) {
            return 0;
        }

        return Math.max(0, Math.min(100, media.multiply(BigDecimal.TEN).intValue()));
    }

    /** Largura da barra da frequência: 0 a 100, arredondada (sem dado, 0). */
    public int frequenciaPercentual() {
        if (percentualFrequencia == null) {
            return 0;
        }

        return (int) Math.max(0, Math.min(100, Math.round(percentualFrequencia)));
    }

    /** A nota como a pessoa lê, com vírgula: "7,0", "8,5", "7,25". Nulo continua nulo. */
    public static String formatarNota(BigDecimal nota) {
        if (nota == null) {
            return null;
        }

        return new java.text.DecimalFormat("0.0#",
                java.text.DecimalFormatSymbols.getInstance(java.util.Locale.forLanguageTag("pt-BR")))
                .format(nota);
    }

    public String mediaTexto() {
        return formatarNota(media);
    }

    /** Faltas que a instituição permite; nulo = a pessoa não informou. */
    public Integer getFaltasPermitidas() {
        return faltasPermitidas;
    }

    /** Quantas faltas ainda cabem no limite (nunca negativo); nulo = sem limite informado. */
    public Integer getFaltasRestantes() {
        if (faltasPermitidas == null) {
            return null;
        }

        return Math.max(0, faltasPermitidas - faltasOuZero());
    }

    public SituacaoDeFaltas getSituacaoFaltas() {
        return SituacaoDeFaltas.de(faltasOuZero(), faltasPermitidas);
    }

    /** "3 de 7" com limite, "3" sem limite (para as telas; sem "get" de propósito, não entra no JSON). */
    public String faltasTexto() {
        return faltasPermitidas == null
                ? String.valueOf(faltasOuZero())
                : faltasOuZero() + " de " + faltasPermitidas;
    }

    /** "restam 4", "no limite", "passou do limite" ou vazio (sem limite informado). */
    public String situacaoTexto() {
        return switch (getSituacaoFaltas()) {
            case SEM_LIMITE -> "";
            case OK, ATENCAO -> getFaltasRestantes() == 1 ? "resta 1" : "restam " + getFaltasRestantes();
            case NO_LIMITE -> "no limite";
            case EXCEDIDO -> "passou do limite";
        };
    }

    private int faltasOuZero() {
        return faltas == null ? 0 : faltas;
    }
}
