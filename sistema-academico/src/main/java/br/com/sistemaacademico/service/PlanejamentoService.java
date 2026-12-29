package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.config.Transacao;
import br.com.sistemaacademico.dto.AtividadePlanejadaRequest;
import br.com.sistemaacademico.dto.AtividadePlanejadaResponse;
import br.com.sistemaacademico.dto.DiaPlanejado;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EtapaMarcada;
import br.com.sistemaacademico.dto.EtapaResponse;
import br.com.sistemaacademico.dto.EventoResponse;
import br.com.sistemaacademico.dto.PrazoDeTarefa;
import br.com.sistemaacademico.dto.ResultadoDaCopia;
import br.com.sistemaacademico.dto.SemanaPlanejada;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.model.EtapaAtividade;
import br.com.sistemaacademico.model.Evento;
import br.com.sistemaacademico.model.Tarefa;
import br.com.sistemaacademico.repository.AtividadePlanejadaRepository;
import br.com.sistemaacademico.repository.EtapaAtividadeRepository;
import br.com.sistemaacademico.repository.EventoRepository;
import br.com.sistemaacademico.repository.SessaoEstudoRepository;
import br.com.sistemaacademico.repository.TarefaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * O planejamento semanal: o que a pessoa pretende fazer em cada dia.
 *
 * Uma atividade planejada é diferente de uma tarefa: a tarefa tem prazo de entrega; a atividade
 * diz QUANDO trabalhar. Marcar uma atividade como feita não conclui nenhuma tarefa.
 *
 * Toda operação leva o usuarioId e o repositório confere o dono: o que não é da pessoa é "não encontrado".
 */
public class PlanejamentoService {

    private static final Logger logger = LoggerFactory.getLogger(PlanejamentoService.class);

    public static final int TAMANHO_MAXIMO_DO_TITULO = 120;
    public static final int DURACAO_MAXIMA_EM_MINUTOS = 1440;
    public static final int MAXIMO_DE_ETAPAS = 20;

    private final AtividadePlanejadaRepository repositorio;
    private final EtapaAtividadeRepository etapas;
    private final SessaoEstudoRepository sessoes;
    private final TarefaRepository tarefaRepository;
    private final DisciplinaService disciplinaService;
    private final EventoRepository eventoRepository;

    public PlanejamentoService(
            AtividadePlanejadaRepository repositorio,
            EtapaAtividadeRepository etapas,
            SessaoEstudoRepository sessoes,
            TarefaRepository tarefaRepository,
            DisciplinaService disciplinaService,
            EventoRepository eventoRepository
    ) {
        this.repositorio = repositorio;
        this.etapas = etapas;
        this.sessoes = sessoes;
        this.tarefaRepository = tarefaRepository;
        this.disciplinaService = disciplinaService;
        this.eventoRepository = eventoRepository;
    }

    /** Qualquer dia vira a segunda-feira da semana dele. */
    public static LocalDate segundaDaSemana(LocalDate dia) {
        return dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // ------------------------------------------------------------------- ler

    /** A semana (segunda a domingo) que contém {@code qualquerDiaDaSemana}, com tudo já agrupado e somado. */
    public SemanaPlanejada semana(Long usuarioId, LocalDate qualquerDiaDaSemana) {
        validarUsuario(usuarioId);

        LocalDate inicio = segundaDaSemana(qualquerDiaDaSemana);
        LocalDate hoje = Agora.hoje();

        Map<Long, DisciplinaResponse> disciplinas = disciplinasPorId(usuarioId);

        Map<LocalDate, List<AtividadePlanejadaResponse>> porDia = new LinkedHashMap<>();
        for (int i = 0; i < 7; i++) {
            porDia.put(inicio.plusDays(i), new ArrayList<>());
        }

        List<AtividadePlanejada> atividadesDaSemana = repositorio.listarPorPeriodo(usuarioId, inicio, inicio.plusDays(6));
        Map<Long, List<EtapaResponse>> etapasPorAtividade = etapasDe(usuarioId, atividadesDaSemana);
        Map<Long, Long> estudado = estudadoDe(usuarioId, atividadesDaSemana);

        Map<Long, Tarefa> tarefas = tarefasDaPessoa(usuarioId);

        for (AtividadePlanejada atividade : atividadesDaSemana) {
            porDia.get(atividade.getDia()).add(responder(atividade, disciplinas, etapasPorAtividade, estudado, tarefas));
        }

        // Os prazos de entrega das tarefas pendentes aparecem no dia em que vencem.
        Map<LocalDate, List<PrazoDeTarefa>> prazos = prazosDaSemana(usuarioId, tarefas, disciplinas, inicio, hoje);

        // Os eventos da Agenda (provas, seminários...) aparecem no dia deles, com a hora.
        Map<LocalDate, List<EventoResponse>> eventos = eventosPorDia(usuarioId);

        List<DiaPlanejado> dias = porDia.entrySet().stream()
                .map(e -> new DiaPlanejado(
                        e.getKey(),
                        e.getKey().equals(hoje),
                        e.getValue(),
                        prazos.getOrDefault(e.getKey(), List.of()),
                        eventos.getOrDefault(e.getKey(), List.of())))
                .toList();

        return new SemanaPlanejada(
                inicio,
                !hoje.isBefore(inicio) && !hoje.isAfter(inicio.plusDays(6)),
                dias,
                tempoPorDisciplina(dias)
        );
    }

    public AtividadePlanejadaResponse buscarPorId(Long id, Long usuarioId) {
        validarUsuario(usuarioId);

        return responderComEtapas(obterDaPessoa(id, usuarioId), usuarioId);
    }

    // ------------------------------------------------------------- escrever

    public AtividadePlanejadaResponse cadastrar(Long usuarioId, AtividadePlanejadaRequest pedido) {
        validarUsuario(usuarioId);

        AtividadePlanejada atividade = new AtividadePlanejada();
        atividade.setUsuarioId(usuarioId);
        preencher(atividade, pedido, usuarioId, true);

        // "Planejar" uma tarefa: a atividade nasce ligada a ela (e herda a disciplina, se nenhuma foi escolhida).
        Tarefa tarefa = vincularATarefa(atividade, pedido, usuarioId);

        AtividadePlanejada salva = repositorio.salvar(atividade);

        logger.info("Atividade planejada criada. AtividadeId={}, UsuarioId={}, TarefaId={}",
                salva.getId(), usuarioId, salva.getTarefaId());

        Map<Long, Tarefa> daTarefa = tarefa == null ? Map.of() : Map.of(tarefa.getId(), tarefa);

        return responder(salva, disciplinasPorId(usuarioId), java.util.Collections.emptyMap(),
                java.util.Collections.emptyMap(), daTarefa);
    }

    /** Também serve para MOVER a atividade de dia: é só trocar o dia. */
    public AtividadePlanejadaResponse atualizar(Long id, Long usuarioId, AtividadePlanejadaRequest pedido) {
        validarUsuario(usuarioId);

        AtividadePlanejada atividade = obterDaPessoa(id, usuarioId);

        // Uma atividade que já está num dia passado pode ser editada; o que não vale é MOVER para o passado.
        boolean mudouDeDia = pedido.getDia() != null && !pedido.getDia().equals(atividade.getDia());
        preencher(atividade, pedido, usuarioId, mudouDeDia);

        if (!repositorio.atualizar(atividade)) {
            throw new NotFoundException("Atividade não encontrada.");
        }

        logger.info("Atividade planejada atualizada. AtividadeId={}, UsuarioId={}", id, usuarioId);

        return responderComEtapas(atividade, usuarioId);
    }

    /** Atalhos da janela "Mover para outro dia": hoje, amanhã e a próxima segunda-feira. Desconhecido dá nulo. */
    public static LocalDate diaDoAtalho(String atalho) {
        LocalDate hoje = Agora.hoje();

        if (atalho == null) {
            return null;
        }

        return switch (atalho) {
            case "hoje" -> hoje;
            case "amanha" -> hoje.plusDays(1);
            case "segunda" -> hoje.with(java.time.temporal.TemporalAdjusters.next(java.time.DayOfWeek.MONDAY));
            default -> null;
        };
    }

    /**
     * Passa a atividade (que a pessoa não fez, por exemplo) para outro dia, sem mexer em mais nada.
     * Não dá para mandar para um dia que já passou.
     */
    public AtividadePlanejadaResponse moverParaODia(Long id, Long usuarioId, LocalDate novoDia) {
        validarUsuario(usuarioId);

        if (novoDia == null) {
            throw new ValidationException("Informe o dia para onde mover a atividade.");
        }

        AtividadePlanejada atividade = obterDaPessoa(id, usuarioId);

        if (!novoDia.equals(atividade.getDia())) {
            if (novoDia.isBefore(Agora.hoje())) {
                throw new ValidationException("Esse dia já passou. Escolha hoje ou um dia futuro.");
            }

            atividade.setDia(novoDia);

            if (!repositorio.atualizar(atividade)) {
                throw new NotFoundException("Atividade não encontrada.");
            }

            logger.info("Atividade planejada movida de dia. AtividadeId={}, UsuarioId={}", id, usuarioId);
        }

        return responderComEtapas(atividade, usuarioId);
    }

    public void excluir(Long id, Long usuarioId) {
        validarUsuario(usuarioId);

        if (!repositorio.excluir(id, usuarioId)) {
            throw new NotFoundException("Atividade não encontrada.");
        }

        logger.info("Atividade planejada excluída. AtividadeId={}, UsuarioId={}", id, usuarioId);
    }

    /** Marca ou desmarca como feita. NÃO mexe em nenhuma tarefa. Devolve a atividade já atualizada. */
    public AtividadePlanejadaResponse marcarConcluida(Long id, Long usuarioId, boolean concluida) {
        validarUsuario(usuarioId);

        if (!repositorio.marcarConcluida(id, usuarioId, concluida)) {
            throw new NotFoundException("Atividade não encontrada.");
        }

        return responderComEtapas(obterDaPessoa(id, usuarioId), usuarioId);
    }

    // ---------------------------------------------------------------- etapas

    /** Acrescenta uma etapa ao fim da lista da atividade. */
    public EtapaResponse adicionarEtapa(Long atividadeId, Long usuarioId, String titulo) {
        validarUsuario(usuarioId);

        obterDaPessoa(atividadeId, usuarioId);

        String limpo = titulo == null ? "" : titulo.trim();

        if (limpo.isEmpty()) {
            throw new ValidationException("Informe o nome da etapa.");
        }

        if (limpo.length() > TAMANHO_MAXIMO_DO_TITULO) {
            throw new ValidationException("A etapa pode ter no máximo " + TAMANHO_MAXIMO_DO_TITULO + " caracteres.");
        }

        if (etapas.contarDaAtividade(atividadeId, usuarioId) >= MAXIMO_DE_ETAPAS) {
            throw new ValidationException("Cada atividade pode ter no máximo " + MAXIMO_DE_ETAPAS + " etapas.");
        }

        EtapaAtividade nova = new EtapaAtividade();
        nova.setUsuarioId(usuarioId);
        nova.setAtividadeId(atividadeId);
        nova.setTitulo(limpo);

        EtapaAtividade salva = etapas.salvar(nova);

        logger.info("Etapa criada. EtapaId={}, AtividadeId={}, UsuarioId={}", salva.getId(), atividadeId, usuarioId);

        return new EtapaResponse(salva.getId(), salva.getTitulo(), false);
    }

    /** Marca ou desmarca uma etapa. NÃO mexe na atividade: ela só mostra "2 de 3 etapas". */
    public EtapaMarcada marcarEtapa(Long etapaId, Long usuarioId, boolean concluida) {
        validarUsuario(usuarioId);

        if (!etapas.marcarConcluida(etapaId, usuarioId, concluida)) {
            throw new NotFoundException("Etapa não encontrada.");
        }

        EtapaAtividade etapa = etapas.buscarPorId(etapaId, usuarioId)
                .orElseThrow(() -> new NotFoundException("Etapa não encontrada."));

        List<EtapaAtividade> daAtividade =
                etapas.listarPorAtividades(usuarioId, List.of(etapa.getAtividadeId()));

        return new EtapaMarcada(
                etapa.getAtividadeId(),
                etapa.isConcluida(),
                (int) daAtividade.stream().filter(EtapaAtividade::isConcluida).count(),
                daAtividade.size()
        );
    }

    /** Exclui a etapa e devolve o id da atividade dela (a tela volta para a atividade certa). */
    public Long excluirEtapa(Long etapaId, Long usuarioId) {
        validarUsuario(usuarioId);

        EtapaAtividade etapa = etapas.buscarPorId(etapaId, usuarioId)
                .orElseThrow(() -> new NotFoundException("Etapa não encontrada."));

        if (!etapas.excluir(etapaId, usuarioId)) {
            throw new NotFoundException("Etapa não encontrada.");
        }

        logger.info("Etapa excluída. EtapaId={}, UsuarioId={}", etapaId, usuarioId);

        return etapa.getAtividadeId();
    }

    // ------------------------------------------------------- ordem do dia

    /**
     * Sobe ou desce uma atividade na lista do dia. Só as atividades SEM horário se movem (as com horário
     * ficam sempre na ordem do relógio). Na ponta da lista não há para onde ir: nada acontece.
     * Devolve o dia da atividade.
     */
    public LocalDate mover(Long id, Long usuarioId, boolean subir) {
        validarUsuario(usuarioId);

        AtividadePlanejada atividade = obterDaPessoa(id, usuarioId);

        if (atividade.getHoraInicio() != null) {
            throw new ValidationException("Só atividades sem horário podem mudar de lugar. As com horário seguem o relógio.");
        }

        List<Long> ids = repositorio.listarPorPeriodo(usuarioId, atividade.getDia(), atividade.getDia()).stream()
                .filter(a -> a.getHoraInicio() == null)
                .map(AtividadePlanejada::getId)
                .collect(Collectors.toCollection(ArrayList::new));

        int posicao = ids.indexOf(id);
        int vizinha = subir ? posicao - 1 : posicao + 1;

        if (posicao >= 0 && vizinha >= 0 && vizinha < ids.size()) {
            ids.set(posicao, ids.get(vizinha));
            ids.set(vizinha, id);

            repositorio.definirOrdem(usuarioId, ids);
        }

        return atividade.getDia();
    }

    // ------------------------------------------------ copiar semana anterior

    /**
     * Repete a semana anterior na semana de {@code qualquerDiaDaSemanaDeDestino}: mesma disciplina, horário,
     * duração e etapas (todas desmarcadas), no mesmo dia da semana. Nada vem marcado como feito.
     * Dia que já passou é pulado (o sistema não aceita atividade no passado) e o que já existe igual não
     * é repetido, então apertar o botão duas vezes não duplica nada.
     */
    public ResultadoDaCopia copiarSemanaAnterior(Long usuarioId, LocalDate qualquerDiaDaSemanaDeDestino) {
        validarUsuario(usuarioId);

        // Atividades e etapas são copiadas juntas: se algo falhar no meio, a semana fica como estava.
        return Transacao.executar(() -> copiar(usuarioId, qualquerDiaDaSemanaDeDestino));
    }

    private ResultadoDaCopia copiar(Long usuarioId, LocalDate qualquerDiaDaSemanaDeDestino) {
        LocalDate destino = segundaDaSemana(qualquerDiaDaSemanaDeDestino);
        LocalDate origem = destino.minusWeeks(1);
        LocalDate hoje = Agora.hoje();

        List<AtividadePlanejada> daOrigem = repositorio.listarPorPeriodo(usuarioId, origem, origem.plusDays(6));

        if (daOrigem.isEmpty()) {
            return new ResultadoDaCopia(true, 0, 0, 0);
        }

        Set<String> jaNoDestino = new HashSet<>();
        for (AtividadePlanejada existente : repositorio.listarPorPeriodo(usuarioId, destino, destino.plusDays(6))) {
            jaNoDestino.add(chaveDeCopia(existente.getDia(), existente));
        }

        Map<Long, List<EtapaResponse>> etapasDaOrigem = etapasDe(usuarioId, daOrigem);

        int copiadas = 0;
        int puladas = 0;
        int repetidas = 0;

        for (AtividadePlanejada antiga : daOrigem) {
            LocalDate novoDia = antiga.getDia().plusWeeks(1);

            if (novoDia.isBefore(hoje)) {
                puladas++;
                continue;
            }

            if (!jaNoDestino.add(chaveDeCopia(novoDia, antiga))) {
                repetidas++;
                continue;
            }

            AtividadePlanejada nova = new AtividadePlanejada();
            nova.setUsuarioId(usuarioId);
            nova.setDisciplinaId(antiga.getDisciplinaId());
            nova.setDia(novoDia);
            nova.setTitulo(antiga.getTitulo());
            nova.setHoraInicio(antiga.getHoraInicio());
            nova.setDuracaoMin(antiga.getDuracaoMin());

            AtividadePlanejada salva = repositorio.salvar(nova);

            for (EtapaResponse etapa : etapasDaOrigem.getOrDefault(antiga.getId(), List.of())) {
                EtapaAtividade copia = new EtapaAtividade();
                copia.setUsuarioId(usuarioId);
                copia.setAtividadeId(salva.getId());
                copia.setTitulo(etapa.titulo());
                etapas.salvar(copia);
            }

            copiadas++;
        }

        logger.info("Semana copiada. UsuarioId={}, Copiadas={}, Puladas={}, Repetidas={}",
                usuarioId, copiadas, puladas, repetidas);

        return new ResultadoDaCopia(false, copiadas, puladas, repetidas);
    }

    private static String chaveDeCopia(LocalDate dia, AtividadePlanejada a) {
        return dia + "|" + a.getTitulo().trim().toLowerCase() + "|" + a.getDisciplinaId() + "|" + a.getHoraInicio();
    }

    /** Para cada tarefa, o próximo dia com atividade pendente planejada (a tela de Tarefas mostra "Planejada para..."). */
    public Map<Long, LocalDate> planejadasPorTarefa(Long usuarioId, Collection<Long> tarefaIds) {
        validarUsuario(usuarioId);

        return repositorio.proximoDiaPorTarefa(usuarioId, tarefaIds);
    }

    // -------------------------------------------------------------- interno

    private Map<Long, Tarefa> tarefasDaPessoa(Long usuarioId) {
        return tarefaRepository.listarPorUsuarioId(usuarioId).stream()
                .collect(Collectors.toMap(Tarefa::getId, t -> t, (a, b) -> a, LinkedHashMap::new));
    }

    /** Liga a atividade à tarefa pedida (que tem de ser da pessoa e estar pendente). Sem tarefa pedida, nada muda. */
    private Tarefa vincularATarefa(AtividadePlanejada atividade, AtividadePlanejadaRequest pedido, Long usuarioId) {
        Long tarefaId = pedido.getTarefaId();

        if (tarefaId == null) {
            return null;
        }

        // Tarefa de outra pessoa é tratada como inexistente.
        Tarefa tarefa = tarefaRepository.buscarPorId(tarefaId)
                .filter(t -> usuarioId.equals(t.getUsuarioId()))
                .orElseThrow(() -> new ValidationException("Tarefa inválida."));

        if (tarefa.getStatus() == StatusTarefa.CONCLUIDA) {
            throw new ValidationException("Essa tarefa já está concluída.");
        }

        atividade.setTarefaId(tarefa.getId());

        if (atividade.getDisciplinaId() == null) {
            atividade.setDisciplinaId(tarefa.getDisciplinaId());
        }

        return tarefa;
    }

    /** As tarefas pendentes que vencem na semana, agrupadas pelo dia do prazo (alta prioridade primeiro). */
    private Map<LocalDate, List<PrazoDeTarefa>> prazosDaSemana(
            Long usuarioId,
            Map<Long, Tarefa> tarefas,
            Map<Long, DisciplinaResponse> disciplinas,
            LocalDate inicio,
            LocalDate hoje
    ) {
        LocalDate fim = inicio.plusDays(6);

        List<Tarefa> pendentes = tarefas.values().stream()
                .filter(t -> t.getStatus() != StatusTarefa.CONCLUIDA)
                .filter(t -> t.getDataEntrega() != null
                        && !t.getDataEntrega().isBefore(inicio)
                        && !t.getDataEntrega().isAfter(fim))
                .sorted(Comparator.comparingInt(PlanejamentoService::ordemDaPrioridade)
                        .thenComparing(Tarefa::getTitulo, String.CASE_INSENSITIVE_ORDER))
                .toList();

        if (pendentes.isEmpty()) {
            return Map.of();
        }

        Map<Long, LocalDate> planejadas = repositorio.proximoDiaPorTarefa(
                usuarioId, pendentes.stream().map(Tarefa::getId).toList());

        Map<LocalDate, List<PrazoDeTarefa>> porDia = new HashMap<>();

        for (Tarefa t : pendentes) {
            DisciplinaResponse disciplina = t.getDisciplinaId() == null ? null : disciplinas.get(t.getDisciplinaId());

            porDia.computeIfAbsent(t.getDataEntrega(), dia -> new ArrayList<>()).add(new PrazoDeTarefa(
                    t.getId(),
                    t.getTitulo(),
                    t.getPrioridade() == null ? null : t.getPrioridade().name(),
                    disciplina == null ? null : disciplina.getId(),
                    disciplina == null ? null : disciplina.getNome(),
                    t.getDataEntrega().isBefore(hoje),
                    planejadas.get(t.getId())));
        }

        return porDia;
    }

    /**
     * Os eventos da pessoa agrupados pelo dia, em ordem de hora. Quem monta a semana só consulta os
     * sete dias dela, então um evento de outra semana nunca aparece.
     */
    private Map<LocalDate, List<EventoResponse>> eventosPorDia(Long usuarioId) {
        return eventoRepository.listarPorUsuario(usuarioId).stream()
                .filter(e -> e.getDataEvento() != null)
                .sorted(Comparator.comparing(Evento::getDataEvento))
                .collect(Collectors.groupingBy(
                        e -> e.getDataEvento().toLocalDate(),
                        Collectors.mapping(EventoResponse::fromEntity, Collectors.toList())));
    }

    private static int ordemDaPrioridade(Tarefa t) {
        if (t.getPrioridade() == PrioridadeTarefa.ALTA) {
            return 0;
        }

        return t.getPrioridade() == PrioridadeTarefa.BAIXA ? 2 : 1;
    }

    /** "entrega 20/11", "tarefa concluída" ou nulo (atividade sem tarefa). */
    private static String prazoDaTarefa(AtividadePlanejada a, Map<Long, Tarefa> tarefas) {
        Tarefa tarefa = a.getTarefaId() == null ? null : tarefas.get(a.getTarefaId());

        if (tarefa == null) {
            return null;
        }

        if (tarefa.getStatus() == StatusTarefa.CONCLUIDA) {
            return "tarefa concluída";
        }

        return tarefa.getDataEntrega() == null
                ? null
                : String.format("entrega %02d/%02d", tarefa.getDataEntrega().getDayOfMonth(),
                        tarefa.getDataEntrega().getMonthValue());
    }

    private void preencher(AtividadePlanejada atividade, AtividadePlanejadaRequest pedido, Long usuarioId,
                           boolean diaNaoPodeSerPassado) {
        String titulo = pedido.getTitulo() == null ? "" : pedido.getTitulo().trim();

        if (titulo.isEmpty()) {
            throw new ValidationException("Informe o título da atividade.");
        }

        if (titulo.length() > TAMANHO_MAXIMO_DO_TITULO) {
            throw new ValidationException("O título pode ter no máximo " + TAMANHO_MAXIMO_DO_TITULO + " caracteres.");
        }

        if (pedido.getDia() == null) {
            throw new ValidationException("Informe o dia da atividade.");
        }

        if (diaNaoPodeSerPassado && pedido.getDia().isBefore(Agora.hoje())) {
            throw new ValidationException("Esse dia já passou. Escolha hoje ou um dia futuro.");
        }

        Integer duracao = pedido.getDuracaoMin();
        if (duracao != null && (duracao < 1 || duracao > DURACAO_MAXIMA_EM_MINUTOS)) {
            throw new ValidationException("A duração deve ser de 1 a " + DURACAO_MAXIMA_EM_MINUTOS + " minutos.");
        }

        Long disciplinaId = pedido.getDisciplinaId();
        if (disciplinaId != null && !disciplinasPorId(usuarioId).containsKey(disciplinaId)) {
            // Disciplina que não é desta pessoa é tratada como inexistente.
            throw new ValidationException("Disciplina inválida.");
        }

        atividade.setTitulo(titulo);
        atividade.setDia(pedido.getDia());
        atividade.setDisciplinaId(disciplinaId);
        atividade.setHoraInicio(pedido.getHoraInicio());
        atividade.setDuracaoMin(duracao);
    }

    private AtividadePlanejada obterDaPessoa(Long id, Long usuarioId) {
        return repositorio.buscarPorId(id, usuarioId)
                .orElseThrow(() -> new NotFoundException("Atividade não encontrada."));
    }

    private Map<Long, DisciplinaResponse> disciplinasPorId(Long usuarioId) {
        return disciplinaService.listarPorUsuario(usuarioId).stream()
                .collect(Collectors.toMap(DisciplinaResponse::getId, d -> d, (a, b) -> a, LinkedHashMap::new));
    }

    /** As etapas das atividades dadas, já agrupadas por atividade (uma consulta só para a lista toda). */
    private Map<Long, List<EtapaResponse>> etapasDe(Long usuarioId, List<AtividadePlanejada> atividades) {
        List<Long> ids = atividades.stream().map(AtividadePlanejada::getId).toList();

        return etapas.listarPorAtividades(usuarioId, ids).stream()
                .collect(Collectors.groupingBy(
                        EtapaAtividade::getAtividadeId,
                        LinkedHashMap::new,
                        Collectors.mapping(e -> new EtapaResponse(e.getId(), e.getTitulo(), e.isConcluida()),
                                Collectors.toList())));
    }

    /** Quanto já foi estudado (em segundos) em cada atividade, pelas sessões do cronômetro ligadas a elas. */
    private Map<Long, Long> estudadoDe(Long usuarioId, List<AtividadePlanejada> atividades) {
        return sessoes.somarEstudadoPorAtividade(usuarioId, atividades.stream().map(AtividadePlanejada::getId).toList());
    }

    private AtividadePlanejadaResponse responderComEtapas(AtividadePlanejada a, Long usuarioId) {
        Map<Long, Tarefa> daTarefa = a.getTarefaId() == null
                ? Map.of()
                : tarefaRepository.buscarPorId(a.getTarefaId())
                        .filter(t -> usuarioId.equals(t.getUsuarioId()))
                        .map(t -> Map.of(t.getId(), t))
                        .orElse(Map.of());

        return responder(a, disciplinasPorId(usuarioId), etapasDe(usuarioId, List.of(a)),
                estudadoDe(usuarioId, List.of(a)), daTarefa);
    }

    private static AtividadePlanejadaResponse responder(
            AtividadePlanejada a,
            Map<Long, DisciplinaResponse> disciplinas,
            Map<Long, List<EtapaResponse>> etapasPorAtividade,
            Map<Long, Long> estudadoPorAtividade,
            Map<Long, Tarefa> tarefas
    ) {
        DisciplinaResponse disciplina = a.getDisciplinaId() == null ? null : disciplinas.get(a.getDisciplinaId());

        return new AtividadePlanejadaResponse(
                a.getId(),
                a.getTitulo(),
                a.getDia(),
                a.getHoraInicio(),
                a.getDuracaoMin(),
                a.isConcluida(),
                disciplina == null ? null : disciplina.getId(),
                disciplina == null ? null : disciplina.getNome(),
                etapasPorAtividade.getOrDefault(a.getId(), List.of()),
                estudadoPorAtividade.getOrDefault(a.getId(), 0L),
                a.getTarefaId(),
                prazoDaTarefa(a, tarefas)
        );
    }

    /** Soma os minutos planejados por disciplina (só quem informou duração); o maior primeiro. */
    private static List<SemanaPlanejada.TempoPorDisciplina> tempoPorDisciplina(List<DiaPlanejado> dias) {
        Map<String, int[]> soma = new LinkedHashMap<>();

        for (DiaPlanejado dia : dias) {
            for (AtividadePlanejadaResponse a : dia.getAtividades()) {
                if (a.getDuracaoMin() == null) {
                    continue;
                }

                String nome = a.getDisciplinaNome() == null ? "Sem disciplina" : a.getDisciplinaNome();
                int[] valores = soma.computeIfAbsent(nome, k -> new int[]{0, a.getCor()});
                valores[0] += a.getDuracaoMin();
            }
        }

        int maior = soma.values().stream().mapToInt(v -> v[0]).max().orElse(0);

        return soma.entrySet().stream()
                .map(e -> new SemanaPlanejada.TempoPorDisciplina(
                        e.getKey(),
                        e.getValue()[0],
                        e.getValue()[1],
                        maior == 0 ? 0 : Math.round(100f * e.getValue()[0] / maior)))
                .sorted(Comparator.comparingInt(SemanaPlanejada.TempoPorDisciplina::minutos).reversed())
                .toList();
    }

    private static void validarUsuario(Long usuarioId) {
        if (usuarioId == null || usuarioId <= 0) {
            throw new ValidationException("Usuário inválido.");
        }
    }
}
