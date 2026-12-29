package br.com.sistemaacademico.config;

import io.javalin.http.Context;
import io.javalin.http.HandlerType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("Página de erro só para quem abriu no navegador")
class PaginaDeErroTest {

    private static Context pedido(HandlerType metodo, String caminho, String aceita) {
        Context ctx = mock(Context.class);
        when(ctx.method()).thenReturn(metodo);
        when(ctx.path()).thenReturn(caminho);
        when(ctx.header("Accept")).thenReturn(aceita);
        return ctx;
    }

    @Test
    @DisplayName("Navegador abrindo uma página que não existe ou que falhou: página do sistema")
    void navegador() {
        Context ctx = pedido(HandlerType.GET, "/nao-existe", "text/html,application/xhtml+xml,*/*;q=0.8");

        assertTrue(AppConfig.querPaginaDeErro(ctx, 404));
        assertTrue(AppConfig.querPaginaDeErro(ctx, 500));
    }

    @Test
    @DisplayName("API, formulário, outro método ou outro erro continuam em JSON")
    void restoContinuaEmJson() {
        assertFalse(AppConfig.querPaginaDeErro(pedido(HandlerType.GET, "/api/x", "text/html"), 404));
        assertFalse(AppConfig.querPaginaDeErro(pedido(HandlerType.GET, "/x", "application/json"), 404));
        assertFalse(AppConfig.querPaginaDeErro(pedido(HandlerType.GET, "/x", null), 404));
        assertFalse(AppConfig.querPaginaDeErro(pedido(HandlerType.POST, "/x", "text/html"), 404));
        assertFalse(AppConfig.querPaginaDeErro(pedido(HandlerType.GET, "/x", "text/html"), 400));
        assertFalse(AppConfig.querPaginaDeErro(pedido(HandlerType.GET, "/x", "text/html"), 403));
    }
}
