package br.com.sistemaacademico.integration.support;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;

public abstract class ApiIntegrationTestSupport {

    public static final MediaType JSON =
            MediaType.parse("application/json; charset=utf-8");

    /**
     * Endereço do sistema sob teste: um sistema que a pessoa indicou com
     * -Dapi.base.url, ou o que o {@link AmbienteDeApi} sobe sozinho (PostgreSQL
     * descartável + o sistema de verdade).
     */
    protected final String BASE_URL = AmbienteDeApi.urlBase();

    protected final OkHttpClient client = new OkHttpClient();

    @BeforeAll
    static void garantirAmbiente() {
        Assumptions.assumeTrue(
                AmbienteDeApi.disponivel(),
                () -> "Testes de integração ignorados: " + AmbienteDeApi.motivoDaIndisponibilidade()
        );
    }
}