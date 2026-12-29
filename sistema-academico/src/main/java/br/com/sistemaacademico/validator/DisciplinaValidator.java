package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.DisciplinaRequest;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.enums.StatusDisciplina;

import java.math.BigDecimal;

public final class DisciplinaValidator {

    private static final int NOME_MINIMO = 3;
    private static final int NOME_MAXIMO = 100;

    private static final int PROFESSOR_MINIMO = 3;
    private static final int PROFESSOR_MAXIMO = 100;

    private static final int CARGA_HORARIA_MINIMA = 1;
    private static final int CARGA_HORARIA_MAXIMA = 500;

    private static final int TOTAL_AULAS_MINIMO = 1;
    private static final int TOTAL_AULAS_MAXIMO = 300;

    private static final BigDecimal MEDIA_MINIMA =
            BigDecimal.ZERO;

    private static final BigDecimal MEDIA_MAXIMA =
            BigDecimal.TEN;

    private static final int CASAS_DECIMAIS_MAXIMAS = 2;

    private DisciplinaValidator() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void validarCadastro(
            DisciplinaRequest request
    ) {
        validarRequest(request);
        validarNome(request.getNome());
        validarProfessor(request.getProfessor());
        validarCargaHoraria(request.getCargaHoraria());
        validarTotalAulas(request.getTotalAulas());
        validarConsistenciaCargaHorariaETotalAulas(
                request.getCargaHoraria(),
                request.getTotalAulas()
        );
        if (request.getCor() != null && (request.getCor() < 0 || request.getCor() > 5)) {
            throw new ValidationException("Cor de disciplina inválida.");
        }

        validarFaltasPermitidas(
                request.getFaltasPermitidas(),
                request.getTotalAulas()
        );
        validarMedia(request.getMedia());
        validarConsistenciaStatusEMedia(
                request.getStatus(),
                request.getMedia()
        );
    }

    public static void validarAtualizacao(
            DisciplinaRequest request
    ) {
        validarCadastro(request);
    }

    private static void validarRequest(
            DisciplinaRequest request
    ) {
        if (request == null) {
            throw new ValidationException(
                    "Dados da disciplina são obrigatórios."
            );
        }
    }

    private static void validarNome(
            String nome
    ) {
        String nomeTratado = validarTextoObrigatorio(
                nome,
                "Nome da disciplina é obrigatório."
        );

        validarTamanhoTexto(
                nomeTratado,
                NOME_MINIMO,
                NOME_MAXIMO,
                "Nome da disciplina"
        );
    }

    private static void validarProfessor(
            String professor
    ) {
        String professorTratado = validarTextoObrigatorio(
                professor,
                "Professor é obrigatório."
        );

        validarTamanhoTexto(
                professorTratado,
                PROFESSOR_MINIMO,
                PROFESSOR_MAXIMO,
                "Nome do professor"
        );
    }

    private static String validarTextoObrigatorio(
            String valor,
            String mensagemErro
    ) {
        if (valor == null || valor.isBlank()) {
            throw new ValidationException(
                    mensagemErro
            );
        }

        return valor.trim();
    }

    private static void validarTamanhoTexto(
            String valor,
            int minimo,
            int maximo,
            String nomeCampo
    ) {
        if (valor.length() < minimo) {
            throw new ValidationException(
                    nomeCampo
                            + " deve possuir no mínimo "
                            + minimo
                            + " caracteres."
            );
        }

        if (valor.length() > maximo) {
            throw new ValidationException(
                    nomeCampo
                            + " excede o tamanho máximo permitido."
            );
        }
    }

    private static void validarCargaHoraria(
            Integer cargaHoraria
    ) {
        validarNumeroObrigatorio(
                cargaHoraria,
                "Carga horária é obrigatória."
        );

        validarIntervaloNumerico(
                cargaHoraria,
                CARGA_HORARIA_MINIMA,
                CARGA_HORARIA_MAXIMA,
                "Carga horária"
        );
    }

    private static void validarTotalAulas(
            Integer totalAulas
    ) {
        validarNumeroObrigatorio(
                totalAulas,
                "Total de aulas é obrigatório."
        );

        validarIntervaloNumerico(
                totalAulas,
                TOTAL_AULAS_MINIMO,
                TOTAL_AULAS_MAXIMO,
                "Total de aulas"
        );
    }

    private static void validarNumeroObrigatorio(
            Integer valor,
            String mensagemErro
    ) {
        if (valor == null) {
            throw new ValidationException(
                    mensagemErro
            );
        }
    }

    private static void validarIntervaloNumerico(
            Integer valor,
            int minimo,
            int maximo,
            String nomeCampo
    ) {
        if (valor < minimo) {
            throw new ValidationException(
                    nomeCampo
                            + " deve ser maior que zero."
            );
        }

        if (valor > maximo) {
            throw new ValidationException(
                    nomeCampo
                            + " excede o limite permitido."
            );
        }
    }

    private static void validarConsistenciaCargaHorariaETotalAulas(
            Integer cargaHoraria,
            Integer totalAulas
    ) {
        if (totalAulas > cargaHoraria * 2) {
            throw new ValidationException(
                    "Total de aulas incompatível com a carga horária informada."
            );
        }
    }

    /** Opcional: nulo = a pessoa não informou. Informado, vai de 0 até o total de aulas. */
    private static void validarFaltasPermitidas(
            Integer faltasPermitidas,
            Integer totalAulas
    ) {
        if (faltasPermitidas == null) {
            return;
        }

        if (faltasPermitidas < 0) {
            throw new ValidationException(
                    "Faltas permitidas não pode ser negativo."
            );
        }

        if (faltasPermitidas > totalAulas) {
            throw new ValidationException(
                    "Faltas permitidas não pode ser maior que o total de aulas."
            );
        }
    }

    private static void validarMedia(
            BigDecimal media
    ) {
        /*
         * A média pode ser nula enquanto a disciplina
         * ainda está em andamento.
         */
        if (media == null) {
            return;
        }

        if (media.compareTo(MEDIA_MINIMA) < 0) {
            throw new ValidationException(
                    "A média não pode ser negativa."
            );
        }

        if (media.compareTo(MEDIA_MAXIMA) > 0) {
            throw new ValidationException(
                    "A média não pode ser maior que 10."
            );
        }

        if (media.scale() > CASAS_DECIMAIS_MAXIMAS) {
            throw new ValidationException(
                    "A média deve possuir no máximo duas casas decimais."
            );
        }
    }

    private static void validarConsistenciaStatusEMedia(
            StatusDisciplina status,
            BigDecimal media
    ) {
        /*
         * Quando o status não é informado, o Service
         * define automaticamente EM_ANDAMENTO.
         */
        if (status == null) {
            return;
        }

        if (status == StatusDisciplina.CONCLUIDA
                && media == null) {
            throw new ValidationException(
                    "Uma disciplina concluída deve possuir média."
            );
        }
    }
}