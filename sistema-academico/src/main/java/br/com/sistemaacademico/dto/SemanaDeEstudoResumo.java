package br.com.sistemaacademico.dto;

import java.time.LocalDate;

/**
 * Uma semana no gráfico das últimas semanas.
 *
 * @param rotulo       o dia em que a semana começa, como "16/11"
 * @param selecionada  é a semana que a tela está mostrando em detalhe
 */
public record SemanaDeEstudoResumo(
        LocalDate inicio,
        String rotulo,
        int planejadoMin,
        long estudadoSeg,
        int planejadoPct,
        int estudadoPct,
        boolean selecionada
) {

    public String planejadoTexto() {
        return planejadoMin <= 0 ? "—" : AtividadePlanejadaResponse.textoDeDuracao(planejadoMin);
    }

    public String estudadoTexto() {
        long minutos = estudadoSeg / 60;

        return minutos <= 0 ? "—" : AtividadePlanejadaResponse.textoDeDuracao((int) minutos);
    }

    public String estudadoCompacto() {
        return AtividadePlanejadaResponse.textoCompacto(estudadoSeg / 60);
    }

    public String planejadoCompacto() {
        return AtividadePlanejadaResponse.textoCompacto(planejadoMin);
    }

    public String detalhe() {
        return "Semana de " + rotulo + ": planejado " + planejadoTexto() + ", estudado " + estudadoTexto();
    }
}
