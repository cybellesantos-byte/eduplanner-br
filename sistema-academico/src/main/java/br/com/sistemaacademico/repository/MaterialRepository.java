package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.dto.Material;

import java.util.List;

public interface MaterialRepository {

    /** Os materiais de uma disciplina, do mais antigo para o mais novo. */
    List<Material> listar(Long disciplinaId);

    void salvar(Long disciplinaId, String titulo, String url);

    /** Falso se o material não existe nessa disciplina. */
    boolean atualizar(Long id, Long disciplinaId, String titulo, String url);

    void salvarPdf(Long disciplinaId, String titulo, byte[] conteudo);

    /** Só o nome muda. Falso se o material não existe nessa disciplina. */
    boolean renomear(Long id, Long disciplinaId, String titulo);

    /** O conteúdo do PDF, ou nulo se não existe PDF com esse número nessa disciplina. */
    byte[] arquivo(Long id, Long disciplinaId);

    /** Quantos bytes os PDFs desta pessoa ocupam. */
    long espacoDoUsuario(Long usuarioId);

    /** Quantos bytes os PDFs de todo mundo ocupam. */
    long espacoTotal();

    /** Falso se o material não existe nessa disciplina. */
    boolean excluir(Long id, Long disciplinaId);
}
