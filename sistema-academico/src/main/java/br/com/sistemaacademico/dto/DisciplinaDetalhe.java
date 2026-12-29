package br.com.sistemaacademico.dto;

import java.util.List;

/**
 * Tudo o que a tela de uma disciplina mostra: o resumo (faltas, média), o que está pendente,
 * os próximos eventos e provas, as últimas anotações, o estudo da semana e as metas dela.
 */
public record DisciplinaDetalhe(
        DisciplinaResponse disciplina,
        List<TarefaResponse> tarefasPendentes,
        int tarefasConcluidas,
        List<EventoResponse> proximosEventos,
        List<AnotacaoResponse> anotacoes,
        long estudadoNaSemanaSeg,
        List<MetaDeTempoResponse> metasDeTempo,
        List<MetaDeQuantidadeResponse> metasDeQuantidade
) {

    public String estudadoNaSemanaTexto() {
        return AtividadePlanejadaResponse.textoDeDuracao((int) (estudadoNaSemanaSeg / 60));
    }

    public boolean semTarefas() {
        return tarefasPendentes.isEmpty() && tarefasConcluidas == 0;
    }
}
