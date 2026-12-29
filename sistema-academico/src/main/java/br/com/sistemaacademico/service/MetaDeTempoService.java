package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.MetaDeTempoResponse;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.MetaDeTempo;
import br.com.sistemaacademico.model.SessaoEstudo;
import br.com.sistemaacademico.repository.MetaDeTempoRepository;
import br.com.sistemaacademico.repository.SessaoEstudoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Metas de tempo: "estudar 10h por semana" (geral) ou "4h de Cálculo por semana".
 *
 * O estudado não é digitado: é a soma das sessões ENCERRADAS do cronômetro que começaram na semana
 * (segunda a domingo). A meta geral soma tudo; a de disciplina soma só as sessões daquela disciplina.
 */
public class MetaDeTempoService {

    private static final Logger logger = LoggerFactory.getLogger(MetaDeTempoService.class);

    public static final int MINIMO_EM_MINUTOS = 30;
    public static final int MAXIMO_EM_MINUTOS = 7 * 24 * 60;

    private final MetaDeTempoRepository repositorio;
    private final SessaoEstudoRepository sessoes;
    private final DisciplinaService disciplinaService;

    public MetaDeTempoService(
            MetaDeTempoRepository repositorio,
            SessaoEstudoRepository sessoes,
            DisciplinaService disciplinaService
    ) {
        this.repositorio = repositorio;
        this.sessoes = sessoes;
        this.disciplinaService = disciplinaService;
    }

    /** As metas da pessoa com o estudado da semana atual. */
    public List<MetaDeTempoResponse> daSemana(Long usuarioId) {
        validarUsuario(usuarioId);

        List<MetaDeTempo> metas = repositorio.listarPorUsuario(usuarioId);

        if (metas.isEmpty()) {
            return List.of();
        }

        ZoneId zona = Agora.zona();
        LocalDate segunda = PlanejamentoService.segundaDaSemana(Agora.hoje());

        List<SessaoEstudo> daSemana = sessoes.listarEncerradas(
                usuarioId,
                segunda.atStartOfDay(zona).toInstant(),
                segunda.plusWeeks(1).atStartOfDay(zona).toInstant());

        long total = 0;
        Map<Long, Long> porDisciplina = new HashMap<>();

        for (SessaoEstudo s : daSemana) {
            if (s.getEstudadoSeg() == null) {
                continue; // ainda em andamento: não tem tempo gravado
            }

            total += s.getEstudadoSeg();

            if (s.getDisciplinaId() != null) {
                porDisciplina.merge(s.getDisciplinaId(), s.getEstudadoSeg().longValue(), Long::sum);
            }
        }

        Map<Long, DisciplinaResponse> disciplinas = disciplinasPorId(usuarioId);
        long totalDaSemana = total;

        return metas.stream()
                .map(m -> new MetaDeTempoResponse(
                        m.getId(),
                        m.getDisciplinaId(),
                        m.getDisciplinaId() == null ? null : nomeDa(disciplinas, m.getDisciplinaId()),
                        m.getMinutosPorSemana(),
                        m.getDisciplinaId() == null ? totalDaSemana : porDisciplina.getOrDefault(m.getDisciplinaId(), 0L)))
                .toList();
    }

    public MetaDeTempo cadastrar(Long usuarioId, Long disciplinaId, Integer minutos) {
        validarUsuario(usuarioId);

        MetaDeTempo meta = new MetaDeTempo(null, usuarioId, null, 0);
        preencher(meta, disciplinaId, minutos);

        MetaDeTempo salva = gravando(meta, () -> repositorio.salvar(meta));

        logger.info("Meta de tempo criada. MetaId={}, UsuarioId={}", salva.getId(), usuarioId);

        return salva;
    }

    public void atualizar(Long id, Long usuarioId, Long disciplinaId, Integer minutos) {
        validarUsuario(usuarioId);

        MetaDeTempo meta = repositorio.buscarPorId(id, usuarioId)
                .orElseThrow(() -> new NotFoundException("Meta não encontrada."));

        preencher(meta, disciplinaId, minutos);

        if (!gravando(meta, () -> repositorio.atualizar(meta))) {
            throw new NotFoundException("Meta não encontrada.");
        }

        logger.info("Meta de tempo atualizada. MetaId={}, UsuarioId={}", id, usuarioId);
    }

    public void excluir(Long id, Long usuarioId) {
        validarUsuario(usuarioId);

        if (!repositorio.excluir(id, usuarioId)) {
            throw new NotFoundException("Meta não encontrada.");
        }

        logger.info("Meta de tempo excluída. MetaId={}, UsuarioId={}", id, usuarioId);
    }

    private void preencher(MetaDeTempo meta, Long disciplinaId, Integer minutos) {
        if (minutos == null || minutos < MINIMO_EM_MINUTOS || minutos > MAXIMO_EM_MINUTOS) {
            throw new ValidationException("A meta deve ser de 30 minutos a 168 horas por semana.");
        }

        if (disciplinaId != null && !disciplinasPorId(meta.getUsuarioId()).containsKey(disciplinaId)) {
            // Disciplina de outra pessoa é tratada como inexistente.
            throw new ValidationException("Disciplina inválida.");
        }

        // Uma meta por disciplina e uma só meta geral (o banco também garante, com um índice único).
        boolean repetida = repositorio.listarPorUsuario(meta.getUsuarioId()).stream()
                .anyMatch(outra -> !Objects.equals(outra.getId(), meta.getId())
                        && Objects.equals(outra.getDisciplinaId(), disciplinaId));

        if (repetida) {
            throw metaRepetida(disciplinaId);
        }

        meta.setDisciplinaId(disciplinaId);
        meta.setMinutosPorSemana(minutos);
    }

    private static ValidationException metaRepetida(Long disciplinaId) {
        return new ValidationException(disciplinaId == null
                ? "Você já tem uma meta geral. Edite a que existe."
                : "Essa disciplina já tem uma meta. Edite a que existe.");
    }

    /**
     * Grava e, se o índice único do banco recusar (duas metas criadas ao mesmo tempo: a conferência acima
     * passou nas duas), responde com a mesma mensagem amigável em vez de um erro interno (500).
     */
    private static <T> T gravando(MetaDeTempo meta, Supplier<T> gravacao) {
        try {
            return gravacao.get();
        } catch (RepositoryException erro) {
            if (erro.getCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw metaRepetida(meta.getDisciplinaId());
            }

            throw erro;
        }
    }

    private Map<Long, DisciplinaResponse> disciplinasPorId(Long usuarioId) {
        return disciplinaService.listarPorUsuario(usuarioId).stream()
                .collect(Collectors.toMap(DisciplinaResponse::getId, Function.identity(), (a, b) -> a));
    }

    private static String nomeDa(Map<Long, DisciplinaResponse> disciplinas, Long id) {
        DisciplinaResponse d = disciplinas.get(id);

        return d == null ? "Disciplina" : d.getNome();
    }

    private static void validarUsuario(Long usuarioId) {
        if (usuarioId == null || usuarioId <= 0) {
            throw new ValidationException("Usuário inválido.");
        }
    }
}
