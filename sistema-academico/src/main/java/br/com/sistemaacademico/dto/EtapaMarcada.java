package br.com.sistemaacademico.dto;

/** O estado de uma etapa depois de marcada ou desmarcada, com a contagem nova da atividade dela. */
public record EtapaMarcada(Long atividadeId, boolean concluida, int etapasFeitas, int etapasTotal) {
}
