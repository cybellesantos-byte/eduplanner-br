package br.com.sistemaacademico.email;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("ConfiguracaoEmail")
class ConfiguracaoEmailTest {

    private ConfiguracaoEmail criar(
            String host,
            String porta,
            String usuario,
            String senha,
            String remetente,
            String startTls,
            String urlBase
    ) {
        return ConfiguracaoEmail.criar(
                host, porta, usuario, senha, remetente, startTls, urlBase
        );
    }

    @Test
    @DisplayName("Sem nada configurado, o envio fica desligado e os padrões valem")
    void semConfiguracaoFicaDesligado() {
        ConfiguracaoEmail c = criar(null, null, null, null, null, null, null);

        assertFalse(c.configurado());
        assertFalse(c.usaAutenticacao());
        assertEquals(587, c.porta());
        assertEquals("http://localhost:8080", c.urlBase());
        assertTrue(c.startTls());
    }

    @Test
    @DisplayName("Host em branco conta como não configurado")
    void hostEmBrancoNaoConfigura() {
        ConfiguracaoEmail c = criar("   ", null, null, null, null, null, null);

        assertFalse(c.configurado());
        assertNull(c.host());
    }

    @Test
    @DisplayName("Com host definido, o envio está configurado")
    void comHostConfigura() {
        ConfiguracaoEmail c = criar("localhost", "1025", null, null, null, "false", null);

        assertTrue(c.configurado());
        assertEquals(1025, c.porta());
        assertFalse(c.startTls());
    }

    @Test
    @DisplayName("Com usuário, usa autenticação")
    void comUsuarioUsaAutenticacao() {
        ConfiguracaoEmail c = criar("smtp.exemplo.com", "587", "ana@exemplo.com", "segredo", null, null, null);

        assertTrue(c.usaAutenticacao());
    }

    @Test
    @DisplayName("Sem remetente, usa o usuário quando ele é um e-mail")
    void remetenteVemDoUsuario() {
        ConfiguracaoEmail c = criar("smtp.exemplo.com", null, "ana@exemplo.com", "x", null, null, null);

        assertEquals("ana@exemplo.com", c.remetente());
    }

    @Test
    @DisplayName("Sem remetente nem usuário, usa o remetente padrão")
    void remetentePadrao() {
        ConfiguracaoEmail c = criar("localhost", null, null, null, null, null, null);

        assertEquals("nao-responda@eduplanner.local", c.remetente());
    }

    @Test
    @DisplayName("Recusa porta que não é número")
    void recusaPortaInvalida() {
        assertThrows(
                IllegalStateException.class,
                () -> criar("localhost", "abc", null, null, null, null, null)
        );
    }

    @Test
    @DisplayName("Recusa porta fora de 1 a 65535")
    void recusaPortaForaDoIntervalo() {
        assertThrows(
                IllegalStateException.class,
                () -> criar("localhost", "0", null, null, null, null, null)
        );
        assertThrows(
                IllegalStateException.class,
                () -> criar("localhost", "70000", null, null, null, null, null)
        );
    }

    @Test
    @DisplayName("O endereço do sistema precisa começar com http:// ou https://")
    void recusaUrlBaseSemProtocolo() {
        assertThrows(
                IllegalStateException.class,
                () -> criar("localhost", null, null, null, null, null, "meusite.com.br")
        );
    }

    @Test
    @DisplayName("Barras no fim do endereço são removidas")
    void removeBarrasDoFim() {
        ConfiguracaoEmail c = criar("localhost", null, null, null, null, null, "https://eduplanner.exemplo.com///");

        assertEquals("https://eduplanner.exemplo.com", c.urlBase());
    }

    @Test
    @DisplayName("A senha do e-mail nunca aparece ao imprimir a configuração")
    void toStringNaoVazaSenha() {
        ConfiguracaoEmail c = criar("smtp.exemplo.com", "587", "ana@exemplo.com", "SEGREDO-123", null, null, null);

        assertFalse(c.toString().contains("SEGREDO-123"));
    }

    @Test
    @DisplayName("Sem APP_BASE_URL, usa o endereço que o Render informa; com ela, ela manda")
    void usaOEnderecoDoRender() {
        try {
            System.setProperty("RENDER_EXTERNAL_URL", "https://meu-site.onrender.com");
            assertEquals("https://meu-site.onrender.com", ConfiguracaoEmail.lerDoAmbiente().urlBase());

            System.setProperty("APP_BASE_URL", "https://outro.com/");
            assertEquals("https://outro.com", ConfiguracaoEmail.lerDoAmbiente().urlBase());
        } finally {
            System.clearProperty("RENDER_EXTERNAL_URL");
            System.clearProperty("APP_BASE_URL");
        }
    }
}
