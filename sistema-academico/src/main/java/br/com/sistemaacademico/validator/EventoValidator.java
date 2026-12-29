package br.com.sistemaacademico.validator;

import br.com.sistemaacademico.config.Agora;
import br.com.sistemaacademico.dto.EventoRequest;
import br.com.sistemaacademico.exception.ValidationException;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Set;

public final class EventoValidator {

    private static final int TITULO_MAXIMO = 100;
    private static final int DESCRICAO_MAXIMA = 500;

    private static final Set<String> CATEGORIAS_VALIDAS = Set.of(
            "PROVA",
            "TRABALHO",
            "SEMINARIO",
            "ENTREGA",
            "LEMBRETE",
            "OUTRO"
    );

    private EventoValidator() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void validarCadastro(EventoRequest request) {
        validarRequest(request);
        validarTitulo(request.getTitulo());
        validarDescricao(request.getDescricao());
        validarCategoria(request.getCategoria());
        validarData(request.getDataEvento());
    }

    /**
     * Validação ao EDITAR um evento. Igual à do cadastro, com uma diferença: a
     * data só precisa estar no futuro se ela MUDOU. Corrigir o título ou a
     * descrição de uma prova que já aconteceu é legítimo, e não pode ser
     * bloqueado por "evento no passado".
     */
    public static void validarAtualizacao(
            EventoRequest request,
            LocalDateTime dataAtualDoEvento
    ) {
        validarRequest(request);
        validarTitulo(request.getTitulo());
        validarDescricao(request.getDescricao());
        validarCategoria(request.getCategoria());

        LocalDateTime novaData = request.getDataEvento();

        if (novaData == null) {
            throw new ValidationException("Data do evento é obrigatória.");
        }

        boolean dataMudou = dataAtualDoEvento == null
                || !novaData.truncatedTo(ChronoUnit.SECONDS)
                        .equals(dataAtualDoEvento.truncatedTo(ChronoUnit.SECONDS));

        if (dataMudou && novaData.isBefore(Agora.agora())) {
            throw new ValidationException(
                    "A nova data do evento não pode estar no passado."
            );
        }
    }

    private static void validarRequest(EventoRequest request) {
        if (request == null) {
            throw new ValidationException("Dados do evento são obrigatórios.");
        }
    }

    private static void validarTitulo(String titulo) {
        if (titulo == null || titulo.isBlank()) {
            throw new ValidationException("Título é obrigatório.");
        }

        String tituloTratado = titulo.trim();

        if (tituloTratado.length() > TITULO_MAXIMO) {
            throw new ValidationException(
                    "Título deve possuir no máximo " + TITULO_MAXIMO + " caracteres."
            );
        }
    }

    private static void validarDescricao(String descricao) {
        if (descricao == null) {
            return;
        }

        String descricaoTratada = descricao.trim();

        if (descricaoTratada.length() > DESCRICAO_MAXIMA) {
            throw new ValidationException(
                    "Descrição deve possuir no máximo " + DESCRICAO_MAXIMA + " caracteres."
            );
        }
    }

    private static void validarCategoria(String categoria) {
        if (categoria == null || categoria.isBlank()) {
            throw new ValidationException("Categoria é obrigatória.");
        }

        String categoriaTratada = categoria.trim().toUpperCase();

        if (!CATEGORIAS_VALIDAS.contains(categoriaTratada)) {
            throw new ValidationException("Categoria inválida.");
        }
    }

    private static void validarData(LocalDateTime data) {
        if (data == null) {
            throw new ValidationException("Data do evento é obrigatória.");
        }

        if (data.isBefore(Agora.agora())) {
            throw new ValidationException("Evento não pode ser criado no passado.");
        }
    }
}