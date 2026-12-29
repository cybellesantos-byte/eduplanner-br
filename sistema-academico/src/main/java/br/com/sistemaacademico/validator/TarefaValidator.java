package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.dto.TarefaRequest;
import br.com.sistemaacademico.enums.PrioridadeTarefa;
import br.com.sistemaacademico.enums.StatusTarefa;
import br.com.sistemaacademico.exception.ValidationException;

import java.time.LocalDate;

public final class TarefaValidator {

    private static final int TITULO_MINIMO = 3;
    private static final int TITULO_MAXIMO = 100;
    private static final int DESCRICAO_MAXIMA = 500;

    private TarefaValidator() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void validarCadastro(
            TarefaRequest request
    ) {
        validarRequest(request);
        validarTitulo(request.getTitulo());
        validarDescricao(request.getDescricao());
        validarDataEntrega(request.getDataEntrega());
        validarPrioridade(request.getPrioridade());
        validarStatusSeInformado(request.getStatus());
        validarDisciplinaId(request.getDisciplinaId());
    }

    public static void validarAtualizacao(
            TarefaRequest request
    ) {
        validarCadastro(request);
    }

    private static void validarRequest(
            TarefaRequest request
    ) {
        if (request == null) {
            throw new ValidationException(
                    "Dados da tarefa são obrigatórios."
            );
        }
    }

    private static void validarTitulo(
            String titulo
    ) {
        if (titulo == null || titulo.isBlank()) {
            throw new ValidationException(
                    "Título da tarefa é obrigatório."
            );
        }

        String tituloTratado = titulo.trim();

        if (tituloTratado.length() < TITULO_MINIMO) {
            throw new ValidationException(
                    "Título da tarefa deve possuir no mínimo "
                            + TITULO_MINIMO
                            + " caracteres."
            );
        }

        if (tituloTratado.length() > TITULO_MAXIMO) {
            throw new ValidationException(
                    "Título da tarefa excede o tamanho máximo permitido."
            );
        }
    }

    private static void validarDescricao(
            String descricao
    ) {
        if (descricao != null
                && descricao.length() > DESCRICAO_MAXIMA) {
            throw new ValidationException(
                    "Descrição da tarefa deve possuir no máximo "
                            + DESCRICAO_MAXIMA
                            + " caracteres."
            );
        }
    }

    private static void validarDataEntrega(
            LocalDate dataEntrega
    ) {
        if (dataEntrega == null) {
            throw new ValidationException(
                    "Data de entrega é obrigatória."
            );
        }
    }

    private static void validarPrioridade(
            String prioridade
    ) {
        if (prioridade == null || prioridade.isBlank()) {
            throw new ValidationException(
                    "Prioridade da tarefa é obrigatória."
            );
        }

        try {
            PrioridadeTarefa.valueOf(prioridade.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new ValidationException(
                    "Prioridade da tarefa é inválida."
            );
        }
    }

    private static void validarStatusSeInformado(
            String status
    ) {
        if (status == null || status.isBlank()) {
            return;
        }

        try {
            StatusTarefa.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException exception) {
            throw new ValidationException(
                    "Status da tarefa é inválido."
            );
        }
    }

    private static void validarDisciplinaId(
            Long disciplinaId
    ) {
        if (disciplinaId != null && disciplinaId <= 0) {
            throw new ValidationException(
                    "ID da disciplina é inválido."
            );
        }
    }
}
