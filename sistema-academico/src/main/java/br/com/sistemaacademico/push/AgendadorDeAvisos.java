package br.com.sistemaacademico.push;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.service.AvisosPorPushService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Acorda a cada poucos minutos e pede ao {@link AvisosPorPushService} para ver se há aviso a mandar.
 * Quem decide se já passou da hora e se a pessoa já recebeu hoje é o serviço (com registro no banco);
 * por isso acordar com frequência é barato e faz o sistema "se atualizar" sozinho se ele ligar
 * depois da hora do aviso.
 */
public class AgendadorDeAvisos {

    private static final Logger logger = LoggerFactory.getLogger(AgendadorDeAvisos.class);

    static final long ATRASO_INICIAL_EM_SEGUNDOS = 30;
    static final long INTERVALO_EM_MINUTOS = 10;

    private final AvisosPorPushService servico;
    private ScheduledExecutorService executor;

    public AgendadorDeAvisos(AvisosPorPushService servico) {
        this.servico = servico;
    }

    public synchronized void iniciar() {
        if (executor != null) {
            return;
        }

        executor = Executors.newSingleThreadScheduledExecutor(tarefa -> {
            Thread thread = new Thread(tarefa, "agendador-de-avisos");
            thread.setDaemon(true); // não impede o sistema de desligar
            return thread;
        });

        executor.scheduleWithFixedDelay(
                this::ciclo, ATRASO_INICIAL_EM_SEGUNDOS, INTERVALO_EM_MINUTOS * 60, TimeUnit.SECONDS
        );

        logger.info("Agendador de avisos ligado. A cada {} minutos.", INTERVALO_EM_MINUTOS);
    }

    public synchronized void parar() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    /** Um erro aqui NUNCA pode matar o agendador: o ScheduledExecutor para de agendar se uma execução lançar. */
    void ciclo() {
        try {
            servico.executar(Agora.agora());
        } catch (Throwable erro) {
            logger.error("Erro no ciclo do agendador de avisos. Erro={}", erro.getClass().getSimpleName());
        }
    }
}
