package br.com.sistemaacademico.integration.support;

import okhttp3.Response;

import java.io.IOException;

public final class ResponseUtils {

    private ResponseUtils() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static String body(Response response) throws IOException {
        if (response.body() == null) {
            return "";
        }

        return response.body().string();
    }
    public static Long extrairLong(String body, String campo) {
        String regex = "\"" + campo + "\"\\s*:\\s*(\\d+)";

        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile(regex);
        java.util.regex.Matcher matcher = pattern.matcher(body);

        if (!matcher.find()) {
            throw new IllegalStateException(
                    "Campo '" + campo + "' não encontrado na resposta: " + body
            );
        }

        return Long.parseLong(matcher.group(1));
    }
}