package br.com.sistemaacademico.security;

import io.javalin.http.Context;
import jakarta.servlet.http.HttpSession;

/**
 * O ciclo de vida da sessão de quem entra e sai pela tela.
 *
 * <b>Entrar:</b> a sessão que existia ANTES do login é descartada, e o login abre uma nova (com outro
 * identificador no cookie). Sem isso, valia a "fixação de sessão": quem conseguisse plantar um
 * identificador de sessão no navegador da vítima (por exemplo, num computador compartilhado) esperava
 * ela entrar e passava a usar a mesma sessão, já autenticada.
 *
 * <b>Sair:</b> a sessão é invalidada no servidor. Antes, "Sair" só abria a tela de login e a sessão
 * continuava valendo: quem usasse o mesmo navegador depois abria o painel sem senha.
 */
public final class SessaoDeLogin {

    private SessaoDeLogin() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    /** Chamar quando a senha foi aceita, ANTES de gravar qualquer dado do usuário na sessão. */
    public static void descartarSessaoAnterior(Context ctx) {
        invalidar(ctx);
    }

    /** Encerra a sessão no servidor. Sem sessão aberta, não faz nada (sair duas vezes é inofensivo). */
    public static void encerrar(Context ctx) {
        invalidar(ctx);
    }

    private static void invalidar(Context ctx) {
        HttpSession sessao = ctx.req().getSession(false);

        if (sessao != null) {
            sessao.invalidate();
        }
    }
}
