package br.com.sistemaacademico.security;

import io.javalin.http.Context;
import io.javalin.http.Handler;
import org.jetbrains.annotations.NotNull;

/**
 * Coloca em TODA resposta os cabeçalhos que pedem ao navegador para ser mais
 * rígido. Eles não corrigem bugs: são cintos de segurança caso algum bug exista.
 *
 * - Content-Security-Policy: diz de onde a página pode carregar scripts, estilos
 *   e fontes. Se alguém conseguir injetar um {@code <script>} num texto salvo, o
 *   navegador se recusa a executá-lo (só roda script do próprio sistema).
 * - X-Frame-Options / frame-ancestors: impedem que outro site coloque o sistema
 *   dentro de um quadro invisível para enganar o clique (clickjacking).
 * - X-Content-Type-Options: o navegador não "adivinha" que um arquivo é outra
 *   coisa além do que o sistema declarou.
 * - Referrer-Policy: não envia o endereço de origem para outros sites (só o
 *   próprio sistema recebe). Não usar "no-referrer" aqui: ele faz o navegador
 *   mandar "Origin: null" nos formulários, e a proteção CSRF não os reconheceria.
 * - Cache-Control: no-store: páginas com dados pessoais não ficam guardadas no
 *   navegador (o botão "voltar" após sair não reabre a sessão).
 * - Strict-Transport-Security: só quando a conexão já é HTTPS.
 */
public class CabecalhosDeSeguranca implements Handler {

    // Só o que as telas realmente usam: o próprio sistema, as fontes do Google e
    // os ícones/estilos do jsDelivr. Estilos inline continuam permitidos porque
    // as telas atuais usam atributos style; scripts inline NÃO são permitidos.
    static final String POLITICA_DE_CONTEUDO = String.join("; ",
            "default-src 'self'",
            "script-src 'self'",
            "style-src 'self' 'unsafe-inline' https://fonts.googleapis.com https://cdn.jsdelivr.net",
            "font-src 'self' https://fonts.gstatic.com https://cdn.jsdelivr.net",
            "img-src 'self' data:",
            "connect-src 'self'",
            "object-src 'none'",
            "base-uri 'self'",
            "form-action 'self'",
            "frame-ancestors 'none'"
    );

    @Override
    public void handle(@NotNull Context ctx) {
        ctx.header("Content-Security-Policy", POLITICA_DE_CONTEUDO);
        ctx.header("X-Frame-Options", "DENY");
        ctx.header("X-Content-Type-Options", "nosniff");
        ctx.header("Referrer-Policy", "same-origin");
        ctx.header("Permissions-Policy", "camera=(), microphone=(), geolocation=()");
        ctx.header("Cache-Control", "no-store");

        // atrás do intermediário da hospedagem, quem diz que a conexão é HTTPS é o X-Forwarded-Proto
        if (ctx.req().isSecure() || "https".equalsIgnoreCase(ctx.header("X-Forwarded-Proto"))) {
            ctx.header(
                    "Strict-Transport-Security",
                    "max-age=31536000; includeSubDomains"
            );
        }
    }
}
