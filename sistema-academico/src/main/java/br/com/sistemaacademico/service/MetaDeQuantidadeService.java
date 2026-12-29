package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.dto.MetaDeQuantidadeResponse;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.MetaDeQuantidade;
import br.com.sistemaacademico.repository.MetaDeQuantidadeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Metas de quantidade: "ler 100 páginas do livro", "resolver 50 exercícios".
 * A pessoa vai somando (ou tirando) o que já fez; a meta pode ter prazo e disciplina, mas não precisa.
 */
public class MetaDeQuantidadeService {

    private static final Logger logger = LoggerFactory.getLogger(MetaDeQuantidadeService.class);

    public static final int TITULO_MAXIMO = 120;
    public static final int UNIDADE_MAXIMA = 30;
    public static final int ALVO_MAXIMO = 1_000_000;
    public static final int SOMA_MAXIMA = 1_000_000;

    private final MetaDeQuantidadeRepository repositorio;
    private final DisciplinaService disciplinaService;

    public MetaDeQuantidadeService(MetaDeQuantidadeRepository repositorio, DisciplinaService disciplinaService) {
        this.repositorio = repositorio;
        this.disciplinaService = disciplinaService;
    }

    /** As metas da pessoa: as em andamento primeiro, as cumpridas no fim (cada grupo na ordem de criação). */
    public List<MetaDeQuantidadeResponse> listarPorUsuario(Long usuarioId) {
        validarUsuario(usuarioId);

        Map<Long, DisciplinaResponse> disciplinas = disciplinasPorId(usuarioId);
        LocalDate hoje = Agora.hoje();

        return repositorio.listarPorUsuario(usuarioId).stream()
                .map(m -> resposta(m, disciplinas, hoje))
                .sorted((a, b) -> Boolean.compare(a.cumprida(), b.cumprida()))
                .toList();
    }

    public MetaDeQuantidade cadastrar(Long usuarioId, String titulo, String unidade, Integer alvo,
                                      LocalDate prazo, Long disciplinaId) {
        validarUsuario(usuarioId);

        MetaDeQuantidade meta = new MetaDeQuantidade(null, usuarioId, null, null, 1, 0, null, null);
        preencher(meta, titulo, unidade, alvo, prazo, disciplinaId);

        MetaDeQuantidade salva = repositorio.salvar(meta);

        logger.info("Meta de quantidade criada. MetaId={}, UsuarioId={}", salva.getId(), usuarioId);

        return salva;
    }

    public void atualizar(Long id, Long usuarioId, String titulo, String unidade, Integer alvo,
                          LocalDate prazo, Long disciplinaId) {
        validarUsuario(usuarioId);

        MetaDeQuantidade meta = repositorio.buscarPorId(id, usuarioId)
                .orElseThrow(() -> new NotFoundException("Meta não encontrada."));

        preencher(meta, titulo, unidade, alvo, prazo, disciplinaId);

        if (!repositorio.atualizar(meta)) {
            throw new NotFoundException("Meta não encontrada.");
        }

        logger.info("Meta de quantidade atualizada. MetaId={}, UsuarioId={}", id, usuarioId);
    }

    /** Soma (ou tira, se negativo) do que já foi feito. Nunca fica abaixo de zero. */
    public MetaDeQuantidade somar(Long id, Long usuarioId, Integer delta) {
        validarUsuario(usuarioId);

        if (delta == null || delta == 0 || Math.abs((long) delta) > SOMA_MAXIMA) {
            throw new ValidationException("Informe um número diferente de zero, de até " + SOMA_MAXIMA + ".");
        }

        return repositorio.somar(id, usuarioId, delta)
                .orElseThrow(() -> new NotFoundException("Meta não encontrada."));
    }

    public void excluir(Long id, Long usuarioId) {
        validarUsuario(usuarioId);

        if (!repositorio.excluir(id, usuarioId)) {
            throw new NotFoundException("Meta não encontrada.");
        }

        logger.info("Meta de quantidade excluída. MetaId={}, UsuarioId={}", id, usuarioId);
    }

    private void preencher(MetaDeQuantidade meta, String titulo, String unidade, Integer alvo,
                           LocalDate prazo, Long disciplinaId) {
        String tituloLimpo = titulo == null ? "" : titulo.strip();
        String unidadeLimpa = unidade == null ? "" : unidade.strip();

        if (tituloLimpo.isEmpty()) {
            throw new ValidationException("Informe o que você quer fazer (ex.: Ler o livro).");
        }

        if (tituloLimpo.length() > TITULO_MAXIMO) {
            throw new ValidationException("O título pode ter até " + TITULO_MAXIMO + " caracteres.");
        }

        if (unidadeLimpa.isEmpty()) {
            throw new ValidationException("Informe a unidade (ex.: páginas, exercícios, capítulos).");
        }

        if (unidadeLimpa.length() > UNIDADE_MAXIMA) {
            throw new ValidationException("A unidade pode ter até " + UNIDADE_MAXIMA + " caracteres.");
        }

        if (alvo == null || alvo < 1 || alvo > ALVO_MAXIMO) {
            throw new ValidationException("A quantidade da meta deve ser de 1 a " + ALVO_MAXIMO + ".");
        }

        if (disciplinaId != null && !disciplinasPorId(meta.getUsuarioId()).containsKey(disciplinaId)) {
            // Disciplina de outra pessoa é tratada como inexistente.
            throw new ValidationException("Disciplina inválida.");
        }

        meta.setTitulo(tituloLimpo);
        meta.setUnidade(unidadeLimpa);
        meta.setAlvo(alvo);
        meta.setPrazo(prazo);
        meta.setDisciplinaId(disciplinaId);
    }

    private static MetaDeQuantidadeResponse resposta(MetaDeQuantidade m, Map<Long, DisciplinaResponse> disciplinas,
                                                     LocalDate hoje) {
        DisciplinaResponse disciplina = m.getDisciplinaId() == null ? null : disciplinas.get(m.getDisciplinaId());
        boolean atrasada = m.getPrazo() != null && m.getPrazo().isBefore(hoje) && m.getAtual() < m.getAlvo();

        return new MetaDeQuantidadeResponse(
                m.getId(), m.getTitulo(), m.getUnidade(), m.getAlvo(), m.getAtual(), m.getPrazo(),
                m.getDisciplinaId(), disciplina == null ? null : disciplina.getNome(), atrasada);
    }

    private Map<Long, DisciplinaResponse> disciplinasPorId(Long usuarioId) {
        return disciplinaService.listarPorUsuario(usuarioId).stream()
                .collect(Collectors.toMap(DisciplinaResponse::getId, Function.identity(), (a, b) -> a));
    }

    private static void validarUsuario(Long usuarioId) {
        if (usuarioId == null || usuarioId <= 0) {
            throw new ValidationException("Usuário inválido.");
        }
    }
}
