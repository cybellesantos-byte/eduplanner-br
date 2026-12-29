package br.com.sistemaacademico.dto;

import java.util.List;

public class    DashboardAtividadesResponse {

    private final List<TarefaResponse> proximasTarefas;
    private final List<EventoResponse> eventosDaSemana;
    private final List<AnotacaoResponse> ultimasAnotacoes;
    private final Long tarefasPendentes;
    private final Long tarefasConcluidas;

    public DashboardAtividadesResponse(
            List<TarefaResponse> proximasTarefas,
            List<EventoResponse> eventosDaSemana,
            List<AnotacaoResponse> ultimasAnotacoes,
            Long tarefasPendentes,
            Long tarefasConcluidas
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

    public Long getTarefasPendentes() {
        return tarefasPendentes;
    }

    public Long getTarefasConcluidas() {
        return tarefasConcluidas;
    }
}