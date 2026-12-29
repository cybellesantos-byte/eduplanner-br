package br.com.sistemaacademico.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

@DisplayName("Limite de itens das listas")
class LimiteDeListaTest {

    @Test
    @DisplayName("Sem pedido, ou com pedido estragado, vale o passo inicial")
    void padrao() {
        assertEquals(50, LimiteDeLista.ler(null));
        assertEquals(50, LimiteDeLista.ler(""));
        assertEquals(50, LimiteDeLista.ler("abc"));
        assertEquals(50, LimiteDeLista.ler("-7"));
        assertEquals(50, LimiteDeLista.ler("0"));
    }

    @Test
    @DisplayName("Um pedido válido é respeitado, mas nunca passa do máximo")
    void faixa() {
        assertEquals(100, LimiteDeLista.ler("100"));
        assertEquals(150, LimiteDeLista.ler(" 150 "));
        assertEquals(5000, LimiteDeLista.ler("999999"));
        assertEquals(5000, LimiteDeLista.ler("99999999999999999999"), "número grande demais não derruba");
    }
}
