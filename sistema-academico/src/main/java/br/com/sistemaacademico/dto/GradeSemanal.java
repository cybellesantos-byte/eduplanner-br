package br.com.sistemaacademico.dto;

import java.util.List;

/**
 * A semana inteira, de dois jeitos: {@code dias} (um embaixo do outro, no celular) e {@code linhas}
 * (tabela de horário por dia, no computador). As células de uma linha seguem a ordem de {@code dias}.
 */
public record GradeSemanal(List<Dia> dias, List<Linha> linhas, int total, boolean temConflito) {

    public record Dia(int numero, String nome, List<Aula> aulas) {
    }

    public record Linha(String horario, List<List<Aula>> celulas) {
    }
}
