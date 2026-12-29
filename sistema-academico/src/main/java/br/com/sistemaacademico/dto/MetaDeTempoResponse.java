package br.com.sistemaacademico.dto;

/**
 * Uma meta de tempo já com o quanto foi estudado na semana (somado das sessões do cronômetro).
 * Nada de % manual: o progresso é sempre estudado / meta.
 */
public record MetaDeTempoResponse(
        Long id,
        Long disciplinaId,
        String disciplinaNome,
        int minutosPorSemana,
        long estudadoSeg
) {

    /** "Geral" para a meta sem disciplina. */
    public String nome() {
        return disciplinaNome == null ? "Geral (todo o estudo)" : disciplinaNome;
    }

    /** "10h", "4h 30min". */
    public String metaTexto() {
        return AtividadePlanejadaResponse.textoDeDuracao(minutosPorSemana);
    }

    /** "0min", "6h 15min" (arredonda para baixo: só conta o minuto completo). */
    public String estudadoTexto() {
        return AtividadePlanejadaResponse.textoDeDuracao((int) (estudadoSeg / 60));
    }

    /** 0 a 100, para a barra (passar da meta não estoura a barra). */
    public int percentual() {
        long metaSeg = minutosPorSemana * 60L;

        return (int) Math.min(100, estudadoSeg * 100 / metaSeg);
    }

    public boolean cumprida() {
        return estudadoSeg >= minutosPorSemana * 60L;
    }

    /** "faltam 3h 45min" ou "meta cumprida". */
    public String faltaTexto() {
        if (cumprida()) {
            return "meta cumprida";
        }

        long faltaMin = (minutosPorSemana * 60L - estudadoSeg + 59) / 60;

        return "faltam " + AtividadePlanejadaResponse.textoDeDuracao((int) faltaMin);
    }

    /** O valor do campo "horas por semana" na janela de edição: 4.5 para 4h30. */
    public String horasCampo() {
        return minutosPorSemana % 60 == 0
                ? String.valueOf(minutosPorSemana / 60)
                : String.valueOf(minutosPorSemana / 60.0);
    }
}
