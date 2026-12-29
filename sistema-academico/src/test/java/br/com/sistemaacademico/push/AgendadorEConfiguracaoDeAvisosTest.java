package br.com.sistemaacademico.push;

import br.com.sistemaacademico.service.AvisosPorPushService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

@DisplayName("Agendador de avisos e a hora configurada")
class AgendadorEConfiguracaoDeAvisosTest {

    @Test
    @DisplayName("A hora padrão é 8; aceita de 0 a 23 e não liga com valor inválido")
    void horaConfigurada() {
        assertEquals(8, ConfiguracaoAvisos.criar(null).hora());
        assertEquals(8, ConfiguracaoAvisos.criar("  ").hora());
        assertEquals(0, ConfiguracaoAvisos.criar("0").hora());
        assertEquals(23, ConfiguracaoAvisos.criar(" 23 ").hora());

        for (String ruim : new String[]{"24", "-1", "oito", "8.5", "99"}) {
            assertThrows(IllegalStateException.class, () -> ConfiguracaoAvisos.criar(ruim), ruim);
        }
    }

    @Test
    @DisplayName("Um ciclo chama o serviço com a hora de agora")
    void cicloChamaOServico() {
        AvisosPorPushService servico = mock(AvisosPorPushService.class);

        new AgendadorDeAvisos(servico).ciclo();

        verify(servico, times(1)).executar(any(LocalDateTime.class));
    }

    @Test
    @DisplayName("Erro (até Error) dentro do ciclo NUNCA escapa: o agendador não pode morrer")
    void erroNaoMataOAgendador() {
        AvisosPorPushService servico = mock(AvisosPorPushService.class);
        doThrow(new RuntimeException("falha qualquer")).when(servico).executar(any());

        AgendadorDeAvisos agendador = new AgendadorDeAvisos(servico);

        assertDoesNotThrow(agendador::ciclo);

        doThrow(new OutOfMemoryError("simulado")).when(servico).executar(any());
        assertDoesNotThrow(agendador::ciclo);
    }

    @Test
    @DisplayName("Ligar duas vezes não cria dois agendadores, e parar é seguro mesmo sem ter ligado")
    void ligarEPararComSeguranca() {
        AgendadorDeAvisos agendador = new AgendadorDeAvisos(mock(AvisosPorPushService.class));

        assertDoesNotThrow(agendador::parar);

        agendador.iniciar();
        agendador.iniciar();
        assertDoesNotThrow(agendador::parar);
        assertDoesNotThrow(agendador::parar);
    }
}
