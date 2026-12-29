package br.com.sistemaacademico.strategy.tarefa;

public final class TarefaOrdenacaoStrategyFactory {

    private TarefaOrdenacaoStrategyFactory() {
        throw new UnsupportedOperationException("Classe utilitária não pode ser instanciada.");
    }

    public static TarefaOrdenacaoStrategy obterStrategy(String criterioOrdenacao) {
        if (criterioOrdenacao == null || criterioOrdenacao.isBlank()) {
            return new OrdenacaoPorDataEntregaStrategy();
        }

        return switch (criterioOrdenacao.trim().toLowerCase()) {
            case "prioridade" -> new OrdenacaoPorPrioridadeStrategy();
            case "titulo" -> new OrdenacaoPorTituloStrategy();
            case "data", "data_entrega", "data-entrega" -> new OrdenacaoPorDataEntregaStrategy();
            default -> new OrdenacaoPorDataEntregaStrategy();
        };
    }
}