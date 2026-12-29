package br.com.sistemaacademico.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("ConfiguracaoServidor")
class ConfiguracaoServidorTest {

    @Test
    @DisplayName("Sem configuração, usa a porta padrão 8080")
    void semConfiguracaoUsaPortaPadrao() {
        assertEquals(8080, ConfiguracaoServidor.resolverPorta(null));
    }

    @Test
    @DisplayName("Valor em branco é tratado como ausente")
    void valorEmBrancoUsaPortaPadrao() {
        assertEquals(8080, ConfiguracaoServidor.resolverPorta("   "));
    }

    @Test
    @DisplayName("Usa a porta configurada")
    void usaPortaConfigurada() {
        assertEquals(8099, ConfiguracaoServidor.resolverPorta("8099"));
    }

    @Test
    @DisplayName("Ignora espaços em volta do número")
    void ignoraEspacos() {
        assertEquals(9000, ConfiguracaoServidor.resolverPorta("  9000 "));
    }

    @Test
    @DisplayName("Aceita os limites 1 e 65535")
    void aceitaOsLimites() {
        assertEquals(1, ConfiguracaoServidor.resolverPorta("1"));
        assertEquals(65535, ConfiguracaoServidor.resolverPorta("65535"));
    }

    @Test
    @DisplayName("Recusa texto que não é número")
    void recusaTexto() {
        IllegalStateException erro = assertThrows(
                IllegalStateException.class,
                () -> ConfiguracaoServidor.resolverPorta("abc")
        );

        assertTrue(erro.getMessage().contains("abc"));
    }

    @Test
    @DisplayName("Recusa porta zero, negativa ou acima de 65535")
    void recusaForaDoIntervalo() {
        assertThrows(IllegalStateException.class,
                () -> ConfiguracaoServidor.resolverPorta("0"));
        assertThrows(IllegalStateException.class,
                () -> ConfiguracaoServidor.resolverPorta("-1"));
        assertThrows(IllegalStateException.class,
                () -> ConfiguracaoServidor.resolverPorta("65536"));
    }

    @Test
    @DisplayName("Recusa número decimal")
    void recusaDecimal() {
        assertThrows(IllegalStateException.class,
                () -> ConfiguracaoServidor.resolverPorta("80.5"));
    }
}
