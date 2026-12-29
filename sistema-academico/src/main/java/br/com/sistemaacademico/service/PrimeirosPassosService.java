package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.PrimeirosPassos;
import br.com.sistemaacademico.repository.AtividadePlanejadaRepository;

/** Descobre quais dos primeiros passos a pessoa já deu. Só leitura. */
public class PrimeirosPassosService {

    private final DisciplinaService disciplinaService;
    private final TarefaService tarefaService;
    private final AtividadePlanejadaRepository atividades;

    public PrimeirosPassosService(DisciplinaService disciplinaService, TarefaService tarefaService,
                                  AtividadePlanejadaRepository atividades) {
        this.disciplinaService = disciplinaService;
        this.tarefaService = tarefaService;
        this.atividades = atividades;
    }

    public PrimeirosPassos de(Long usuarioId) {
        return new PrimeirosPassos(
                !disciplinaService.listarPorUsuario(usuarioId).isEmpty(),
                !tarefaService.listarPorUsuario(usuarioId).isEmpty(),
                atividades.existeAlguma(usuarioId));
    }
}
