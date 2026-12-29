package br.com.sistemaacademico.dto;

/**
 * Quanto a pessoa estudou numa disciplina na semana.
 *
 * @param cor        0 a 5: a mesma disciplina tem sempre a mesma cor (a regra do Planejamento)
 * @param percentual 0 a 100, em relação à disciplina mais estudada da semana (o tamanho da barra)
 */
public record DisciplinaDeEstudo(String nome, long estudadoSeg, int cor, int percentual) {

    public String estudadoTexto() {
        return AtividadePlanejadaResponse.textoDeDuracao((int) (estudadoSeg / 60));
    }
}
