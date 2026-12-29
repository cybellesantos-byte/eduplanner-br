package br.com.sistemaacademico.front;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * O service worker roda fora das páginas e recebe texto vindo da rede; o que ele faz com esse
 * texto precisa ser seguro. Estes testes leem os arquivos e conferem as regras que importam.
 */
@DisplayName("Push no navegador: service worker e tela de ativação")
class PushFrontTest {

    private static final Path RECURSOS = Path.of("src", "main", "resources");

    private static String ler(Path arquivo) throws IOException {
        return Files.readString(arquivo, StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("O service worker fica na raiz (/sw.js), mostra a notificação e abre a tela ao clicar")
    void serviceWorkerTemOsDoisEventos() throws IOException {
        String sw = ler(RECURSOS.resolve("static").resolve("sw.js"));

        assertTrue(sw.contains("addEventListener('push'") && sw.contains("showNotification"));
        assertTrue(sw.contains("renotify: true"),
                "sem renotify, uma notificação com a mesma tag substitui a anterior em silêncio e não aparece na tela");
        assertTrue(sw.contains("skipWaiting") && sw.contains("clients.claim"), "a versão nova deve valer logo");
        assertTrue(sw.contains("addEventListener('notificationclick'") && sw.contains("openWindow"));
    }

    @Test
    @DisplayName("O link da notificação só pode ser um caminho do próprio site (nunca outro endereço)")
    void linkSoDoProprioSite() throws IOException {
        String sw = ler(RECURSOS.resolve("static").resolve("sw.js"));

        assertTrue(sw.contains("link.startsWith('/') && !link.startsWith('//')"),
                "sem esta regra, uma mensagem forjada abriria outro site");
        assertTrue(sw.contains("data: { link: linkSeguro(dados.link) }"), "o link guardado deve passar pela regra");
        assertTrue(sw.contains("linkSeguro(evento.notification.data && evento.notification.data.link)"),
                "o clique também deve passar pela regra");
    }

    @Test
    @DisplayName("O service worker não guarda nada em cache nem intercepta requisições")
    void serviceWorkerNaoInterceptaNada() throws IOException {
        String sw = ler(RECURSOS.resolve("static").resolve("sw.js"));

        assertTrue(!sw.contains("addEventListener('fetch'") && !sw.contains("caches."),
                "ele só trata push e clique");
    }

    @Test
    @DisplayName("A tela de ativação usa as rotas certas e só com a chave pública do servidor")
    void pushJsUsaAsRotas() throws IOException {
        String js = ler(RECURSOS.resolve("static").resolve("js").resolve("push.js"));

        for (String parte : new String[]{"/push/estado", "/push/inscrever", "/push/cancelar", "/push/teste",
                "register('/sw.js')", "userVisibleOnly: true", "Notification.requestPermission"}) {
            assertTrue(js.contains(parte), "push.js sem " + parte);
        }

        assertTrue(!js.contains("innerHTML"), "nada vindo do servidor entra como HTML");
        assertTrue(js.contains("ehDaChaveAtual(inscricao)"),
                "sem esta checagem, trocar as chaves do servidor deixaria a tela dizendo ativado sem receber nada");
    }

    @Test
    @DisplayName("Configurações tem o cartão com os três botões e carrega o push.js")
    void configuracoesTemOCartao() throws IOException {
        String html = ler(RECURSOS.resolve("templates").resolve("configuracoes.html"));

        for (String id : new String[]{"aparelho", "aparelhoTexto", "aparelhoAtivar", "aparelhoTeste", "aparelhoDesativar"}) {
            assertTrue(html.contains("id=\"" + id + "\""), "faltou o id " + id);
        }
        assertTrue(html.contains("/js/push.js"));
    }
}
