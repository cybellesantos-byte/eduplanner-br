package br.com.sistemaacademico.service;

import br.com.sistemaacademico.config.Transacao;
import br.com.sistemaacademico.dto.NotaResponse;
import br.com.sistemaacademico.exception.NotFoundException;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.repository.NotaRepository;

import java.math.BigDecimal;
import java.util.List;

/** Lança e apaga notas. A cada mudança, a média (ponderada pelos pesos) da disciplina é recalculada. */
public class NotaService {

    public static final int LIMITE_DE_NOTAS = 30;
    public static final int TAMANHO_DA_DESCRICAO = 60;

    private final DisciplinaService disciplinaService;
    private final NotaRepository notaRepository;

    public NotaService(DisciplinaService disciplinaService, NotaRepository notaRepository) {
        this.disciplinaService = disciplinaService;
        this.notaRepository = notaRepository;
    }

    public List<NotaResponse> listar(Long disciplinaId, Long usuarioId) {
        conferirDono(disciplinaId, usuarioId);
        return notaRepository.listar(disciplinaId);
    }

    public void lancar(Long disciplinaId, String descricao, String valor, String peso, Long usuarioId) {
        conferirDono(disciplinaId, usuarioId);

        String nome = descricao == null ? "" : descricao.trim();
        if (nome.isEmpty()) {
            throw new ValidationException("Diga de qual avaliação é a nota (ex.: Prova 1).");
        }
        if (nome.length() > TAMANHO_DA_DESCRICAO) {
            throw new ValidationException("O nome da avaliação pode ter no máximo 60 letras.");
        }

        BigDecimal nota = lerValor(valor);
        BigDecimal pesoDaNota = lerPeso(peso);

        Transacao.executar(() -> {
            notaRepository.travarDisciplina(disciplinaId);

            if (notaRepository.listar(disciplinaId).size() >= LIMITE_DE_NOTAS) {
                throw new ValidationException("Cada disciplina aceita até 30 notas.");
            }

            notaRepository.salvar(disciplinaId, nome, nota, pesoDaNota);
            notaRepository.recalcularMedia(disciplinaId);
        });
    }

    public void excluir(Long disciplinaId, Long notaId, Long usuarioId) {
        conferirDono(disciplinaId, usuarioId);

        Transacao.executar(() -> {
            notaRepository.travarDisciplina(disciplinaId);

            if (!notaRepository.excluir(notaId, disciplinaId)) {
                throw new NotFoundException("Nota não encontrada.");
            }

            notaRepository.recalcularMedia(disciplinaId);
        });
    }

    /** Dá "não encontrada" se a disciplina não existe ou é de outra pessoa. */
    private void conferirDono(Long disciplinaId, Long usuarioId) {
        disciplinaService.buscarPorId(disciplinaId, usuarioId);
    }

    /** Peso vazio vale 1. Aceita de 0,01 a 100, com até duas casas. */
    private static BigDecimal lerPeso(String texto) {
        if (texto == null || texto.isBlank()) {
            return BigDecimal.ONE;
        }

        BigDecimal peso;
        try {
            peso = new BigDecimal(texto.trim().replace(',', '.'));
        } catch (NumberFormatException naoENumero) {
            throw new ValidationException("Digite o peso com um número, como 1 ou 2,5.");
        }

        if (peso.signum() <= 0 || peso.compareTo(new BigDecimal("100")) > 0) {
            throw new ValidationException("O peso precisa ficar entre 0,01 e 100.");
        }
        if (peso.stripTrailingZeros().scale() > 2) {
            throw new ValidationException("Use no máximo duas casas depois da vírgula no peso.");
        }

        return peso;
    }

    private static BigDecimal lerValor(String texto) {
        BigDecimal valor;
        try {
            valor = new BigDecimal(texto == null ? "" : texto.trim().replace(',', '.'));
        } catch (NumberFormatException naoENumero) {
            throw new ValidationException("Digite a nota com um número de 0 a 10.");
        }

        if (valor.signum() < 0 || valor.compareTo(BigDecimal.TEN) > 0) {
            throw new ValidationException("A nota precisa ficar entre 0 e 10.");
        }
        if (valor.stripTrailingZeros().scale() > 2) {
            throw new ValidationException("Use no máximo duas casas depois da vírgula.");
        }

        return valor;
    }
}
