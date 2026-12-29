package br.com.sistemaacademico.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("CorDoTema: as seis cores, o padrão e a identidade")
class CorDoTemaTest {

    @Test
    @DisplayName("São seis cores, com estes nomes, nesta ordem")
    void seisCores() {
        assertEquals(
                List.of("ameixa", "azul", "verde-azulado", "terracota", "verde-musgo", "rosa"),
                CorDoTema.valores()
        );
    }

    @Test
    @DisplayName("O padrão de dentro e a cor de fora são o azul")
    void padraoEIdentidadeSaoAzul() {
        assertEquals("azul", CorDoTema.PADRAO.valor());
        assertEquals("azul", CorDoTema.IDENTIDADE.valor());
    }

    @Test
    @DisplayName("valida() aceita só o nome exato; vazio, nulo, outra caixa e inventado são recusados")
    void validaSoONomeExato() {
        for (String cor : CorDoTema.valores()) {
            assertTrue(CorDoTema.valida(cor), cor);
        }

        for (String ruim : new String[]{null, "", " ", "roxo", "AZUL", "Azul", "azul ", "verde", "VERDE_MUSGO"}) {
            assertFalse(CorDoTema.valida(ruim), "[" + ruim + "]");
        }
    }

    @Test
    @DisplayName("Cada cor tem nome para mostrar na tela")
    void todasTemRotulo() {
        for (CorDoTema cor : CorDoTema.values()) {
            assertFalse(cor.rotulo().isBlank(), cor.valor());
        }
        assertEquals("Verde-azulado", CorDoTema.VERDE_AZULADO.rotulo());
    }
}
