package br.com.sistemaacademico.model;

/** Os três jeitos de usar o cronômetro. */
public enum ModoDeEstudo {

    /** Conta para cima, até a pessoa parar. */
    LIVRE("Livre"),

    /** Conta para baixo, a partir de uma quantidade de minutos escolhida. */
    REGRESSIVA("Regressiva"),

    /** Blocos de foco e pausa, repetindo até a pessoa parar. */
    POMODORO("Pomodoro");

    private final String nome;

    ModoDeEstudo(String nome) {
        this.nome = nome;
    }

    public String getNome() {
        return nome;
    }
}
