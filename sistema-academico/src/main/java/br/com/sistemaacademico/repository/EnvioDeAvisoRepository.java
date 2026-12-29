package br.com.sistemaacademico.repository;

import java.time.LocalDate;

/** O registro de "já mandei o aviso de hoje para esta pessoa?" (tabela push_envios). */
public interface EnvioDeAvisoRepository {

    /**
     * Reserva a vez de enviar o aviso de {@code dia} a esta pessoa. Devolve true só se for permitido
     * tentar agora: ainda não houve envio do dia e as tentativas não passaram do limite.
     * A reserva é atômica: dois agendamentos juntos não conseguem os dois.
     */
    boolean reservar(Long usuarioId, LocalDate dia, int limiteDeTentativas);

    /** O aviso chegou a pelo menos um aparelho: não tenta mais hoje. */
    void marcarEntregue(Long usuarioId, LocalDate dia);

    /** Apaga os registros de antes de {@code dia} (não servem mais). */
    void apagarAnterioresA(LocalDate dia);
}
