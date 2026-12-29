package br.com.sistemaacademico.dto;

/** Quais avisos a pessoa quer ver: lembretes de tarefas, eventos da agenda e resumo da semana. */
public class PreferenciasNotificacao {

    private final boolean tarefas;
    private final boolean eventos;
    private final boolean resumo;

    public PreferenciasNotificacao(boolean tarefas, boolean eventos, boolean resumo) {
        this.tarefas = tarefas;
        this.eventos = eventos;
        this.resumo = resumo;
    }

    public boolean isTarefas() {
        return tarefas;
    }

    public boolean isEventos() {
        return eventos;
    }

    public boolean isResumo() {
        return resumo;
    }

    public boolean algumLigado() {
        return tarefas || eventos || resumo;
    }
}
