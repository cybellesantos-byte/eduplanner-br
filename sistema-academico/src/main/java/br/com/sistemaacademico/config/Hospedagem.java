package br.com.sistemaacademico.config;

/** Diz se o sistema está rodando no Render, que define a variável {@code RENDER} em todo serviço. */
public final class Hospedagem {

    private Hospedagem() {
    }

    /** No Render, todo acesso chega por HTTPS e passa pelo Cloudflare. */
    public static boolean noRender() {
        return "true".equalsIgnoreCase(System.getenv("RENDER"));
    }
}
