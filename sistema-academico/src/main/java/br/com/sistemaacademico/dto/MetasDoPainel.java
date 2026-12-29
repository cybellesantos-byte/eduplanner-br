package br.com.sistemaacademico.dto;

import java.util.List;

/**
 * O cartão "Minhas metas" do painel.
 *
 * @param itens    até 3 metas ainda não cumpridas, as mais urgentes primeiro
 * @param temMeta  se a pessoa tem alguma meta (para separar "nenhuma meta" de "tudo cumprido")
 */
public record MetasDoPainel(List<Item> itens, boolean temMeta) {

    public record Item(String nome, String detalhe, String falta, int percentual, boolean atrasada) {
    }
}
