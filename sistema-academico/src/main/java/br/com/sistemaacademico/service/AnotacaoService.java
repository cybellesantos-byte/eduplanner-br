package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.AnotacaoRequest;
import br.com.sistemaacademico.dto.AnotacaoResponse;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Anotacao;
import br.com.sistemaacademico.model.Disciplina;
import br.com.sistemaacademico.repository.AnotacaoRepository;
import br.com.sistemaacademico.repository.DisciplinaRepository;
import br.com.sistemaacademico.validator.AnotacaoValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public class AnotacaoService {

    private static final Logger logger =
            LoggerFactory.getLogger(AnotacaoService.class);

    private static final int LIMITE_ULTIMAS_ANOTACOES = 5;

    private final AnotacaoRepository anotacaoRepository;
    private final DisciplinaRepository disciplinaRepository;

    public AnotacaoService(
            AnotacaoRepository anotacaoRepository,
            DisciplinaRepository disciplinaRepository
    ) {
        this.anotacaoRepository = anotacaoRepository;
        this.disciplinaRepository = disciplinaRepository;
    }

    public AnotacaoResponse cadastrar(
            AnotacaoRequest request,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        AnotacaoValidator.validar(request);

        validarDisciplinaDoUsuario(
                request.getDisciplinaId(),
                usuarioId
        );

        Anotacao anotacao = criarAnotacao(
                request,
                usuarioId
        );

        Anotacao anotacaoSalva =
                anotacaoRepository.salvar(anotacao);

        logger.info(
                "Anotação cadastrada com sucesso. AnotacaoId={}, UsuarioId={}",
                anotacaoSalva.getId(),
                usuarioId
        );

        return criarResponse(anotacaoSalva);
    }

    public List<AnotacaoResponse> listarPorUsuario(
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        return anotacaoRepository
                .listarPorUsuarioId(usuarioId)
                .stream()
                .map(this::criarResponse)
                .toList();
    }

    public List<AnotacaoResponse> ultimasAnotacoes(
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        List<AnotacaoResponse> anotacoes =
                anotacaoRepository
                        .listarPorUsuarioId(usuarioId)
                        .stream()
                        .sorted(
                                Comparator.comparing(
                                        this::obterDataMaisRecente,
                                        Comparator.nullsLast(
                                                Comparator.reverseOrder()
                                        )
                                )
                        )
                        .limit(LIMITE_ULTIMAS_ANOTACOES)
                        .map(this::criarResponse)
                        .toList();

        logger.info(
                "Últimas anotações consultadas para o Dashboard. UsuarioId={}, Quantidade={}",
                usuarioId,
                anotacoes.size()
        );

        return anotacoes;
    }

    public List<AnotacaoResponse> listarPorDisciplina(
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

        return anotacaoRepository
                .listarPorDisciplinaId(disciplinaId)
                .stream()
                .filter(anotacao ->
                        anotacao.getUsuarioId().equals(usuarioId)
                )
                .map(this::criarResponse)
                .toList();
    }

    public AnotacaoResponse buscarPorId(
            Long id,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        Anotacao anotacao = buscarAnotacaoDoUsuario(
                id,
                usuarioId
        );

        return criarResponse(anotacao);
    }

    public AnotacaoResponse atualizar(
            Long id,
            AnotacaoRequest request,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        AnotacaoValidator.validar(request);

        validarDisciplinaDoUsuario(
                request.getDisciplinaId(),
                usuarioId
        );

        Anotacao anotacao = buscarAnotacaoDoUsuario(
                id,
                usuarioId
        );

        anotacao.setTitulo(
                request.getTitulo().trim()
        );

        anotacao.setConteudo(
                request.getConteudo().trim()
        );

        anotacao.setDisciplinaId(
                request.getDisciplinaId()
        );

        anotacao.setDataAtualizacao(
                Agora.agora()
        );

        anotacaoRepository.atualizar(anotacao);

        logger.info(
                "Anotação atualizada com sucesso. AnotacaoId={}, UsuarioId={}",
                id,
                usuarioId
        );

        return criarResponse(anotacao);
    }

    public void excluir(
            Long id,
            Long usuarioId
    ) {
        validarUsuarioId(usuarioId);

        Anotacao anotacao = buscarAnotacaoDoUsuario(
                id,
                usuarioId
        );

        anotacaoRepository.excluir(
                anotacao.getId()
        );

        logger.info(
                "Anotação excluída com sucesso. AnotacaoId={}, UsuarioId={}",
                id,
                usuarioId
        );
    }

    private Anotacao criarAnotacao(
            AnotacaoRequest request,
            Long usuarioId
    ) {
        LocalDateTime agora = Agora.agora();

        return new Anotacao(
                null,
                request.getTitulo().trim(),
                request.getConteudo().trim(),
                usuarioId,
                request.getDisciplinaId(),
                agora,
                agora
        );
    }

    private LocalDateTime obterDataMaisRecente(
            Anotacao anotacao
    ) {
        if (anotacao.getDataAtualizacao() != null) {
            return anotacao.getDataAtualizacao();
        }

        return anotacao.getDataCriacao();
    }

    private void validarDisciplinaDoUsuario(
            Long disciplinaId,
            Long usuarioId
    ) {
        if (disciplinaId == null) {
            return;
        }

        Disciplina disciplina =
                disciplinaRepository
                        .buscarPorId(disciplinaId)
                        .orElseThrow(() ->
                                new ValidationException(
                                        "Disciplina informada não encontrada."
                                )
                        );

        if (!disciplina.getUsuarioId().equals(usuarioId)) {
            logger.warn(
                    "Tentativa de vincular anotação a disciplina de outro usuário. DisciplinaId={}, UsuarioId={}",
                    disciplinaId,
                    usuarioId
            );

            throw new ValidationException("Disciplina informada não encontrada.");
        }
    }

    private Anotacao buscarAnotacaoDoUsuario(
            Long id,
            Long usuarioId
    ) {
        validarId(
                id,
                "ID da anotação é obrigatório."
        );

        Anotacao anotacao = anotacaoRepository
                .buscarPorId(id)
                .orElseThrow(() ->
                        new NotFoundException("Anotação não encontrada.")
                );

        if (!anotacao.getUsuarioId().equals(usuarioId)) {
            logger.warn(
                    "Tentativa de acesso a anotação de outro usuário. AnotacaoId={}, UsuarioId={}",
                    id,
                    usuarioId
            );

            throw new NotFoundException("Anotação não encontrada.");
        }

        return anotacao;
    }

    private AnotacaoResponse criarResponse(
            Anotacao anotacao
    ) {
        return new AnotacaoResponse(
                anotacao.getId(),
                anotacao.getTitulo(),
                anotacao.getConteudo(),
                anotacao.getDisciplinaId(),
                anotacao.getDataCriacao()
        );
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