package br.com.sistemaacademico.dto;

import java.time.LocalDate;

/** Uma meta de quantidade pronta para a tela: "20 de 100 páginas", barra, prazo e se está atrasada. */
public record MetaDeQuantidadeResponse(
        Long id,
        String titulo,
        String unidade,
        int alvo,
        int atual,
        LocalDate prazo,
        Long disciplinaId,
        String disciplinaNome,
        boolean atrasada
) {

    public boolean cumprida() {
        return atual >= alvo;
    }

    /** 0 a 100, para a barra (passar da meta não estoura a barra). */
    public int percentual() {
        return (int) Math.min(100, atual * 100L / alvo);
    }

    /** "20 de 100 páginas". */
    public String progressoTexto() {
        return atual + " de " + alvo + " " + unidade;
    }

    /** "faltam 80" ou "meta cumprida". */
    public String faltaTexto() {
        return cumprida() ? "meta cumprida" : "faltam " + (alvo - atual);
    }

    /** O prazo como "dd/MM/yyyy", ou nulo se não tem. */
    public String prazoTexto() {
        return prazo == null ? null : "%02d/%02d/%d".formatted(prazo.getDayOfMonth(), prazo.getMonthValue(), prazo.getYear());
    }

    /** O valor do campo de data da janela de edição (yyyy-MM-dd), ou vazio. */
    public String prazoCampo() {
        return prazo == null ? "" : prazo.toString();
    }
}
