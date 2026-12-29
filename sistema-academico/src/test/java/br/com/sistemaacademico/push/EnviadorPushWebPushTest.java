package br.com.sistemaacademico.push;

import br.com.sistemaacademico.model.AssinaturaPush;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * O envio de verdade, contra um "serviço de push" de mentira na própria máquina: confere que a
 * biblioteca monta a requisição como o padrão exige (assinatura VAPID, mensagem criptografada)
 * e que cada resposta vira o resultado certo.
 */
@DisplayName("EnviadorPushWebPush: requisição real e tratamento das respostas")
class EnviadorPushWebPushTest {

    private HttpServer servidor;
    private final AtomicInteger statusDaResposta = new AtomicInteger(201);
    private final AtomicReference<String> caminho = new AtomicReference<>();
    private final AtomicReference<String> autorizacao = new AtomicReference<>();
    private final AtomicReference<String> codificacao = new AtomicReference<>();
    private final AtomicReference<String> validade = new AtomicReference<>();
    private final AtomicReference<byte[]> corpo = new AtomicReference<>();

    private EnviadorPushWebPush enviador;
    private AssinaturaPush assinatura;

    @BeforeEach
    void subir() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", troca -> {
            caminho.set(troca.getRequestURI().getPath());
            autorizacao.set(troca.getRequestHeaders().getFirst("Authorization"));
            codificacao.set(troca.getRequestHeaders().getFirst("Content-Encoding"));
            validade.set(troca.getRequestHeaders().getFirst("TTL"));
            corpo.set(troca.getRequestBody().readAllBytes());

            troca.sendResponseHeaders(statusDaResposta.get(), -1);
            troca.close();
        });
        servidor.start();

        String[] vapid = GeradorDeChavesVapid.gerar();
        enviador = new EnviadorPushWebPush(ConfiguracaoPush.criar(vapid[0], vapid[1], null));

        // O "navegador" da pessoa: um par de chaves próprio e um segredo de autenticação.
        String chaveDoNavegador = GeradorDeChavesVapid.gerar()[0];
        byte[] segredo = new byte[16];
        new SecureRandom().nextBytes(segredo);

        assinatura = new AssinaturaPush(1L, 7L,
                "http://127.0.0.1:" + servidor.getAddress().getPort() + "/push/aparelho-123",
                chaveDoNavegador,
                Base64.getUrlEncoder().withoutPadding().encodeToString(segredo));
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    @Test
    @DisplayName("Envia como manda o padrão: assinatura VAPID, conteúdo aes128gcm criptografado e validade")
    void requisicaoCorreta() {
        EnviadorPush.Resultado resultado = enviador.enviar(assinatura, "{\"titulo\":\"Oi\",\"corpo\":\"Texto\",\"link\":\"/tarefas\"}");

        assertEquals(EnviadorPush.Resultado.ENTREGUE, resultado);
        assertEquals("/push/aparelho-123", caminho.get());

        assertNotNull(autorizacao.get(), "faltou a assinatura VAPID");
        assertTrue(autorizacao.get().toLowerCase().contains("vapid") || autorizacao.get().toLowerCase().contains("webpush"),
                "Authorization: " + autorizacao.get());

        assertEquals("aes128gcm", codificacao.get());
        assertEquals(String.valueOf(EnviadorPushWebPush.VALIDADE_EM_SEGUNDOS), validade.get());

        byte[] enviado = corpo.get();
        assertTrue(enviado.length > 86 + 16, "o corpo deveria ser o conteúdo criptografado, veio " + enviado.length + " bytes");
        assertTrue(!new String(enviado, java.nio.charset.StandardCharsets.ISO_8859_1).contains("Texto"),
                "a mensagem não pode ir em texto aberto");
    }

    @Test
    @DisplayName("404 e 410 (aparelho que não existe mais) viram EXPIRADA")
    void aparelhoExpirado() {
        statusDaResposta.set(410);
        assertEquals(EnviadorPush.Resultado.EXPIRADA, enviador.enviar(assinatura, "{}"));

        statusDaResposta.set(404);
        assertEquals(EnviadorPush.Resultado.EXPIRADA, enviador.enviar(assinatura, "{}"));
    }

    @Test
    @DisplayName("Erro do serviço de push (500, 429, 401) é falha passageira: não apaga nada")
    void falhaPassageira() {
        for (int status : new int[]{500, 429, 401, 403}) {
            statusDaResposta.set(status);
            assertEquals(EnviadorPush.Resultado.FALHOU, enviador.enviar(assinatura, "{}"), "status " + status);
        }
    }

    @Test
    @DisplayName("Serviço fora do ar não derruba o sistema: devolve FALHOU")
    void servicoForaDoAr() {
        servidor.stop(0);

        assertEquals(EnviadorPush.Resultado.FALHOU, enviador.enviar(assinatura, "{}"));
    }

    @Test
    @DisplayName("Chaves do aparelho inválidas não derrubam o sistema: devolve FALHOU")
    void chavesDoAparelhoInvalidas() {
        AssinaturaPush ruim = new AssinaturaPush(2L, 7L, assinatura.endpoint(), "naoebase64!!", "x");

        assertEquals(EnviadorPush.Resultado.FALHOU, enviador.enviar(ruim, "{}"));
    }
}
