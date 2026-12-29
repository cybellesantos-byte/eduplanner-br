package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.dto.LoginRequest;
import br.com.sistemaacademico.dto.LoginResponse;
import br.com.sistemaacademico.exception.MuitasTentativasException;
import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.security.LimiteDeTentativasDeLogin;
import br.com.sistemaacademico.service.AutenticacaoService;
import io.javalin.http.Context;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("AutenticacaoController com limite de tentativas (M4)")
class AutenticacaoControllerTest {

    private final AtomicLong agora = new AtomicLong(1_000_000L);
    private AutenticacaoService servico;
    private AutenticacaoController controller;

    @BeforeEach
    void criar() {
        servico = mock(AutenticacaoService.class);
        controller = new AutenticacaoController(
                servico,
                new LimiteDeTentativasDeLogin(agora::get)
        );
    }

    private Context pedido(String ip, String email) {
        Context ctx = mock(Context.class, RETURNS_SELF);
        when(ctx.ip()).thenReturn(ip);
        when(ctx.bodyAsClass(LoginRequest.class)).thenReturn(new LoginRequest(email, "senha"));
        when(ctx.formParam("email")).thenReturn(email);
        when(ctx.formParam("senha")).thenReturn("senha");
        return ctx;
    }

    private void senhaErrada() {
        doThrow(new UnauthorizedException("Email ou senha inválidos.")).when(servico).autenticar(any());
    }

    @Test
    @DisplayName("Depois de 5 senhas erradas, o 6º pedido da API é barrado SEM nem conferir a senha")
    void apiBarraDepoisDeCincoErros() {
        senhaErrada();

        for (int i = 0; i < 5; i++) {
            assertThrows(UnauthorizedException.class,
                    () -> controller.login(pedido("1.1.1.1", "ana@exemplo.com")));
        }

        assertThrows(MuitasTentativasException.class,
                () -> controller.login(pedido("1.1.1.1", "ana@exemplo.com")));

        verify(servico, times(5)).autenticar(any());
    }

    @Test
    @DisplayName("A senha certa durante o bloqueio também é barrada")
    void senhaCertaDuranteBloqueioEBarrada() {
        senhaErrada();
        for (int i = 0; i < 5; i++) {
            assertThrows(UnauthorizedException.class,
                    () -> controller.login(pedido("1.1.1.1", "ana@exemplo.com")));
        }

        doReturn(new LoginResponse("token", 1L, "Ana")).when(servico).autenticar(any());

        assertThrows(MuitasTentativasException.class,
                () -> controller.login(pedido("1.1.1.1", "ana@exemplo.com")));
    }

    @Test
    @DisplayName("Um login correto no meio zera a contagem")
    void sucessoZeraAContagem() {
        senhaErrada();
        for (int i = 0; i < 4; i++) {
            assertThrows(UnauthorizedException.class,
                    () -> controller.login(pedido("1.1.1.1", "ana@exemplo.com")));
        }

        doReturn(new LoginResponse("token", 1L, "Ana")).when(servico).autenticar(any());
        assertDoesNotThrow(() -> controller.login(pedido("1.1.1.1", "ana@exemplo.com")));

        senhaErrada();
        for (int i = 0; i < 4; i++) {
            assertThrows(UnauthorizedException.class,
                    () -> controller.login(pedido("1.1.1.1", "ana@exemplo.com")));
        }
    }

    @Test
    @DisplayName("Pelo formulário da tela, o bloqueio mostra a mensagem com status 429 e Retry-After")
    void formularioMostraMensagemCom429() {
        senhaErrada();
        for (int i = 0; i < 5; i++) {
            controller.loginFormulario(pedido("1.1.1.1", "ana@exemplo.com"));
        }

        Context ctx = pedido("1.1.1.1", "ana@exemplo.com");
        controller.loginFormulario(ctx);

        verify(ctx).status(429);
        verify(ctx).header(eq("Retry-After"), any());
        verify(servico, times(5)).autenticar(any());
        verify(ctx, never()).redirect("/dashboard");
    }

    @Test
    @DisplayName("O erro de login 'normal' continua 401 e não revela nada do limite")
    void primeiroErroContinua401() {
        senhaErrada();

        Context ctx = pedido("1.1.1.1", "ana@exemplo.com");
        controller.loginFormulario(ctx);

        verify(ctx).status(401);
        verify(ctx, never()).header(eq("Retry-After"), any());
    }
}