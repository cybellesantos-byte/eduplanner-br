package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.DisciplinaDashboardResponse;
import br.com.sistemaacademico.dto.DisciplinaRequest;
import br.com.sistemaacademico.dto.DisciplinaResponse;
import br.com.sistemaacademico.exception.ConflictException;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.enums.StatusDisciplina;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import br.com.sistemaacademico.validator.DisciplinaValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

public class DisciplinaService {

    private static final Logger logger =
            LoggerFactory.getLogger(DisciplinaService.class);

    private static final int ESCALA_MEDIA = 2;

    private final DisciplinaRepository disciplinaRepository;

    public DisciplinaService(
            DisciplinaRepository disciplinaRepository
    ) {
        this.disciplinaRepository = disciplinaRepository;
    }

    public DisciplinaResponse cadastrar(
            DisciplinaRequest request,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);
        DisciplinaValidator.validarCadastro(request);

        logger.info(
                "Iniciando cadastro de disciplina. UsuarioId={}",
                usuarioId
        );

        Disciplina disciplina =
                criarDisciplina(request, usuarioId);

        Disciplina disciplinaSalva =
                disciplinaRepository.salvar(disciplina);

        logger.info(
                "Disciplina cadastrada com sucesso. DisciplinaId={}, UsuarioId={}",
                disciplinaSalva.getId(),
                usuarioId
        );

        return criarResponse(disciplinaSalva);
    }

    public List<DisciplinaResponse> listarPorUsuario(
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        return disciplinaRepository
                .listarPorUsuarioId(usuarioId)
                .stream()
                .map(this::criarResponse)
                .toList();
    }

    public DisciplinaDashboardResponse obterResumoDashboard(
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        List<Disciplina> disciplinas =
                disciplinaRepository.listarPorUsuarioId(usuarioId);

        List<DisciplinaResponse> disciplinasResponse =
                disciplinas.stream()
                        .map(this::criarResponse)
                        .toList();

        int disciplinasEmAndamento =
                contarDisciplinasPorStatus(
                        disciplinas,
                        StatusDisciplina.EM_ANDAMENTO
                );

        int disciplinasConcluidas =
                contarDisciplinasPorStatus(
                        disciplinas,
                        StatusDisciplina.CONCLUIDA
                );

        BigDecimal mediaGeral =
                calcularMediaGeral(disciplinas);

        int totalAulas = disciplinas.stream()
                .filter(disciplina ->
                        disciplina.getTotalAulas() != null
                )
                .mapToInt(Disciplina::getTotalAulas)
                .sum();

        int totalFaltas = disciplinas.stream()
                .filter(disciplina ->
                        disciplina.getFaltas() != null
                )
                .mapToInt(Disciplina::getFaltas)
                .sum();

        double frequenciaMedia =
                calcularFrequenciaMedia(
                        totalAulas,
                        totalFaltas
                );

        logger.info(
                "Resumo de disciplinas gerado para o Dashboard. "
                        + "UsuarioId={}, TotalDisciplinas={}, "
                        + "EmAndamento={}, Concluidas={}, "
                        + "MediaGeral={}, FrequenciaMedia={}",
                usuarioId,
                disciplinas.size(),
                disciplinasEmAndamento,
                disciplinasConcluidas,
                mediaGeral,
                frequenciaMedia
        );

        return new DisciplinaDashboardResponse(
                disciplinasResponse,
                disciplinas.size(),
                disciplinasEmAndamento,
                disciplinasConcluidas,
                mediaGeral,
                frequenciaMedia
        );
    }

    public DisciplinaResponse buscarPorId(
            Long id,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        Disciplina disciplina =
                buscarDisciplinaDoUsuario(
                        id,
                        usuarioId
                );

        return criarResponse(disciplina);
    }

    public DisciplinaResponse atualizar(
            Long id,
            DisciplinaRequest request,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);
        DisciplinaValidator.validarAtualizacao(request);

        Disciplina disciplina =
                buscarDisciplinaDoUsuario(
                        id,
                        usuarioId
                );

        // Reduzir o total de aulas abaixo das faltas já registradas deixaria a
        // frequência negativa (o registro de faltas já tinha essa regra; a
        // atualização da disciplina não).
        Integer faltasRegistradas = disciplina.getFaltas();

        if (faltasRegistradas != null
                && request.getTotalAulas() < faltasRegistradas) {

            throw new ValidationException(
                    "O total de aulas (" + request.getTotalAulas()
                            + ") não pode ser menor que as faltas já registradas ("
                            + faltasRegistradas + ")."
            );
        }

        disciplina.setNome(
                request.getNome().trim()
        );

        disciplina.setProfessor(
                normalizarProfessor(
                        request.getProfessor()
                )
        );

        disciplina.setCargaHoraria(
                request.getCargaHoraria()
        );

        disciplina.setTotalAulas(
                request.getTotalAulas()
        );

        disciplina.setStatus(
                obterStatusAtualizacao(
                        request,
                        disciplina
                )
        );

        disciplina.setMedia(
                request.getMedia()
        );

        // PUT substitui tudo: sem faltas permitidas no pedido, o limite é removido.
        disciplina.setFaltasPermitidas(
                request.getFaltasPermitidas()
        );

        disciplina.setCor(request.getCor());

        disciplina.setDataAtualizacao(
                Agora.agora()
        );

        disciplinaRepository.atualizar(disciplina);

        logger.info(
                "Disciplina atualizada com sucesso. DisciplinaId={}, UsuarioId={}",
                id,
                usuarioId
        );

        return criarResponse(disciplina);
    }

    public void excluir(
            Long id,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        Disciplina disciplina =
                buscarDisciplinaDoUsuario(
                        id,
                        usuarioId
                );

        disciplinaRepository.excluir(
                disciplina.getId()
        );

        logger.info(
                "Disciplina excluída com sucesso. DisciplinaId={}, UsuarioId={}",
                id,
                usuarioId
        );
    }

    /**
     * Soma ou tira faltas (delta +1 ou -1) a partir do valor que está no banco,
     * e não do que a tela mostrava: dois cliques seguidos não se perdem.
     */
    public DisciplinaResponse ajustarFaltas(
            Long id,
            int delta,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        Disciplina disciplina =
                buscarDisciplinaDoUsuario(
                        id,
                        usuarioId
                );

        int novoValor = disciplina.getFaltas() + delta;

        if (novoValor < 0) {
            throw new ValidationException(
                    "As faltas não podem ficar abaixo de zero."
            );
        }

        validarFaltas(novoValor);

        if (novoValor > disciplina.getTotalAulas()) {
            throw new ValidationException(
                    "Faltas não podem ser maiores que o total de aulas."
            );
        }

        // A soma acontece no banco: dois cliques ao mesmo tempo contam duas faltas, não uma.
        // Se outro pedido mexeu antes e a faixa não vale mais, a pessoa só precisa tentar de novo.
        if (!disciplinaRepository.somarFaltas(id, usuarioId, delta)) {
            throw new ConflictException(
                    "As faltas foram alteradas ao mesmo tempo. Tente de novo."
            );
        }

        disciplina.setFaltas(novoValor);
        disciplina.setDataAtualizacao(Agora.agora());

        logger.info(
                "Faltas da disciplina ajustadas. DisciplinaId={}, UsuarioId={}, Delta={}, Faltas={}",
                id,
                usuarioId,
                delta,
                novoValor
        );

        return criarResponse(disciplina);
    }

    public DisciplinaResponse atualizarFaltas(
            Long id,
            Integer faltas,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);
        validarFaltas(faltas);

        Disciplina disciplina =
                buscarDisciplinaDoUsuario(
                        id,
                        usuarioId
                );

        if (faltas > disciplina.getTotalAulas()) {
            throw new ValidationException(
                    "Faltas não podem ser maiores que o total de aulas."
            );
        }

        disciplina.setFaltas(faltas);

        disciplina.setDataAtualizacao(
                Agora.agora()
        );

        disciplinaRepository.atualizar(disciplina);

        logger.info(
                "Faltas da disciplina atualizadas. "
                        + "DisciplinaId={}, UsuarioId={}, Faltas={}",
                id,
                usuarioId,
                faltas
        );

        return criarResponse(disciplina);
    }

    private Disciplina criarDisciplina(
            DisciplinaRequest request,
            Long usuarioId
    ) {
        LocalDateTime agora =
                Agora.agora();

        Disciplina disciplina = new Disciplina(
                null,
                request.getNome().trim(),
                normalizarProfessor(
                        request.getProfessor()
                ),
                request.getCargaHoraria(),
                request.getTotalAulas(),
                0,
                obterStatusCadastro(request),
                request.getMedia(),
                usuarioId,
                agora,
                agora
        );

        disciplina.setFaltasPermitidas(
                request.getFaltasPermitidas()
        );

        disciplina.setCor(request.getCor());

        return disciplina;
    }

    private StatusDisciplina obterStatusCadastro(
            DisciplinaRequest request
    ) {
        if (request.getStatus() == null) {
            return StatusDisciplina.EM_ANDAMENTO;
        }

        return request.getStatus();
    }

    private StatusDisciplina obterStatusAtualizacao(
            DisciplinaRequest request,
            Disciplina disciplina
    ) {
        if (request.getStatus() != null) {
            return request.getStatus();
        }

        if (disciplina.getStatus() != null) {
            return disciplina.getStatus();
        }

        return StatusDisciplina.EM_ANDAMENTO;
    }

    private String normalizarProfessor(
            String professor
    ) {
        if (professor == null) {
            return null;
        }

        return professor.trim();
    }

    private Disciplina buscarDisciplinaDoUsuario(
            Long id,
            Long usuarioId
    ) {
        validarId(
                id,
                "ID da disciplina é obrigatório."
        );

        Disciplina disciplina =
                disciplinaRepository.buscarPorId(id)
                        .orElseThrow(() ->
                                new NotFoundException("Disciplina não encontrada.")
                        );

        if (!disciplina.getUsuarioId().equals(usuarioId)) {
            logger.warn(
                    "Tentativa de acesso a disciplina de outro usuário. "
                            + "DisciplinaId={}, UsuarioId={}",
                    id,
                    usuarioId
            );

            throw new NotFoundException("Disciplina não encontrada.");
        }

        return disciplina;
    }

    private DisciplinaResponse criarResponse(
            Disciplina disciplina
    ) {
        return new DisciplinaResponse(
                disciplina.getId(),
                disciplina.getNome(),
                disciplina.getProfessor(),
                disciplina.getCargaHoraria(),
                disciplina.getTotalAulas(),
                disciplina.getFaltas(),
                calcularPercentualFrequencia(
                        disciplina
                ),
                disciplina.getStatus(),
                normalizarMedia(
                        disciplina.getMedia()
                ),
                disciplina.getFaltasPermitidas()
        ).comCor(disciplina.getCor());
    }

    /**
     * Sempre com 2 casas decimais (8.50), igual ao que o banco guarda. Sem isto,
     * a resposta ao cadastrar mostrava o que veio no pedido (8.5) e a listagem
     * mostrava o que veio do banco (8.50).
     */
    private BigDecimal normalizarMedia(BigDecimal media) {
        if (media == null) {
            return null;
        }

        return media.setScale(
                ESCALA_MEDIA,
                RoundingMode.HALF_UP
        );
    }

    private int contarDisciplinasPorStatus(
            List<Disciplina> disciplinas,
            StatusDisciplina status
    ) {
        return (int) disciplinas.stream()
                .filter(disciplina ->
                        disciplina.getStatus() == status
                )
                .count();
    }

    private BigDecimal calcularMediaGeral(
            List<Disciplina> disciplinas
    ) {
        List<BigDecimal> medias = disciplinas.stream()
                .map(Disciplina::getMedia)
                .filter(media -> media != null)
                .toList();

        if (medias.isEmpty()) {
            return BigDecimal.ZERO.setScale(
                    ESCALA_MEDIA,
                    RoundingMode.HALF_UP
            );
        }

        BigDecimal soma = medias.stream()
                .reduce(
                        BigDecimal.ZERO,
                        BigDecimal::add
                );

        return soma.divide(
                BigDecimal.valueOf(medias.size()),
                ESCALA_MEDIA,
                RoundingMode.HALF_UP
        );
    }

    private Double calcularPercentualFrequencia(
            Disciplina disciplina
    ) {
        if (disciplina.getTotalAulas() == null
                || disciplina.getTotalAulas() == 0) {
            return 0.0;
        }

        int faltas =
                disciplina.getFaltas() == null
                        ? 0
                        : disciplina.getFaltas();

        int presencas =
                disciplina.getTotalAulas() - faltas;

        return (presencas * 100.0)
                / disciplina.getTotalAulas();
    }

    private double calcularFrequenciaMedia(
            int totalAulas,
            int totalFaltas
    ) {
        if (totalAulas == 0) {
            return 0.0;
        }

        int totalPresencas =
                totalAulas - totalFaltas;

        return (totalPresencas * 100.0)
                / totalAulas;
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

    private void validarFaltas(
            Integer faltas
    ) {
        if (faltas == null) {
            throw new ValidationException(
                    "Quantidade de faltas é obrigatória."
            );
        }

        if (faltas < 0) {
            throw new ValidationException(
                    "Quantidade de faltas não pode ser negativa."
            );
        }
    }
}