package br.com.sistemaacademico.dto;

/** Uma sessão já encerrada, como aparece no histórico (de hoje ou dos dias anteriores). */
public record SessaoDoDia(
        Long id,
        String dia,
        int minutos,
        Long disciplinaId,
        String horaInicio,
        String modoNome,
        String disciplinaNome,
        String atividadeTitulo,
        String duracaoTexto
) {
}
