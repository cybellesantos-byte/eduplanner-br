package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.TarefaRequest;
import br.com.sistemaacademico.dto.ResumoTarefas;
import br.com.sistemaacademico.dto.TarefaResponse;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.model.Tarefa;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import br.com.sistemaacademico.repository.TarefaRepository;
import br.com.sistemaacademico.strategy.tarefa.TarefaOrdenacaoStrategy;
import br.com.sistemaacademico.strategy.tarefa.TarefaOrdenacaoStrategyFactory;
import br.com.sistemaacademico.validator.TarefaValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public class TarefaService {

    private static final Logger logger =
            LoggerFactory.getLogger(TarefaService.class);

    private static final int LIMITE_PROXIMAS_TAREFAS = 5;

    private final TarefaRepository tarefaRepository;
    private final DisciplinaRepository disciplinaRepository;

    public TarefaService(
            TarefaRepository tarefaRepository,
            DisciplinaRepository disciplinaRepository
    ) {
        this.tarefaRepository = tarefaRepository;
        this.disciplinaRepository = disciplinaRepository;
    }

    public TarefaResponse cadastrar(
            TarefaRequest request,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);
        TarefaValidator.validarCadastro(request);
        validarDisciplinaDoUsuario(
                request.getDisciplinaId(),
                usuarioId
        );

        Tarefa tarefa =
                criarTarefa(request, usuarioId);

        Tarefa tarefaSalva =
                tarefaRepository.salvar(tarefa);

        logger.info(
                "Tarefa cadastrada com sucesso. TarefaId={}, UsuarioId={}",
                tarefaSalva.getId(),
                usuarioId
        );

        return criarResponse(comSituacaoCalculada(tarefaSalva));
    }

    public List<TarefaResponse> listarPorUsuario(
            Long usuarioId
    ) {
        return listarPorUsuario(
                usuarioId,
                null
        );
    }

    public List<TarefaResponse> listarPorUsuario(
            Long usuarioId,
            String criterioOrdenacao
    ) {
        validarUsuarioId(usuarioId);

        List<Tarefa> tarefas =
                buscarTarefasAtualizadasDoUsuario(
                        usuarioId
                );

        TarefaOrdenacaoStrategy strategy =
                TarefaOrdenacaoStrategyFactory.obterStrategy(
                        criterioOrdenacao
                );

        logger.info(
                "Aplicando Strategy de ordenação de tarefas. UsuarioId={}, Criterio={}",
                usuarioId,
                criterioOrdenacao
        );

        return strategy.ordenar(tarefas)
                .stream()
                .map(this::criarResponse)
                .toList();
    }

    /**
     * Tudo o que o Dashboard, o Progresso e os Relatórios precisam saber sobre
     * as tarefas, calculado com UMA ÚNICA consulta ao banco. Antes, cada número
     * (próximas, pendentes, concluídas) relia todas as tarefas por conta própria.
     */
    public ResumoTarefas resumo(
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        List<Tarefa> tarefas =
                buscarTarefasAtualizadasDoUsuario(usuarioId);

        ResumoTarefas resumo =
                new ResumoTarefas(
                        selecionarProximas(tarefas),
                        contarPendentes(tarefas),
                        contarConcluidas(tarefas)
                );

        logger.info(
                "Resumo de tarefas calculado. UsuarioId={}, Pendentes={}, Concluidas={}",
                usuarioId,
                resumo.pendentes(),
                resumo.concluidas()
        );

        return resumo;
    }

    public List<TarefaResponse> proximasTarefas(
            Long usuarioId
    ) {
        return resumo(usuarioId).proximas();
    }

    public long tarefasPendentes(
            Long usuarioId
    ) {
        return resumo(usuarioId).pendentes();
    }

    public long tarefasConcluidas(
            Long usuarioId
    ) {
        return resumo(usuarioId).concluidas();
    }

    private List<TarefaResponse> selecionarProximas(
            List<Tarefa> tarefas
    ) {
        LocalDate hoje = Agora.hoje();

        return tarefas
                .stream()
                .filter(tarefa ->
                        tarefa.getStatus() != StatusTarefa.CONCLUIDA
                )
                .filter(tarefa ->
                        tarefa.getDataEntrega() != null
                )
                .filter(tarefa ->
                        !tarefa.getDataEntrega().isBefore(hoje)
                )
                .sorted(
                        Comparator.comparing(
                                Tarefa::getDataEntrega
                        )
                )
                .limit(LIMITE_PROXIMAS_TAREFAS)
                .map(this::criarResponse)
                .toList();
    }

    // "Pendente" é tudo o que ainda não foi concluído, e não só o status
    // PENDENTE: tarefas em andamento e atrasadas também estão por fazer.
    private long contarPendentes(
            List<Tarefa> tarefas
    ) {
        return tarefas
                .stream()
                .filter(tarefa ->
                        tarefa.getStatus() != StatusTarefa.CONCLUIDA
                )
                .count();
    }

    private long contarConcluidas(
            List<Tarefa> tarefas
    ) {
        return tarefas
                .stream()
                .filter(tarefa ->
                        tarefa.getStatus() == StatusTarefa.CONCLUIDA
                )
                .count();
    }
    public List<TarefaResponse> listarPorDisciplina(
            Long disciplinaId,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        validarId(
                disciplinaId,
                "ID da disciplina é obrigatório."
        );

        validarDisciplinaDoUsuario(
                disciplinaId,
                usuarioId
        );

        return tarefaRepository
                .listarPorDisciplinaId(disciplinaId)
                .stream()
                .filter(tarefa ->
                        tarefa.getUsuarioId()
                                .equals(usuarioId)
                )
                .map(this::comSituacaoCalculada)
                .map(this::criarResponse)
                .toList();
    }

    public TarefaResponse buscarPorId(
            Long id,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        Tarefa tarefa =
                buscarTarefaDoUsuario(
                        id,
                        usuarioId
                );

        tarefa =
                comSituacaoCalculada(
                        tarefa
                );

        return criarResponse(tarefa);
    }

    public TarefaResponse atualizar(
            Long id,
            TarefaRequest request,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);
        TarefaValidator.validarAtualizacao(request);

        validarDisciplinaDoUsuario(
                request.getDisciplinaId(),
                usuarioId
        );

        Tarefa tarefa =
                buscarTarefaDoUsuario(
                        id,
                        usuarioId
                );

        tarefa.setTitulo(
                request.getTitulo().trim()
        );

        tarefa.setDescricao(
                tratarDescricao(
                        request.getDescricao()
                )
        );

        tarefa.setDataEntrega(
                request.getDataEntrega()
        );

        tarefa.setPrioridade(
                obterPrioridade(
                        request.getPrioridade()
                )
        );

        tarefa.setStatus(
                obterStatus(
                        request.getStatus()
                )
        );

        tarefa.setDisciplinaId(
                request.getDisciplinaId()
        );

        tarefa.setDataAtualizacao(
                Agora.agora()
        );

        tarefaRepository.atualizar(tarefa);

        logger.info(
                "Tarefa atualizada com sucesso. TarefaId={}, UsuarioId={}",
                id,
                usuarioId
        );

        return criarResponse(comSituacaoCalculada(tarefa));
    }

    /**
     * Troca só o status da tarefa (concluir, reabrir, marcar em andamento).
     * ATRASADA não pode ser escolhida: ela é calculada pela data de entrega.
     */
    public TarefaResponse alterarStatus(
            Long id,
            String status,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        if (status == null || status.isBlank()) {
            throw new ValidationException("Escolha um status.");
        }

        StatusTarefa novo;
        try {
            novo = StatusTarefa.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException erro) {
            throw new ValidationException("Status inválido.");
        }

        if (novo == StatusTarefa.ATRASADA) {
            throw new ValidationException(
                    "Atrasada não pode ser escolhida: ela é calculada pela data de entrega."
            );
        }

        Tarefa tarefa =
                buscarTarefaDoUsuario(
                        id,
                        usuarioId
                );

        tarefa.setStatus(novo);

        tarefa.setDataAtualizacao(
                Agora.agora()
        );

        tarefaRepository.atualizar(tarefa);

        logger.info(
                "Status da tarefa alterado. TarefaId={}, UsuarioId={}, Status={}",
                id,
                usuarioId,
                novo
        );

        return criarResponse(comSituacaoCalculada(tarefa));
    }

    public void excluir(
            Long id,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        Tarefa tarefa =
                buscarTarefaDoUsuario(
                        id,
                        usuarioId
                );

        tarefaRepository.excluir(
                tarefa.getId()
        );

        logger.info(
                "Tarefa excluída com sucesso. TarefaId={}, UsuarioId={}",
                id,
                usuarioId
        );
    }

    private List<Tarefa> buscarTarefasAtualizadasDoUsuario(
            Long usuarioId
    ) {
        return tarefaRepository
                .listarPorUsuarioId(usuarioId)
                .stream()
                .map(this::comSituacaoCalculada)
                .toList();
    }

    private Tarefa criarTarefa(
            TarefaRequest request,
            Long usuarioId
    ) {
        LocalDateTime agora =
                Agora.agora();

        return new Tarefa(
                null,
                request.getTitulo().trim(),
                tratarDescricao(
                        request.getDescricao()
                ),
                request.getDataEntrega(),
                obterPrioridade(
                        request.getPrioridade()
                ),
                obterStatus(
                        request.getStatus()
                ),
                usuarioId,
                request.getDisciplinaId(),
                agora,
                agora
        );
    }

    private Tarefa buscarTarefaDoUsuario(
            Long id,
            Long usuarioId
    ) {
        validarId(
                id,
                "ID da tarefa é obrigatório."
        );

        Tarefa tarefa =
                tarefaRepository.buscarPorId(id)
                        .orElseThrow(() ->
                                new NotFoundException("Tarefa não encontrada.")
                        );

        if (!tarefa.getUsuarioId().equals(usuarioId)) {
            logger.warn(
                    "Tentativa de acesso a tarefa de outro usuário. TarefaId={}, UsuarioId={}",
                    id,
                    usuarioId
            );

            throw new NotFoundException("Tarefa não encontrada.");
        }

        return tarefa;
    }

    private void validarDisciplinaDoUsuario(
            Long disciplinaId,
            Long usuarioId
    ) {
        if (disciplinaId == null) {
            return;
        }

        Disciplina disciplina =
                disciplinaRepository.buscarPorId(disciplinaId)
                        .orElseThrow(() ->
                                new ValidationException(
                                        "Disciplina informada não encontrada."
                                )
                        );

        if (!disciplina.getUsuarioId().equals(usuarioId)) {
            logger.warn(
                    "Tentativa de vincular tarefa a disciplina de outro usuário. DisciplinaId={}, UsuarioId={}",
                    disciplinaId,
                    usuarioId
            );

            throw new ValidationException("Disciplina informada não encontrada.");
        }
    }

    /**
     * "Atrasada" é uma situação calculada na hora, e não um dado gravado:
     * uma tarefa não concluída cuja data de entrega já passou é exibida como
     * ATRASADA. Se a data for corrigida para o futuro, ela volta a ser
     * pendente sozinha. Nada é escrito no banco numa simples leitura.
     */
    private Tarefa comSituacaoCalculada(
            Tarefa tarefa
    ) {
        if (tarefa.getStatus() != StatusTarefa.CONCLUIDA
                && tarefa.getDataEntrega() != null
                && tarefa.getDataEntrega().isBefore(Agora.hoje())) {

            tarefa.setStatus(
                    StatusTarefa.ATRASADA
            );
        }

        return tarefa;
    }
    private TarefaResponse criarResponse(
            Tarefa tarefa
    ) {
        return new TarefaResponse(
                tarefa.getId(),
                tarefa.getTitulo(),
                tarefa.getDescricao(),
                tarefa.getDataEntrega(),
                tarefa.getPrioridade(),
                tarefa.getStatus(),
                tarefa.getDisciplinaId()
        );
    }

    private PrioridadeTarefa obterPrioridade(
            String prioridade
    ) {
        return PrioridadeTarefa.valueOf(
                prioridade.trim().toUpperCase()
        );
    }

    private StatusTarefa obterStatus(
            String status
    ) {
        if (status == null || status.isBlank()) {
            return StatusTarefa.PENDENTE;
        }

        StatusTarefa informado = StatusTarefa.valueOf(
                status.trim().toUpperCase()
        );

        // ATRASADA é calculada pela data de entrega; quem manda "atrasada" na
        // entrada (por exemplo, devolvendo o que leu da API) grava pendente.
        return informado == StatusTarefa.ATRASADA
                ? StatusTarefa.PENDENTE
                : informado;
    }

    private String tratarDescricao(
            String descricao
    ) {
        if (descricao == null
                || descricao.isBlank()) {
            return null;
        }

        return descricao.trim();
    }

    private void validarUsuarioId(
            Long usuarioId
    ) {
        validarId(
                usuarioId,
                "Usuário autenticado é obrigatório."
        );
    }

    private void validarId(
            Long id,
            String mensagemErro
    ) {
        if (id == null || id <= 0) {
            throw new ValidationException(
                    mensagemErro
            );
        }
    }
}