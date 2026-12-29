package br.com.sistemaacademico.dto;

import java.util.List;

/**
 * A régua de um gráfico de colunas: o maior valor que cabe nele e as linhas de referência (0, 1h, 2h...).
 * Os valores são "redondos" (múltiplos de uma hora, meia hora...) para a régua ser fácil de ler.
 *
 * @param maximoMin o valor do topo do gráfico, em minutos (as colunas são desenhadas em relação a ele)
 * @param marcas    as linhas de referência, da base para o topo (a primeira é o zero)
 */
public record EscalaDeEstudo(int maximoMin, List<MarcaDaEscala> marcas) {

    /**
     * Uma linha de referência.
     *
     * @param texto       "0", "1h", "1h 30min"...
     * @param posicaoPct  a altura da linha no gráfico, de 0 (base) a 100 (topo)
     */
    public record MarcaDaEscala(String texto, int posicaoPct) {
    }
}
