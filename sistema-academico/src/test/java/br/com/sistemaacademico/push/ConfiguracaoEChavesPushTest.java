package br.com.sistemaacademico.push;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigInteger;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Push: configuração das chaves e gerador VAPID")
class ConfiguracaoEChavesPushTest {

    @Test
    @DisplayName("Só está configurado com as DUAS chaves; sem elas o push fica desligado")
    void configuradoSoComAsDuasChaves() {
        assertTrue(ConfiguracaoPush.criar("pub", "priv", null).configurado());

        assertFalse(ConfiguracaoPush.criar(null, null, null).configurado());
        assertFalse(ConfiguracaoPush.criar("pub", null, null).configurado());
        assertFalse(ConfiguracaoPush.criar(null, "priv", null).configurado());
        assertFalse(ConfiguracaoPush.criar("  ", "  ", null).configurado());
    }

    @Test
    @DisplayName("O contato padrão é um mailto; mailto: e https:// são aceitos; outra coisa impede ligar")
    void contato() {
        assertEquals(ConfiguracaoPush.CONTATO_PADRAO, ConfiguracaoPush.criar("a", "b", "").contato());
        assertEquals("mailto:eu@exemplo.com", ConfiguracaoPush.criar("a", "b", " mailto:eu@exemplo.com ").contato());
        assertEquals("https://eduplanner.exemplo.com", ConfiguracaoPush.criar("a", "b", "https://eduplanner.exemplo.com").contato());

        assertThrows(IllegalStateException.class, () -> ConfiguracaoPush.criar("a", "b", "eu@exemplo.com"));
        assertThrows(IllegalStateException.class, () -> ConfiguracaoPush.criar("a", "b", "http://inseguro.com"));
    }

    @Test
    @DisplayName("O gerador cria chave pública de 65 bytes (0x04 + X + Y) e privada de 32, em Base64 url-safe")
    void tamanhosDasChaves() throws Exception {
        String[] chaves = GeradorDeChavesVapid.gerar();

        byte[] publica = Base64.getUrlDecoder().decode(chaves[0]);
        byte[] privada = Base64.getUrlDecoder().decode(chaves[1]);

        assertEquals(65, publica.length);
        assertEquals(0x04, publica[0]);
        assertEquals(32, privada.length);
        assertTrue(chaves[0].matches("[A-Za-z0-9_-]+") && chaves[1].matches("[A-Za-z0-9_-]+"), "deve ser url-safe, sem + / =");
    }

    @Test
    @DisplayName("Cada geração produz um par diferente")
    void paresDiferentes() throws Exception {
        assertNotEquals(GeradorDeChavesVapid.gerar()[1], GeradorDeChavesVapid.gerar()[1]);
    }

    @Test
    @DisplayName("Número pequeno ou com byte de sinal vira exatamente 32 bytes")
    void preencheAs32Posicoes() {
        byte[] curto = GeradorDeChavesVapid.para32Bytes(BigInteger.valueOf(5));
        assertEquals(32, curto.length);
        assertEquals(5, curto[31]);
        assertEquals(0, curto[0]);

        byte[] comSinal = GeradorDeChavesVapid.para32Bytes(BigInteger.ONE.shiftLeft(255)); // byte de sinal extra
        assertEquals(32, comSinal.length);
        assertEquals((byte) 0x80, comSinal[0]);

        assertArrayEquals(new byte[32], GeradorDeChavesVapid.para32Bytes(BigInteger.ZERO));
    }

    @Test
    @DisplayName("As chaves geradas são aceitas pelo enviador de verdade")
    void chavesGeradasFuncionamNoEnviador() throws Exception {
        String[] chaves = GeradorDeChavesVapid.gerar();

        new EnviadorPushWebPush(ConfiguracaoPush.criar(chaves[0], chaves[1], null)); // não pode lançar exceção
    }

    @Test
    @DisplayName("Chaves inválidas impedem criar o enviador, com mensagem clara")
    void chavesInvalidas() {
        assertThrows(IllegalStateException.class,
                () -> new EnviadorPushWebPush(ConfiguracaoPush.criar("lixo", "lixo", null)));
    }
}
