package br.com.sistemaacademico.config;

import br.com.sistemaacademico.exception.ValidationException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import io.javalin.json.JsonMapper;
import org.jetbrains.annotations.NotNull;

import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Type;
import java.util.stream.Stream;

/**
 * Leitor de JSON que transforma "o cliente mandou um JSON ruim" em erro 400.
 *
 * Sem isto, um JSON mal formado, um corpo vazio ou um campo com tipo errado
 * (por exemplo, "dataEntrega": "31/12/2027") escapava como exceção do Jackson e o
 * sistema respondia 500 "Erro interno", como se o defeito fosse do servidor. A
 * culpa é de quem enviou, então a resposta correta é 400 com uma mensagem útil.
 *
 * As mensagens citam só o NOME DO CAMPO, nunca o trecho recebido nem detalhes
 * internos da biblioteca.
 */
public class MapeadorJson implements JsonMapper {

    private final JsonMapper interno;

    public MapeadorJson(JsonMapper interno) {
        this.interno = interno;
    }

    @Override
    public <T> @NotNull T fromJsonString(@NotNull String json, @NotNull Type targetType) {
        try {
            return interno.fromJsonString(json, targetType);

        } catch (Exception e) {
            throw traduzir(e);
        }
    }

    @Override
    public <T> @NotNull T fromJsonStream(@NotNull InputStream json, @NotNull Type targetType) {
        try {
            return interno.fromJsonStream(json, targetType);

        } catch (Exception e) {
            throw traduzir(e);
        }
    }

    // A escrita de JSON não tem o que traduzir: delega.

    @Override
    public @NotNull String toJsonString(@NotNull Object obj, @NotNull Type type) {
        return interno.toJsonString(obj, type);
    }

    @Override
    public @NotNull InputStream toJsonStream(@NotNull Object obj, @NotNull Type type) {
        return interno.toJsonStream(obj, type);
    }

    @Override
    public void writeToOutputStream(@NotNull Stream<?> stream, @NotNull OutputStream outputStream) {
        interno.writeToOutputStream(stream, outputStream);
    }

    // ------------------------------------------------------------------

    static RuntimeException traduzir(Exception erro) {
        if (erro instanceof UnrecognizedPropertyException desconhecida) {
            return new ValidationException(
                    "Campo desconhecido: '" + desconhecida.getPropertyName() + "'."
            );
        }

        if (erro instanceof JsonMappingException mapeamento) {
            return new ValidationException(mensagemDeMapeamento(mapeamento));
        }

        if (erro instanceof JsonProcessingException) {
            return new ValidationException("JSON mal formado.");
        }

        // O Javalin lança NullPointerException quando o corpo é a palavra "null".
        if (erro instanceof NullPointerException) {
            return new ValidationException("Corpo da requisição ausente ou vazio.");
        }

        if (erro instanceof RuntimeException runtime) {
            return runtime;
        }

        return new RuntimeException(erro);
    }

    private static String mensagemDeMapeamento(JsonMappingException erro) {
        String detalhe = erro.getOriginalMessage();

        if (detalhe != null && detalhe.startsWith("No content to map")) {
            return "Corpo da requisição ausente ou vazio.";
        }

        String campo = nomeDoCampo(erro);

        if (campo == null) {
            return "Formato do corpo inválido: envie um objeto JSON.";
        }

        return "O campo '" + campo + "' está com valor, tipo ou formato inválido.";
    }

    private static String nomeDoCampo(JsonMappingException erro) {
        String ultimo = null;

        for (JsonMappingException.Reference passo : erro.getPath()) {
            if (passo.getFieldName() != null) {
                ultimo = passo.getFieldName();
            }
        }

        return ultimo;
    }
}