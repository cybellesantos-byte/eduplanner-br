package br.com.sistemaacademico.dto;

import java.util.List;

public class DashboardResponse {

    private final List<TarefaResponse> proximasTarefas;
    private final List<EventoResponse> eventosDaSemana;
    private final List<AnotacaoResponse> ultimasAnotacoes;
    private final Integer tarefasPendentes;
    private final Integer tarefasConcluidas;

    public DashboardResponse(
            List<TarefaResponse> proximasTarefas,
            List<EventoResponse> eventosDaSemana,
            List<AnotacaoResponse> ultimasAnotacoes,
            Integer tarefasPendentes,
            Integer tarefasConcluidas
    ) {
        this.proximasTarefas = proximasTarefas;
        this.eventosDaSemana = eventosDaSemana;
        this.ultimasAnotacoes = ultimasAnotacoes;
        this.tarefasPendentes = tarefasPendentes;
        this.tarefasConcluidas = tarefasConcluidas;
    }

    public List<TarefaResponse> getProximasTarefas() {
        return proximasTarefas;
    }

    public List<EventoResponse> getEventosDaSemana() {
        return eventosDaSemana;
    }

    public List<AnotacaoResponse> getUltimasAnotacoes() {
        return ultimasAnotacoes;
    }

    public Integer getTarefasPendentes() {
        return tarefasPendentes;
    }

    public Integer getTarefasConcluidas() {
        return tarefasConcluidas;
    }

}