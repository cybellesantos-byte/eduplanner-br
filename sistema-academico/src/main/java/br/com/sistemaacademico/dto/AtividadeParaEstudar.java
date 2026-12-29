package br.com.sistemaacademico.dto;

/**
 * A atividade planejada que a pessoa vai estudar agora ("Começar a estudar"): o que a tela do cronômetro
 * usa para já vir preenchida.
 *
 * @param duracaoMin a duração planejada, se a atividade tiver uma
 */
public record AtividadeParaEstudar(Long id, String titulo, Long disciplinaId, Integer duracaoMin) {

    /** A regressiva sugerida: a duração planejada, se couber nos limites do cronômetro; senão, nada (fica o Livre). */
    public Integer regressivaSugeridaMin() {
        return duracaoMin != null && duracaoMin >= 1 && duracaoMin <= 720 ? duracaoMin : null;
    }
}
