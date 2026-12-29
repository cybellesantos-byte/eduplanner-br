package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.MuitasTentativasException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Teto diário")
class LimiteDiarioTest {

    @Test
    @DisplayName("Barra depois do máximo, separa as chaves e libera passadas 24 horas")
    void tetoDeUmDia() {
        AtomicLong relogio = new AtomicLong(1_000);
        LimiteDiario limite = new LimiteDiario(2, relogio::get);

        assertTrue(limite.permitir("a"));
        assertTrue(limite.permitir("a"));
        assertFalse(limite.permitir("a"));
        assertThrows(MuitasTentativasException.class, () -> limite.exigir("a"));
        assertTrue(limite.permitir("b"));

        relogio.addAndGet(24 * 60 * 60 * 1000L);
        assertTrue(limite.permitir("a"));
    }
}
