package br.com.sistemaacademico.dto;

/**
 * O "Comece por aqui" do painel: o que quem acabou de criar a conta já fez dos três primeiros passos.
 * Com os três feitos, o bloco some.
 */
public record PrimeirosPassos(boolean temDisciplina, boolean temTarefa, boolean temAtividade) {

    public boolean concluido() {
        return temDisciplina && temTarefa && temAtividade;
    }

    public int feitos() {
        return (temDisciplina ? 1 : 0) + (temTarefa ? 1 : 0) + (temAtividade ? 1 : 0);
    }
}
