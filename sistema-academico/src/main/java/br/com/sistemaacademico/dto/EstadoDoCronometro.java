package br.com.sistemaacademico.dto;

import java.util.List;

/**
 * Tudo o que a tela do cronômetro precisa: a sessão em andamento (ou nenhuma) e o histórico de hoje.
 *
 * @param ativa          nula quando não há cronômetro em andamento
 * @param hoje           as sessões já encerradas hoje, da mais antiga à mais nova
 * @param estudadoHojeSeg o que já conta como estudo hoje (encerradas + o que já foi da sessão em andamento)
 */
public record EstadoDoCronometro(SessaoAtiva ativa, List<SessaoDoDia> hoje, long estudadoHojeSeg,
                                 List<SessaoDoDia> anteriores) {

    /** "1h 25min" ou "0min". */
    public String getEstudadoHojeTexto() {
        return AtividadePlanejadaResponse.textoDeDuracao((int) (estudadoHojeSeg / 60));
    }
}
