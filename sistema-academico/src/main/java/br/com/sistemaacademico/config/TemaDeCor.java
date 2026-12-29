package br.com.sistemaacademico.config;

import br.com.sistemaacademico.enums.CorDoTema;
import br.com.sistemaacademico.enums.ModoDoTema;
import io.javalin.http.Context;
import io.javalin.http.Handler;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Set;

/**
 * Decide qual tema de cor a tela usa e o entrega aos templates (variável temaCor),
 * que o colocam no atributo data-cor do html. O CSS faz o resto.
 *
 * Duas regras:
 *
 * 1. Telas de FORA (página inicial, login, cadastro, recuperação de senha) têm sempre
 *    a cor da identidade do sistema (azul), igual para todo mundo, mesmo para quem
 *    escolheu outra cor lá dentro.
 *
 * 2. Telas de DENTRO (a área de quem está logada) usam a cor que a pessoa escolheu,
 *    guardada na conta dela. No login a cor é copiada para a sessão, e é dali que
 *    esta classe a lê (assim não há consulta ao banco a cada tela). Quem ainda não
 *    escolheu começa com azul.
 *
 * Só os seis nomes de {@link CorDoTema} são aceitos. Qualquer outro valor cai no
 * padrão de dentro. Isso também impede que um texto qualquer seja escrito dentro
 * da página.
 */
public class TemaDeCor implements Handler {

    /** A cor da identidade do sistema: telas de fora, para todo mundo. */
    public static final String IDENTIDADE = CorDoTema.IDENTIDADE.valor();

    /** A cor das telas de dentro para quem ainda não escolheu. */
    public static final String PADRAO_INTERNO = CorDoTema.PADRAO.valor();

    public static final List<String> VALIDOS = CorDoTema.valores();

    /** As telas da área logada: só nelas vale a escolha da pessoa. */
    public static final Set<String> TELAS_INTERNAS = Set.of(
            "/dashboard", "/disciplinas", "/tarefas", "/anotacoes",
            "/metas", "/progresso", "/perfil", "/configuracoes", "/busca", "/notificacoes", "/planejamento", "/cronometro",
            "/fale-conosco", "/relatos"
    );

    /** Chave, na sessão, da cor escolhida (gravada no login e quando a pessoa troca). */
    public static final String CHAVE_NA_SESSAO = "temaCor";

    /** Chave, na sessão, do modo claro/escuro (gravada no login e quando a pessoa troca). */
    public static final String CHAVE_MODO_NA_SESSAO = "temaModo";

    /** O modo das telas de fora: sempre claro. */
    public static final String MODO_IDENTIDADE = ModoDoTema.IDENTIDADE.valor();

    /** O modo das telas de dentro para quem ainda não escolheu: segue o computador. */
    public static final String MODO_PADRAO_INTERNO = ModoDoTema.PADRAO.valor();

    static final String ATRIBUTO_MODO = "temaModo";
    static final String ATRIBUTO = "temaCor";
    static final String ATRIBUTO_LISTA = "coresDoTema";

    @Override
    public void handle(@NotNull Context ctx) {
        // A lista de cores serve ao seletor (cadastro e Configurações).
        ctx.attribute(ATRIBUTO_LISTA, CorDoTema.values());

        String escolhaDaPessoa = ehTelaInterna(ctx.path())
                ? ctx.sessionAttribute(CHAVE_NA_SESSAO)
                : null;

        ctx.attribute(ATRIBUTO, paraCaminho(ctx.path(), escolhaDaPessoa));

        String modoDaPessoa = ehTelaInterna(ctx.path())
                ? ctx.sessionAttribute(CHAVE_MODO_NA_SESSAO)
                : null;

        ctx.attribute(ATRIBUTO_MODO, modoParaCaminho(ctx.path(), modoDaPessoa));
        ctx.attribute("modosDoTema", ModoDoTema.values());
    }

    /** O modo da tela em {@code caminho}: fora é sempre claro; dentro é a escolha válida ou o padrão. */
    public static String modoParaCaminho(String caminho, String pedido) {
        if (!ehTelaInterna(caminho)) {
            return MODO_IDENTIDADE;
        }

        return escolherModo(pedido);
    }

    /** O modo escolhido, se for válido; senão o padrão de dentro. */
    public static String escolherModo(String pedido) {
        if (pedido != null && ModoDoTema.valida(pedido)) {
            return pedido;
        }

        return MODO_PADRAO_INTERNO;
    }

    /** O tema da tela em {@code caminho}, dada a escolha {@code pedido} da pessoa. */
    public static String paraCaminho(String caminho, String pedido) {
        if (!ehTelaInterna(caminho)) {
            return IDENTIDADE;
        }

        return escolher(pedido);
    }

    /** A escolha da pessoa, se for válida; senão o padrão de dentro. */
    public static String escolher(String pedido) {
        if (pedido != null && CorDoTema.valida(pedido)) {
            return pedido;
        }

        return PADRAO_INTERNO;
    }

    static boolean ehTelaInterna(String caminho) {
        if (caminho == null) {
            return false;
        }

        String limpo = caminho.length() > 1 && caminho.endsWith("/")
                ? caminho.substring(0, caminho.length() - 1)
                : caminho;

        // A tela de uma disciplina (/disciplinas/7) e o Histórico também são da área logada.
        return TELAS_INTERNAS.contains(limpo) || limpo.matches("/disciplinas/([0-9]+|historico)");
    }
}