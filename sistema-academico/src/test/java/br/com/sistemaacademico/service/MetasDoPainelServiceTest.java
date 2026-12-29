package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.MetaDeQuantidadeResponse;
import br.com.sistemaacademico.dto.MetaDeTempoResponse;
import br.com.sistemaacademico.dto.MetasDoPainel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Cartão 'Minhas metas' do painel")
class MetasDoPainelServiceTest {

    private static final Long ANA = 1L;

    private final MetaDeTempoService tempo = mock(MetaDeTempoService.class);
    private final MetaDeQuantidadeService quantidade = mock(MetaDeQuantidadeService.class);
    private final MetasDoPainelService servico = new MetasDoPainelService(tempo, quantidade);

    private static MetaDeQuantidadeResponse quantidade(String titulo, int atual, String prazo, boolean atrasada) {
        return new MetaDeQuantidadeResponse(1L, titulo, "páginas", 10, atual,
                prazo == null ? null : LocalDate.parse(prazo), null, null, atrasada);
    }

    private static MetaDeTempoResponse tempo(long estudadoSeg) {
        return new MetaDeTempoResponse(1L, null, null, 120, estudadoSeg);
    }

    private MetasDoPainel com(List<MetaDeTempoResponse> t, List<MetaDeQuantidadeResponse> q) {
        when(tempo.daSemana(ANA)).thenReturn(t);
        when(quantidade.listarPorUsuario(ANA)).thenReturn(q);
        return servico.de(ANA);
    }

    private static List<String> nomes(MetasDoPainel metas) {
        return metas.itens().stream().map(MetasDoPainel.Item::nome).toList();
    }

    @Test
    @DisplayName("no máximo 3, na ordem: atrasada, prazo mais próximo, tempo da semana, sem prazo")
    void ordemELimite() {
        MetasDoPainel metas = com(List.of(tempo(3600)), List.of(
                quantidade("sem prazo", 0, null, false),
                quantidade("longe", 0, "2027-03-01", false),
                quantidade("atrasada", 4, "2026-01-10", true)));

        assertEquals(List.of("atrasada", "longe", "Geral (todo o estudo)"), nomes(metas));
        assertTrue(metas.itens().get(0).atrasada());
        assertEquals("4 de 10 páginas · atrasada, era até 10/01/2026", metas.itens().get(0).detalhe());
        assertEquals("faltam 6", metas.itens().get(0).falta());
        assertEquals("1h de 2h nesta semana", metas.itens().get(2).detalhe());
        assertEquals(50, metas.itens().get(2).percentual());
    }

    @Test
    @DisplayName("meta cumprida não aparece; com tudo cumprido, a pessoa continua 'tendo meta'")
    void cumpridasSaem() {
        MetasDoPainel metas = com(List.of(tempo(7200)), List.of(quantidade("feita", 10, null, false)));

        assertTrue(metas.itens().isEmpty());
        assertTrue(metas.temMeta());
    }

    @Test
    @DisplayName("sem nenhuma meta")
    void semMetas() {
        MetasDoPainel metas = com(List.of(), List.of());

        assertTrue(metas.itens().isEmpty());
        assertFalse(metas.temMeta());
    }
}
