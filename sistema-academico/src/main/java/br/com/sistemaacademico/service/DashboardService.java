package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.DashboardAtividadesResponse;
import br.com.sistemaacademico.dto.ResumoTarefas;
import br.com.sistemaacademico.exception.ValidationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class DashboardService {

    private static final Logger logger =
            LoggerFactory.getLogger(DashboardService.class);

    private final TarefaService tarefaService;
    private final EventoService eventoService;
    private final AnotacaoService anotacaoService;

    public DashboardService(
            TarefaService tarefaService,
            EventoService eventoService,
            AnotacaoService anotacaoService
    ) {
        this.tarefaService = tarefaService;
        this.eventoService = eventoService;
        this.anotacaoService = anotacaoService;
    }

    public DashboardAtividadesResponse obterResumo(
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        // Uma única leitura das tarefas alimenta "próximas", "pendentes" e
        // "concluídas" (antes eram três leituras idênticas).
        ResumoTarefas tarefas =
                tarefaService.resumo(usuarioId);

        DashboardAtividadesResponse resumo =
                new DashboardAtividadesResponse(
                        tarefas.proximas(),
                        eventoService.eventosDaSemana(
                                usuarioId
                        ),
                        anotacaoService.ultimasAnotacoes(
                                usuarioId
                        ),
                        tarefas.pendentes(),
                        tarefas.concluidas()
                );
        logger.info(
                "Resumo de atividades gerado para o Dashboard. "
                        + "UsuarioId={}, ProximasTarefas={}, "
                        + "EventosDaSemana={}, UltimasAnotacoes={}, "
                        + "TarefasPendentes={}, TarefasConcluidas={}",
                usuarioId,
                resumo.getProximasTarefas().size(),
                resumo.getEventosDaSemana().size(),
                resumo.getUltimasAnotacoes().size(),
                resumo.getTarefasPendentes(),
                resumo.getTarefasConcluidas()
        );

        return resumo;
    }

    private void validarUsuarioId(
            Long usuarioId
    ) {
        if (usuarioId == null || usuarioId <= 0) {
            throw new ValidationException(
                    "Usuário autenticado é obrigatório."
            );
        }
    }
}