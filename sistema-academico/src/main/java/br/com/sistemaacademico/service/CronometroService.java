package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.config.Transacao;
import br.com.sistemaacademico.dto.AtividadeParaEstudar;
import br.com.sistemaacademico.dto.AtividadePlanejadaResponse;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.EstadoDoCronometro;
import br.com.sistemaacademico.dto.ResultadoDoEncerramento;
import br.com.sistemaacademico.dto.SessaoAtiva;
import br.com.sistemaacademico.dto.SessaoDoDia;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.model.ModoDeEstudo;
import br.com.sistemaacademico.model.SessaoEstudo;
import br.com.sistemaacademico.repository.AtividadePlanejadaRepository;
import br.com.sistemaacademico.repository.SessaoEstudoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * O cronômetro de estudo. Quem guarda o tempo é o servidor (a hora em que o relógio foi ligado), então fechar a
 * página ou abrir em outro aparelho não perde nada. Toda operação age sobre a sessão em andamento DA PESSOA.
 */
public class CronometroService {

    private static final Logger logger = LoggerFactory.getLogger(CronometroService.class);

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private static final String JA_EXISTE = "Já existe um cronômetro em andamento. Encerre-o antes de iniciar outro.";
    private static final String NAO_EXISTE = "Não há cronômetro em andamento.";

    public static final int ALVO_MAXIMO_EM_MINUTOS = 720;
    public static final int FOCO_MAXIMO_EM_MINUTOS = 180;
    public static final int PAUSA_MAXIMA_EM_MINUTOS = 60;
    public static final int PAUSA_LONGA_MAXIMA_EM_MINUTOS = 90;

    /** Menos que isso não é estudo: é clique sem querer, e não vai para o histórico. */
    public static final long MINIMO_PARA_GUARDAR_EM_SEGUNDOS = 60;

    private final SessaoEstudoRepository repositorio;
    private final AtividadePlanejadaRepository atividades;
    private final DisciplinaService disciplinaService;

    public CronometroService(
            SessaoEstudoRepository repositorio,
            AtividadePlanejadaRepository atividades,
            DisciplinaService disciplinaService
    ) {
        this.repositorio = repositorio;
        this.atividades = atividades;
        this.disciplinaService = disciplinaService;
    }

    // ------------------------------------------------------------------- ler

    /** A sessão em andamento (se houver) e o histórico de hoje. */
    public EstadoDoCronometro estado(Long usuarioId) {
        validarUsuario(usuarioId);

        Instant agora = Agora.instante();
        Map<Long, DisciplinaResponse> disciplinas = disciplinasPorId(usuarioId);

        // Se a regressiva acabou com a pessoa fora, ela é encerrada aqui (e entra no histórico logo abaixo).
        Optional<SessaoEstudo> emAndamento = emAndamento(usuarioId, agora);
        Map<Long, String> titulosDaAtiva = new HashMap<>();
        SessaoAtiva ativa = emAndamento.map(s -> responder(s, agora, disciplinas, titulosDaAtiva)).orElse(null);

        ZoneId zona = Agora.zona();
        LocalDate hoje = Agora.hoje();
        Instant inicioDoDia = hoje.atStartOfDay(zona).toInstant();
        Instant fimDoDia = hoje.plusDays(1).atStartOfDay(zona).toInstant();

        List<SessaoEstudo> encerradas = repositorio.listarEncerradas(usuarioId, inicioDoDia, fimDoDia);
        List<SessaoEstudo> deAntes = repositorio.listarEncerradas(usuarioId, inicioDaJanelaDeCorrecao(), inicioDoDia);

        long estudadoHoje = encerradas.stream().mapToLong(SessaoEstudo::getEstudadoSeg).sum()
                + (ativa == null ? 0 : ativa.estudadoSeg());

        Map<Long, String> titulos = new HashMap<>(); // cada atividade é consultada uma vez só

        List<SessaoDoDia> historico = encerradas.stream()
                .map(s -> noHistorico(s, zona, hoje, disciplinas, titulos))
                .toList();

        // os dias anteriores, do mais recente para o mais antigo
        List<SessaoDoDia> anteriores = deAntes.stream()
                .sorted(java.util.Comparator.comparing(SessaoEstudo::getIniciadaEm).reversed())
                .map(s -> noHistorico(s, zona, hoje, disciplinas, titulos))
                .toList();

        return new EstadoDoCronometro(ativa, historico, estudadoHoje, anteriores);
    }

    private SessaoDoDia noHistorico(SessaoEstudo s, ZoneId zona, LocalDate hoje,
                                    Map<Long, DisciplinaResponse> disciplinas, Map<Long, String> titulos) {
        LocalDate dia = s.getIniciadaEm().atZone(zona).toLocalDate();
        String nomeDoDia = dia.equals(hoje) ? "Hoje"
                : dia.equals(hoje.minusDays(1)) ? "Ontem"
                : dia.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM"));

        return new SessaoDoDia(
                s.getId(),
                nomeDoDia,
                s.getEstudadoSeg() / 60,
                s.getDisciplinaId(),
                s.getIniciadaEm().atZone(zona).format(HORA),
                s.getModo().getNome(),
                nomeDaDisciplina(s, disciplinas),
                tituloDaAtividade(s, titulos),
                AtividadePlanejadaResponse.textoDeDuracao(s.getEstudadoSeg() / 60));
    }

    // ------------------------------------------------------------- corrigir

    /** Quantos dias, contando hoje, ainda dá para corrigir ou excluir uma sessão. */
    public static final int DIAS_PARA_CORRIGIR = 7;

    private static Instant inicioDaJanelaDeCorrecao() {
        return Agora.hoje().minusDays(DIAS_PARA_CORRIGIR - 1L).atStartOfDay(Agora.zona()).toInstant();
    }

    /**
     * Acerta uma sessão encerrada: serve para quem esqueceu o cronômetro ligado. O tempo só pode DIMINUIR
     * (não dá para inventar estudo); a disciplina pode ser trocada.
     */
    public void corrigirSessao(Long usuarioId, Long id, Integer minutos, Long disciplinaId) {
        SessaoEstudo sessao = sessaoQueDaParaCorrigir(usuarioId, id);

        int minutosAtuais = sessao.getEstudadoSeg() / 60;

        if (minutos == null || minutos < 1 || minutos > minutosAtuais) {
            throw new ValidationException("Informe de 1 a " + minutosAtuais
                    + " minutos. Dá para diminuir o tempo, não aumentar.");
        }

        if (disciplinaId != null && !disciplinasPorId(usuarioId).containsKey(disciplinaId)) {
            throw new ValidationException("Disciplina inválida.");
        }

        // sem mudar os minutos, os segundos originais ficam como estavam
        int segundos = minutos == minutosAtuais ? sessao.getEstudadoSeg() : minutos * 60;

        if (!repositorio.corrigir(id, usuarioId, segundos, disciplinaId)) {
            throw new NotFoundException("Sessão não encontrada.");
        }
    }

    public void excluirSessao(Long usuarioId, Long id) {
        sessaoQueDaParaCorrigir(usuarioId, id);

        if (!repositorio.excluir(id, usuarioId)) {
            throw new NotFoundException("Sessão não encontrada.");
        }
    }

    private SessaoEstudo sessaoQueDaParaCorrigir(Long usuarioId, Long id) {
        validarUsuario(usuarioId);

        SessaoEstudo sessao = repositorio.buscarPorId(id, usuarioId)
                .orElseThrow(() -> new NotFoundException("Sessão não encontrada."));

        if (sessao.getFinalizadaEm() == null) {
            throw new ValidationException("Essa sessão ainda está em andamento. Encerre antes de corrigir.");
        }

        if (sessao.getIniciadaEm().isBefore(inicioDaJanelaDeCorrecao())) {
            throw new ValidationException("Só dá para corrigir sessões dos últimos " + DIAS_PARA_CORRIGIR + " dias.");
        }

        return sessao;
    }

    // ------------------------------------------------------------- escrever

    /**
     * Liga o cronômetro. {@code minutos} vale para a Regressiva; {@code focoMin} e {@code pausaMin}, para o Pomodoro.
     * Só pode haver um cronômetro em andamento por pessoa.
     */
    public SessaoAtiva iniciar(
            Long usuarioId,
            ModoDeEstudo modo,
            Integer minutos,
            Integer focoMin,
            Integer pausaMin,
            Long disciplinaId
    ) {
        return iniciar(usuarioId, modo, minutos, focoMin, pausaMin, disciplinaId, null);
    }

    /**
     * Igual ao anterior, mas a sessão pode pertencer a uma atividade do Planejamento ("Começar a estudar").
     * A atividade tem de ser da pessoa e ainda não estar concluída; se nenhuma disciplina for escolhida,
     * vale a da atividade.
     */
    public SessaoAtiva iniciar(
            Long usuarioId,
            ModoDeEstudo modo,
            Integer minutos,
            Integer focoMin,
            Integer pausaMin,
            Long disciplinaId,
            Long atividadeId
    ) {
        return iniciar(usuarioId, modo, minutos, focoMin, pausaMin, null, disciplinaId, atividadeId);
    }

    /** Igual ao anterior, com a pausa longa do Pomodoro (nula = sem pausa longa; ignorada nos outros modos). */
    public SessaoAtiva iniciar(
            Long usuarioId,
            ModoDeEstudo modo,
            Integer minutos,
            Integer focoMin,
            Integer pausaMin,
            Integer pausaLongaMin,
            Long disciplinaId,
            Long atividadeId
    ) {
        validarUsuario(usuarioId);

        if (modo == null) {
            throw new ValidationException("Escolha o modo do cronômetro.");
        }

        SessaoEstudo nova = new SessaoEstudo();
        nova.setUsuarioId(usuarioId);
        nova.setModo(modo);

        switch (modo) {
            case REGRESSIVA -> {
                exigirFaixa(minutos, 1, ALVO_MAXIMO_EM_MINUTOS, "O tempo da regressiva deve ser de 1 a "
                        + ALVO_MAXIMO_EM_MINUTOS + " minutos.");
                nova.setAlvoMin(minutos);
            }
            case POMODORO -> {
                exigirFaixa(focoMin, 1, FOCO_MAXIMO_EM_MINUTOS, "O foco do pomodoro deve ser de 1 a "
                        + FOCO_MAXIMO_EM_MINUTOS + " minutos.");
                exigirFaixa(pausaMin, 1, PAUSA_MAXIMA_EM_MINUTOS, "A pausa do pomodoro deve ser de 1 a "
                        + PAUSA_MAXIMA_EM_MINUTOS + " minutos.");
                nova.setFocoMin(focoMin);
                nova.setPausaMin(pausaMin);

                if (pausaLongaMin != null) {
                    exigirFaixa(pausaLongaMin, 1, PAUSA_LONGA_MAXIMA_EM_MINUTOS, "A pausa longa deve ser de 1 a "
                            + PAUSA_LONGA_MAXIMA_EM_MINUTOS + " minutos (ou deixe em branco).");
                    nova.setPausaLongaMin(pausaLongaMin);
                }
            }
            case LIVRE -> {
                // não tem configuração
            }
        }

        Map<Long, DisciplinaResponse> disciplinas = disciplinasPorId(usuarioId);

        if (disciplinaId != null && !disciplinas.containsKey(disciplinaId)) {
            // Disciplina que não é desta pessoa é tratada como inexistente.
            throw new ValidationException("Disciplina inválida.");
        }

        Long atividadeEscolhida = null;

        if (atividadeId != null) {
            AtividadePlanejada atividade = atividades.buscarPorId(atividadeId, usuarioId)
                    .orElseThrow(() -> new ValidationException("Atividade inválida."));

            if (atividade.isConcluida()) {
                throw new ValidationException("Essa atividade já está concluída.");
            }

            atividadeEscolhida = atividade.getId();

            if (disciplinaId == null) {
                disciplinaId = atividade.getDisciplinaId();
            }
        }

        Instant agora = Agora.instante();

        if (emAndamento(usuarioId, agora).isPresent()) {
            throw new ValidationException(JA_EXISTE);
        }

        nova.setDisciplinaId(disciplinaId);
        nova.setAtividadeId(atividadeEscolhida);
        nova.setIniciadaEm(agora);
        nova.setAcumuladoSeg(0);
        nova.setRetomadaEm(agora); // já começa rodando

        SessaoEstudo salva;
        try {
            salva = repositorio.salvar(nova);

        } catch (RepositoryException erro) {
            // Dois pedidos ao mesmo tempo: o banco só deixa passar um (índice único).
            if (violouUnicidade(erro)) {
                throw new ValidationException(JA_EXISTE);
            }

            throw erro;
        }

        logger.info("Cronômetro iniciado. SessaoId={}, UsuarioId={}, Modo={}", salva.getId(), usuarioId, modo);

        return responder(salva, agora, disciplinas, new HashMap<>());
    }

    /** Pausa o relógio. Se já estava pausado, não faz nada (um clique duplo não estraga a conta). */
    public SessaoAtiva pausar(Long usuarioId) {
        validarUsuario(usuarioId);

        Instant agora = Agora.instante();
        SessaoEstudo sessao = emAndamento(usuarioId, agora).orElseThrow(() -> new ValidationException(NAO_EXISTE));

        repositorio.pausar(sessao.getId(), usuarioId, agora);

        return recarregar(sessao.getId(), usuarioId, agora);
    }

    /** Liga o relógio de novo. Se já estava rodando, não faz nada. */
    public SessaoAtiva retomar(Long usuarioId) {
        validarUsuario(usuarioId);

        Instant agora = Agora.instante();
        SessaoEstudo sessao = emAndamento(usuarioId, agora).orElseThrow(() -> new ValidationException(NAO_EXISTE));

        repositorio.retomar(sessao.getId(), usuarioId, agora);

        return recarregar(sessao.getId(), usuarioId, agora);
    }

    /** Encerra o cronômetro sem mexer na atividade ligada (ela continua pendente). */
    public ResultadoDoEncerramento finalizar(Long usuarioId) {
        return finalizar(usuarioId, false);
    }

    /**
     * Encerra o cronômetro. Com menos de 1 minuto de estudo a sessão é descartada, não guardada.
     * Se a sessão veio de uma atividade e {@code concluirAtividade} for verdadeiro, a atividade é marcada como feita
     * (mesmo que a sessão tenha sido curta demais para guardar: foi um pedido da pessoa).
     */
    public ResultadoDoEncerramento finalizar(Long usuarioId, boolean concluirAtividade) {
        validarUsuario(usuarioId);

        // Encerrar a sessão e concluir a atividade valem juntos: se um falhar, nenhum fica gravado.
        return Transacao.executar(() -> encerrar(usuarioId, concluirAtividade));
    }

    private ResultadoDoEncerramento encerrar(Long usuarioId, boolean concluirAtividade) {
        Instant agora = Agora.instante();
        SessaoEstudo sessao = repositorio.buscarEmAndamento(usuarioId)
                .orElseThrow(() -> new ValidationException(NAO_EXISTE));

        long decorrido = RelogioDeEstudo.decorridoSeg(sessao, agora);
        long limite = RelogioDeEstudo.limiteAutomaticoSeg(sessao);
        Instant finalizadaEm = agora;

        // Se o tempo já tinha passado do limite (regressiva que acabou, ou relógio esquecido), vale o limite.
        if (sessao.isRodando() && decorrido >= limite) {
            decorrido = limite;
            finalizadaEm = RelogioDeEstudo.instanteEm(sessao, limite);
        }

        long estudado = RelogioDeEstudo.estudadoSeg(sessao, decorrido);

        if (estudado < MINIMO_PARA_GUARDAR_EM_SEGUNDOS) {
            repositorio.excluir(sessao.getId(), usuarioId);

            logger.info("Cronômetro descartado (menos de 1 minuto). SessaoId={}, UsuarioId={}", sessao.getId(), usuarioId);

            return resultado(false, estudado, sessao, usuarioId, concluirAtividade);
        }

        repositorio.finalizar(sessao.getId(), usuarioId, finalizadaEm, decorrido, estudado);

        logger.info("Cronômetro encerrado. SessaoId={}, UsuarioId={}, EstudadoSeg={}", sessao.getId(), usuarioId, estudado);

        return resultado(true, estudado, sessao, usuarioId, concluirAtividade);
    }

    /** A atividade que a pessoa quer estudar, se existir, for dela e ainda estiver pendente. */
    public Optional<AtividadeParaEstudar> atividadeParaEstudar(Long usuarioId, Long atividadeId) {
        validarUsuario(usuarioId);

        if (atividadeId == null) {
            return Optional.empty();
        }

        return atividades.buscarPorId(atividadeId, usuarioId)
                .filter(a -> !a.isConcluida())
                .map(a -> new AtividadeParaEstudar(a.getId(), a.getTitulo(), a.getDisciplinaId(), a.getDuracaoMin()));
    }

    // -------------------------------------------------------------- interno

    /**
     * A sessão em andamento, já conferindo se ela devia ter terminado sozinha: a regressiva que chegou a zero
     * ou o relógio esquecido ligado por 12 horas. Nesse caso ela é encerrada no instante certo e some daqui.
     */
    private Optional<SessaoEstudo> emAndamento(Long usuarioId, Instant agora) {
        Optional<SessaoEstudo> sessao = repositorio.buscarEmAndamento(usuarioId);

        if (sessao.isEmpty()) {
            return sessao;
        }

        SessaoEstudo s = sessao.get();
        long limite = RelogioDeEstudo.limiteAutomaticoSeg(s);

        if (s.isRodando() && RelogioDeEstudo.decorridoSeg(s, agora) >= limite) {
            long estudado = RelogioDeEstudo.estudadoSeg(s, limite);

            repositorio.finalizar(s.getId(), usuarioId, RelogioDeEstudo.instanteEm(s, limite), limite, estudado);

            logger.info("Cronômetro encerrado sozinho. SessaoId={}, UsuarioId={}, EstudadoSeg={}", s.getId(), usuarioId, estudado);

            return Optional.empty();
        }

        return sessao;
    }

    private SessaoAtiva recarregar(Long id, Long usuarioId, Instant agora) {
        SessaoEstudo atual = repositorio.buscarPorId(id, usuarioId)
                .orElseThrow(() -> new ValidationException(NAO_EXISTE));

        return responder(atual, agora, disciplinasPorId(usuarioId), new HashMap<>());
    }

    /**
     * Monta o resultado do encerramento e, se a pessoa pediu, conclui a atividade ligada.
     * Marcar como feita só acontece se havia mesmo uma atividade (ela pode ter sido apagada no meio do estudo).
     */
    private ResultadoDoEncerramento resultado(
            boolean guardada,
            long estudado,
            SessaoEstudo sessao,
            Long usuarioId,
            boolean concluirAtividade
    ) {
        Long atividadeId = sessao.getAtividadeId();

        if (atividadeId == null) {
            return new ResultadoDoEncerramento(guardada, estudado);
        }

        String titulo = tituloDaAtividade(sessao, new HashMap<>());

        if (titulo == null) {
            return new ResultadoDoEncerramento(guardada, estudado);
        }

        boolean concluida = concluirAtividade && atividades.marcarConcluida(atividadeId, usuarioId, true);

        if (concluida) {
            logger.info("Atividade concluída ao encerrar o cronômetro. AtividadeId={}, UsuarioId={}", atividadeId, usuarioId);
        }

        return new ResultadoDoEncerramento(guardada, estudado, titulo, concluida);
    }

    /** O título da atividade ligada à sessão (nulo se não houver, ou se ela foi apagada). Guarda o que já buscou. */
    private String tituloDaAtividade(SessaoEstudo s, Map<Long, String> jaBuscados) {
        Long id = s.getAtividadeId();

        if (id == null) {
            return null;
        }

        return jaBuscados.computeIfAbsent(id, k ->
                atividades.buscarPorId(k, s.getUsuarioId()).map(AtividadePlanejada::getTitulo).orElse(null));
    }

    private SessaoAtiva responder(
            SessaoEstudo s,
            Instant agora,
            Map<Long, DisciplinaResponse> disciplinas,
            Map<Long, String> titulos
    ) {
        long decorrido = RelogioDeEstudo.decorridoSeg(s, agora);
        RelogioDeEstudo.Fase fase = RelogioDeEstudo.fase(s, decorrido);
        Long restante = RelogioDeEstudo.restanteSeg(s, decorrido);

        long relogio;
        if (fase != null) {
            relogio = fase.restanteSeg();
        } else if (restante != null) {
            relogio = restante;
        } else {
            relogio = decorrido;
        }

        return new SessaoAtiva(
                s.getId(),
                s.getModo().name(),
                s.getModo().getNome(),
                nomeDaDisciplina(s, disciplinas),
                s.getAtividadeId(),
                tituloDaAtividade(s, titulos),
                s.isRodando(),
                decorrido,
                s.getAlvoMin(),
                s.getFocoMin(),
                s.getPausaMin(),
                s.getPausaLongaMin(),
                fase == null ? null : fase.nome(),
                fase == null ? 0 : fase.ciclo(),
                relogio,
                RelogioDeEstudo.estudadoSeg(s, decorrido)
        );
    }

    private static String nomeDaDisciplina(SessaoEstudo s, Map<Long, DisciplinaResponse> disciplinas) {
        DisciplinaResponse d = s.getDisciplinaId() == null ? null : disciplinas.get(s.getDisciplinaId());

        return d == null ? null : d.getNome();
    }

    private Map<Long, DisciplinaResponse> disciplinasPorId(Long usuarioId) {
        return disciplinaService.listarPorUsuario(usuarioId).stream()
                .collect(Collectors.toMap(DisciplinaResponse::getId, d -> d, (a, b) -> a, LinkedHashMap::new));
    }

    private static void exigirFaixa(Integer valor, int minimo, int maximo, String mensagem) {
        if (valor == null || valor < minimo || valor > maximo) {
            throw new ValidationException(mensagem);
        }
    }

    /** O erro do banco é "violação de unicidade" (código 23505 do PostgreSQL)? */
    private static boolean violouUnicidade(RepositoryException erro) {
        Throwable causa = erro.getCause();

        return causa instanceof SQLException sql && "23505".equals(sql.getSQLState());
    }

    private static void validarUsuario(Long usuarioId) {
        if (usuarioId == null || usuarioId <= 0) {
            throw new ValidationException("Usuário inválido.");
        }
    }
}
