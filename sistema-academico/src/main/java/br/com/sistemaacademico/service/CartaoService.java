package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.Cartao;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.repository.CartaoRepository;

import java.util.List;

/** Cartões de estudo de uma disciplina. Toda operação confere antes que a disciplina é da pessoa. */
public class CartaoService {

    public static final int LIMITE_DE_CARTOES = 200;
    public static final int TAMANHO_DA_PERGUNTA = 300;
    public static final int TAMANHO_DA_RESPOSTA = 1000;

    private static final String NAO_ENCONTRADO = "Cartão não encontrado.";

    private final DisciplinaService disciplinaService;
    private final CartaoRepository repository;

    public CartaoService(DisciplinaService disciplinaService, CartaoRepository repository) {
        this.disciplinaService = disciplinaService;
        this.repository = repository;
    }

    public List<Cartao> listar(Long disciplinaId, Long usuarioId) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);
        return repository.listar(disciplinaId);
    }

    public void criar(Long disciplinaId, Long usuarioId, String pergunta, String resposta) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);

        String p = limpar(pergunta, "Escreva a pergunta.", TAMANHO_DA_PERGUNTA, "A pergunta pode ter no máximo 300 letras.");
        String r = limpar(resposta, "Escreva a resposta.", TAMANHO_DA_RESPOSTA, "A resposta pode ter no máximo 1000 letras.");

        if (repository.listar(disciplinaId).size() >= LIMITE_DE_CARTOES) {
            throw new ValidationException("Cada disciplina aceita até 200 cartões.");
        }

        repository.salvar(disciplinaId, p, r);
    }

    public void atualizar(Long id, Long disciplinaId, Long usuarioId, String pergunta, String resposta) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);

        String p = limpar(pergunta, "Escreva a pergunta.", TAMANHO_DA_PERGUNTA, "A pergunta pode ter no máximo 300 letras.");
        String r = limpar(resposta, "Escreva a resposta.", TAMANHO_DA_RESPOSTA, "A resposta pode ter no máximo 1000 letras.");

        if (!repository.atualizar(id, disciplinaId, p, r)) {
            throw new NotFoundException(NAO_ENCONTRADO);
        }
    }

    public void excluir(Long id, Long disciplinaId, Long usuarioId) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);

        if (!repository.excluir(id, disciplinaId)) {
            throw new NotFoundException(NAO_ENCONTRADO);
        }
    }

    private static String limpar(String texto, String quandoVazio, int maximo, String quandoLongo) {
        String limpo = texto == null ? "" : texto.trim();

        if (limpo.isEmpty()) {
            throw new ValidationException(quandoVazio);
        }
        if (limpo.length() > maximo) {
            throw new ValidationException(quandoLongo);
        }

        return limpo;
    }
}
