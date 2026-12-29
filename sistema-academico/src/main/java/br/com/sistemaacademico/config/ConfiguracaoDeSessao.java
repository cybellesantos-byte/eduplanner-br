package br.com.sistemaacademico.config;

import jakarta.servlet.SessionTrackingMode;
import org.eclipse.jetty.http.HttpCookie;
import org.eclipse.jetty.ee10.servlet.SessionHandler;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;

import java.util.EnumSet;

/**
 * Como o servidor guarda a sessão de quem fez login.
 *
 * - SÓ por cookie. Por padrão o servidor também aceita o id da sessão no próprio
 *   ENDEREÇO (";jsessionid=..."). Na primeira visita, antes de existir cookie, o
 *   Thymeleaf colocava esse trecho nos endereços do CSS e das imagens; o servidor
 *   não os reconhecia (404) e a tela de login aparecia quebrada. Além disso, id de
 *   sessão em endereço vaza em logs e no histórico, e quem copia o link entra na
 *   conta de outra pessoa.
 * - HttpOnly: o JavaScript da página não consegue ler o cookie.
 * - SameSite=Lax: o navegador não envia o cookie em pedidos que partem de outro
 *   site (segunda barreira contra CSRF).
 */
public final class ConfiguracaoDeSessao {

    private ConfiguracaoDeSessao() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static void aplicar(ServletContextHandler contexto) {
        SessionHandler sessoes = contexto.getSessionHandler();

        sessoes.setHttpOnly(true);
        // No Render o sistema recebe HTTP do intermediário, mas o visitante está em HTTPS: marca o cookie na mão.
        if (Hospedagem.noRender()) {
            sessoes.getSessionCookieConfig().setSecure(true);
        }
        sessoes.setSameSite(HttpCookie.SameSite.LAX);
        sessoes.setSessionTrackingModes(EnumSet.of(SessionTrackingMode.COOKIE));
    }
}