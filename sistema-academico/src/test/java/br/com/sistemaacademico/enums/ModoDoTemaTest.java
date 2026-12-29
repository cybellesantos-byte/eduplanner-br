package br.com.sistemaacademico.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("ModoDoTema: automático, claro e escuro")
class ModoDoTemaTest {

    @Test
    @DisplayName("São três modos, com estes nomes, nesta ordem")
    void tresModos() {
        assertEquals(List.of("automatico", "claro", "escuro"), ModoDoTema.valores());
    }

    @Test
    @DisplayName("O padrão segue o computador; o das telas de fora é sempre claro")
    void padraoEIdentidade() {
        assertEquals("automatico", ModoDoTema.PADRAO.valor());
        assertEquals("claro", ModoDoTema.IDENTIDADE.valor());
    }

    @Test
    @DisplayName("valida() aceita só o nome exato; vazio, nulo, outra caixa e inventado são recusados")
    void validaSoONomeExato() {
        for (String modo : ModoDoTema.valores()) {
            assertTrue(ModoDoTema.valida(modo), modo);
        }

        for (String ruim : new String[]{null, "", " ", "noturno", "ESCURO", "Claro", "escuro ", "dark"}) {
            assertFalse(ModoDoTema.valida(ruim), "[" + ruim + "]");
        }
    }

    @Test
    @DisplayName("Cada modo tem nome para mostrar na tela")
    void todosTemRotulo() {
        for (ModoDoTema modo : ModoDoTema.values()) {
            assertFalse(modo.rotulo().isBlank(), modo.valor());
        }
        assertEquals("Seguir o computador", ModoDoTema.AUTOMATICO.rotulo());
    }
}
