package br.com.sistemaacademico.config;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URL;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Confere o logback.xml de PRODUÇÃO (o dos testes é outro): sem ele, tudo ficava em
 * DEBUG e o log crescia ~1,6 MB por minuto.
 */
@DisplayName("Configuração dos logs (logback.xml)")
class ConfiguracaoDeLogTest {

    @AfterEach
    void limpar() {
        System.clearProperty("LOG_LEVEL");
    }

    private LoggerContext carregar() throws Exception {
        URL arquivo = getClass().getResource("/logback.xml");
        assertNotNull(arquivo, "logback.xml não está em src/main/resources");

        LoggerContext contexto = new LoggerContext();
        JoranConfigurator configurador = new JoranConfigurator();
        configurador.setContext(contexto);
        configurador.doConfigure(arquivo);
        return contexto;
    }

    @Test
    @DisplayName("Por padrão o nível é INFO (e não DEBUG)")
    void padraoEInfo() throws Exception {
        assertEquals(Level.INFO, carregar().getLogger("ROOT").getLevel());
    }

    @Test
    @DisplayName("LOG_LEVEL muda o nível sem recompilar")
    void variavelMudaONivel() throws Exception {
        System.setProperty("LOG_LEVEL", "DEBUG");
        assertEquals(Level.DEBUG, carregar().getLogger("ROOT").getLevel());

        System.setProperty("LOG_LEVEL", "WARN");
        assertEquals(Level.WARN, carregar().getLogger("ROOT").getLevel());
    }

    @Test
    @DisplayName("Servidor, pool de conexões e templates ficam em WARN mesmo com tudo em DEBUG")
    void bibliotecasBarulhentasSilenciadas() throws Exception {
        System.setProperty("LOG_LEVEL", "DEBUG");
        LoggerContext contexto = carregar();

        assertEquals(Level.WARN, contexto.getLogger("org.eclipse.jetty").getLevel());
        assertEquals(Level.WARN, contexto.getLogger("com.zaxxer.hikari").getLevel());
        assertEquals(Level.WARN, contexto.getLogger("org.thymeleaf").getLevel());
    }
}