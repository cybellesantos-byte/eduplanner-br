package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.ForbiddenException;
import io.javalin.http.Context;
import io.javalin.http.Handler;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.Set;

/**
 * Proteção contra CSRF (requisição forjada entre sites).
 *
 * O ataque: o usuário está logado no EduPlanner (o navegador guarda o cookie de
 * sessão). Ele abre um site malicioso, que tem um formulário escondido apontando
 * para o EduPlanner, por exemplo "apagar disciplina". O navegador envia o pedido
 * COM o cookie do usuário, e o sistema não sabe que o clique veio de outro site.
 *
 * A defesa: todo pedido que altera dados (POST, PUT, PATCH, DELETE) precisa ter
 * vindo do próprio sistema. O navegador informa de onde o pedido saiu no
 * cabeçalho Origin (e, em navegadores modernos, em Sec-Fetch-Site), e um site
 * malicioso não consegue alterar esses cabeçalhos. Pedidos de outro site são
 * recusados com 403.
 *
 * Pedidos com "Authorization: Bearer" não usam cookie, então não podem ser
 * forjados por outro site: passam direto, como os de programas (curl, Postman)
 * que não mandam Origin.
 *
 * O cookie de sessão também é SameSite=Lax (ver Application), uma segunda
 * barreira: o navegador nem anexa o cookie em POSTs vindos de outro site.
 */
public class ProtecaoContraRequisicaoDeOutroSite implements Handler {

    private static final Logger logger =
            LoggerFactory.getLogger(ProtecaoContraRequisicaoDeOutroSite.class);

    private static final Set<String> METODOS_SEGUROS =
            Set.of("GET", "HEAD", "OPTIONS");

    static final String MENSAGEM =
            "Requisição recusada: ela não veio deste site.";

    @Override
    public void handle(@NotNull Context ctx) {
        boolean permitida = origemPermitida(
                ctx.method().name(),
                ctx.header("Authorization"),
                ctx.header("Origin"),
                ctx.header("Sec-Fetch-Site"),
                ctx.header("Host")
        );

        if (!permitida) {
            // Cabeçalhos de rede (não são dados pessoais): ajudam quem opera o
            // sistema a entender por que um pedido legítimo foi recusado.
            logger.warn(
                    "Requisição de outro site recusada. Metodo={}, Rota={}, Origin={}, Host={}, SecFetchSite={}",
                    ctx.method(),
                    ctx.path(),
                    ctx.header("Origin"),
                    ctx.header("Host"),
                    ctx.header("Sec-Fetch-Site")
            );

            throw new ForbiddenException(MENSAGEM);
        }
    }

    static boolean origemPermitida(
            String metodo,
            String authorization,
            String origin,
            String secFetchSite,
            String host
    ) {
        if (METODOS_SEGUROS.contains(metodo)) {
            return true;
        }

        if (authorization != null && !authorization.isBlank()) {
            return true;
        }

        if (origin != null && !origin.equals("null")) {
            return origemIgualAoHost(origin, host);
        }

        // Sem Origin, ou com Origin "null": um navegador moderno informa de onde
        // veio em Sec-Fetch-Site. (O Origin "null" aparece também em formulários
        // legítimos do próprio site quando a política de Referrer é muito
        // restritiva; por isso ele sozinho não basta para recusar.)
        if (secFetchSite != null) {
            return secFetchSite.equals("same-origin")
                    || secFetchSite.equals("none");
        }

        // Origin "null" sem Sec-Fetch-Site: não dá para saber de onde veio.
        if (origin != null) {
            return false;
        }

        // Nem Origin nem Sec-Fetch-Site: não é um navegador moderno enviando
        // pedido de outro site (eles sempre mandam um dos dois). É um programa.
        return true;
    }

    private static boolean origemIgualAoHost(String origin, String host) {
        if (host == null || host.isBlank()) {
            return false;
        }

        try {
            String autoridade = URI.create(origin).getAuthority();

            return autoridade != null
                    && autoridade.equalsIgnoreCase(host.trim());

        } catch (IllegalArgumentException e) {
            // "null" (iframe isolado) e valores malformados caem aqui.
            return false;
        }
    }
}
