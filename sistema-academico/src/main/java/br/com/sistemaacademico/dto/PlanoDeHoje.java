package br.com.sistemaacademico.dto;

import java.util.List;

/** O que o Planejamento tem para hoje e o que ficou sem fazer nos últimos dias. */
public record PlanoDeHoje(List<ItemDoPlano> hoje, List<ItemDoPlano> paraTras) {

    public boolean vazio() {
        return hoje.isEmpty() && paraTras.isEmpty();
    }
}
