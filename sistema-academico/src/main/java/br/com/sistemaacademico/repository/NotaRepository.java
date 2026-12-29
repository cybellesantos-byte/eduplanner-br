package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.dto.NotaResponse;

import java.math.BigDecimal;
import java.util.List;

/** Notas de uma disciplina. Quem chama precisa ter conferido antes de quem é a disciplina. */
public interface NotaRepository {

    List<NotaResponse> listar(Long disciplinaId);

    /** Segura a disciplina até o fim da transação, para duas gravações não calcularem a média juntas. */
    void travarDisciplina(Long disciplinaId);

    void salvar(Long disciplinaId, String descricao, BigDecimal valor, BigDecimal peso);

    /** Verdadeiro se a nota existia nesta disciplina. */
    boolean excluir(Long notaId, Long disciplinaId);

    /** Grava na disciplina a média ponderada das notas (vazia se não sobrou nenhuma). */
    void recalcularMedia(Long disciplinaId);
}
