package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.config.ConfiguracaoDeSessao;
import br.com.sistemaacademico.dto.UsuarioResponse;
import br.com.sistemaacademico.exception.MuitasTentativasException;
import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.service.RecuperacaoSenhaService;
import br.com.sistemaacademico.service.UsuarioService;
import io.javalin.Javalin;
import io.javalin.rendering.template.JavalinThymeleaf;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Servidor Javalin real, com os controllers de verdade (só os serviços são de mentira). Confere o freio de
 * tentativas nos três pontos que antes eram ilimitados: errar a senha atual (perfil), criar contas e pedir link de
 * recuperação de senha. Um servidor novo por teste, para os contadores não se misturarem.
 */
@DisplayName("Freio de tentativas: senha atual, cadastro e recuperação de senha (servidor real)")
class FreioDeTentativasTest {

    private static final HttpClient cliente = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    private Javalin app;
    private String base;
    private UsuarioService usuarios;
    private RecuperacaoSenhaService recuperacao;

    @BeforeEach
    void subir() {
        usuarios = mock(UsuarioService.class);
        recuperacao = mock(RecuperacaoSenhaService.class);
        when(recuperacao.disponivel()).thenReturn(true);

        UsuarioController usuario = new UsuarioController(usuarios);
        RecuperacaoSenhaController recuperar = new RecuperacaoSenhaController(recuperacao);

        app = Javalin.create(config -> {
            config.fileRenderer(new JavalinThymeleaf());
            config.jetty.modifyServletContextHandler(ConfiguracaoDeSessao::aplicar);

            // faz de conta que o filtro de autenticação passou: a conta vem do cabeçalho X-Conta (padrão: 1)
            config.routes.before(ctx -> {
                String conta = ctx.header("X-Conta");
                ctx.attribute("usuarioId", conta == null ? 1L : Long.parseLong(conta));
            });
            // o mesmo que o sistema faz com o freio nas respostas da API
            config.routes.exception(MuitasTentativasException.class, (e, ctx) -> ctx.status(429).result(e.getMessage()));

            config.routes.post("/perfil/senha", usuario::atualizarSenhaFormulario);
            config.routes.delete("/usuarios/perfil", usuario::desativar);
            config.routes.post("/usuarios", usuario::cadastrar);
            config.routes.post("/esqueci-senha", recuperar::solicitarLink);
        });

        app.start(0);
        base = "http://localhost:" + app.port();
    }

    @AfterEach
    void parar() {
        app.stop();
    }

    private HttpResponse<String> enviar(String metodo, String caminho, String tipo, String corpo, String conta) throws Exception {
        HttpRequest.Builder pedido = HttpRequest.newBuilder(URI.create(base + caminho))
                .method(metodo, HttpRequest.BodyPublishers.ofString(corpo))
                .header("Content-Type", tipo);

        if (conta != null) {
            pedido.header("X-Conta", conta);
        }

        return cliente.send(pedido.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> trocarSenha(String conta) throws Exception {
        return enviar("POST", "/perfil/senha", "application/x-www-form-urlencoded", "senhaAtual=errada&novaSenha=Nova%40123&confirmarSenha=Nova%40123", conta);
    }

    private HttpResponse<String> desativarPelaApi(String conta) throws Exception {
        return enviar("DELETE", "/usuarios/perfil", "application/json", "{\"senhaAtual\":\"errada\"}", conta);
    }

    // ------------------------------------------------------------------ senha atual (perfil)

    @Test
    @DisplayName("Depois de 5 senhas atuais erradas, a 6ª tentativa nem chega ao serviço (formulário volta ao perfil)")
    void senhaAtualErradaTemLimite() throws Exception {
        doThrow(new UnauthorizedException("Senha atual inválida.")).when(usuarios).atualizarSenha(anyLong(), any());

        for (int i = 1; i <= 5; i++) {
            assertEquals(302, trocarSenha(null).statusCode());
        }
        verify(usuarios, times(5)).atualizarSenha(anyLong(), any());

        HttpResponse<String> barrada = trocarSenha(null);

        assertEquals(302, barrada.statusCode(), "o formulário volta ao perfil com a mensagem, não quebra");
        assertEquals("/perfil#senha", barrada.headers().firstValue("Location").orElse(null));
        verify(usuarios, times(5)).atualizarSenha(anyLong(), any());
    }

    @Test
    @DisplayName("O freio vale também na API (429) e é um só para trocar a senha e desativar a conta")
    void apiDevolve429() throws Exception {
        doThrow(new UnauthorizedException("Senha atual inválida.")).when(usuarios).atualizarSenha(anyLong(), any());
        doThrow(new UnauthorizedException("Senha atual inválida.")).when(usuarios).desativar(anyLong(), anyString());

        // 3 erros no formulário + 2 erros na API = 5 erros da mesma conta
        for (int i = 0; i < 3; i++) {
            trocarSenha(null);
        }
        desativarPelaApi(null);
        desativarPelaApi(null);

        HttpResponse<String> barrada = desativarPelaApi(null);

        assertEquals(429, barrada.statusCode());
        verify(usuarios, times(3)).atualizarSenha(anyLong(), any());
        verify(usuarios, times(2)).desativar(anyLong(), anyString());
    }

    @Test
    @DisplayName("Acertar a senha zera a contagem de erros")
    void acertarZeraAContagem() throws Exception {
        UnauthorizedException errada = new UnauthorizedException("Senha atual inválida.");
        doThrow(errada).doThrow(errada).doThrow(errada).doThrow(errada)
                .doNothing() // o 5º pedido acerta a senha
                .doThrow(errada).doThrow(errada).doThrow(errada).doThrow(errada)
                .when(usuarios).atualizarSenha(anyLong(), any());

        for (int i = 1; i <= 9; i++) {
            trocarSenha(null);
        }

        // 4 erros, 1 acerto (zera) e mais 4 erros: sem o acerto o 6º já teria sido barrado
        verify(usuarios, times(9)).atualizarSenha(anyLong(), any());
    }

    @Test
    @DisplayName("O freio é por conta: travar uma não trava as outras")
    void contasSaoIndependentes() throws Exception {
        doThrow(new UnauthorizedException("Senha atual inválida.")).when(usuarios).atualizarSenha(anyLong(), any());

        for (int i = 0; i < 6; i++) {
            trocarSenha("1");
        }
        verify(usuarios, times(5)).atualizarSenha(anyLong(), any()); // o 6º da conta 1 foi barrado

        trocarSenha("2");
        verify(usuarios, times(6)).atualizarSenha(anyLong(), any()); // a conta 2 passou
    }

    // ------------------------------------------------------------------ cadastro

    @Test
    @DisplayName("Cadastro: 5 pedidos para o mesmo e-mail e o 6º é barrado (429), sem chegar ao serviço")
    void cadastroPorEmail() throws Exception {
        when(usuarios.cadastrar(any())).thenReturn(new UsuarioResponse(7L, "Ana", "ana@exemplo.com", true));

        String json = "{\"nome\":\"Ana\",\"email\":\"ana@exemplo.com\",\"senha\":\"Senha@123\"}";

        for (int i = 1; i <= 5; i++) {
            assertEquals(201, enviar("POST", "/usuarios", "application/json", json, null).statusCode());
        }

        assertEquals(429, enviar("POST", "/usuarios", "application/json", json, null).statusCode());
        verify(usuarios, times(5)).cadastrar(any());
    }

    @Test
    @DisplayName("Cadastro: o mesmo computador cria no máximo 20 contas por janela, mesmo trocando o e-mail")
    void cadastroPorOrigem() throws Exception {
        when(usuarios.cadastrar(any())).thenReturn(new UsuarioResponse(7L, "Ana", "x@exemplo.com", true));

        for (int i = 1; i <= 20; i++) {
            String json = "{\"nome\":\"Ana\",\"email\":\"ana" + i + "@exemplo.com\",\"senha\":\"Senha@123\"}";
            assertEquals(201, enviar("POST", "/usuarios", "application/json", json, null).statusCode(), "pedido " + i);
        }

        String vigesimoPrimeiro = "{\"nome\":\"Ana\",\"email\":\"ana21@exemplo.com\",\"senha\":\"Senha@123\"}";

        assertEquals(429, enviar("POST", "/usuarios", "application/json", vigesimoPrimeiro, null).statusCode());
        verify(usuarios, times(20)).cadastrar(any());
    }

    // ------------------------------------------------------------------ esqueci a senha

    @Test
    @DisplayName("Esqueci a senha: o 6º pedido para o mesmo e-mail dá 429 com Retry-After, sem chegar ao serviço")
    void esqueciASenhaTemLimite() throws Exception {
        for (int i = 1; i <= 5; i++) {
            assertEquals(200, enviar("POST", "/esqueci-senha", "application/x-www-form-urlencoded", "email=ana%40exemplo.com", null).statusCode());
        }
        verify(recuperacao, times(5)).solicitar(anyString());

        HttpResponse<String> barrada = enviar("POST", "/esqueci-senha", "application/x-www-form-urlencoded", "email=ana%40exemplo.com", null);

        assertEquals(429, barrada.statusCode());
        assertTrue(barrada.headers().firstValue("Retry-After").isPresent(), "falta o Retry-After");
        verify(recuperacao, times(5)).solicitar(anyString());
    }

    @Test
    @DisplayName("Esqueci a senha: o freio conta o pedido exista a conta ou não (não revela quais e-mails existem)")
    void esqueciASenhaNaoRevelaContas() throws Exception {
        // o serviço responde igual para e-mail que existe e que não existe (não lança nada nos dois casos)
        for (int i = 1; i <= 5; i++) {
            enviar("POST", "/esqueci-senha", "application/x-www-form-urlencoded", "email=ninguem%40exemplo.com", null);
        }

        assertEquals(429, enviar("POST", "/esqueci-senha", "application/x-www-form-urlencoded", "email=ninguem%40exemplo.com", null).statusCode());
    }
}
