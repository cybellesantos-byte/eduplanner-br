package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.model.SituacaoDeAcesso;
import br.com.sistemaacademico.repository.UsuarioRepository;
import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import io.javalin.http.Context;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("FiltroAutenticacao")
class FiltroAutenticacaoTest {

    private static final Long USUARIO_ID = 7L;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private Context ctx;

    private FiltroAutenticacao filtro;

    @BeforeEach
    void criarFiltro() {
        filtro = new FiltroAutenticacao(usuarioRepository);
        lenient().when(ctx.path()).thenReturn("/api/disciplinas");
    }

    private String tokenValido() {
        return GeradorTokenJwt.gerarToken(USUARIO_ID, "ana@exemplo.com");
    }

    private void enviarNoCabecalho(String token) {
        when(ctx.header("Authorization")).thenReturn("Bearer " + token);
    }

    private void contaAtivaComSenhaAlteradaEm(Instant instante) {
        when(usuarioRepository.buscarSituacaoDeAcesso(org.mockito.ArgumentMatchers.eq(USUARIO_ID), org.mockito.ArgumentMatchers.any()))
                .thenReturn(Optional.of(new SituacaoDeAcesso(true, instante)));
    }

    @Test
    @DisplayName("Token válido de conta ativa: deixa passar e identifica o usuário")
    void tokenValidoPassa() {
        enviarNoCabecalho(tokenValido());
        contaAtivaComSenhaAlteradaEm(Instant.EPOCH);

        assertDoesNotThrow(() -> filtro.handle(ctx));

        verify(ctx).attribute("usuarioId", USUARIO_ID);
    }

    @Test
    @DisplayName("Sem token: recusa")
    void semTokenRecusa() {
        when(ctx.header("Authorization")).thenReturn(null);
        when(ctx.<String>sessionAttribute("token")).thenReturn(null);

        assertThrows(UnauthorizedException.class, () -> filtro.handle(ctx));

        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Token da sessão do navegador também vale")
    void tokenDaSessaoVale() {
        when(ctx.header("Authorization")).thenReturn(null);
        when(ctx.<String>sessionAttribute("token")).thenReturn(tokenValido());
        contaAtivaComSenhaAlteradaEm(Instant.EPOCH);

        assertDoesNotThrow(() -> filtro.handle(ctx));
    }

    @Test
    @DisplayName("Cabeçalho sem 'Bearer ': recusa")
    void cabecalhoSemBearerRecusa() {
        when(ctx.header("Authorization")).thenReturn("Basic abc123");

        assertThrows(UnauthorizedException.class, () -> filtro.handle(ctx));

        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Token assinado com outra chave: recusa antes de consultar o banco")
    void tokenFalsificadoRecusa() {
        String falso = JWT.create()
                .withIssuer("EduPlanner")
                .withSubject("7")
                .withClaim("usuarioId", USUARIO_ID)
                .withIssuedAt(Instant.now())
                .withExpiresAt(Instant.now().plusSeconds(3600))
                .sign(Algorithm.HMAC256("uma-chave-que-nao-e-a-do-sistema-123456"));

        enviarNoCabecalho(falso);

        assertThrows(UnauthorizedException.class, () -> filtro.handle(ctx));

        verifyNoInteractions(usuarioRepository);
    }

    @Test
    @DisplayName("Conta desativada: o token deixa de valer na hora")
    void contaDesativadaRecusa() {
        enviarNoCabecalho(tokenValido());
        when(usuarioRepository.buscarSituacaoDeAcesso(org.mockito.ArgumentMatchers.eq(USUARIO_ID), org.mockito.ArgumentMatchers.any()))
                .thenReturn(Optional.of(new SituacaoDeAcesso(false, Instant.EPOCH)));

        UnauthorizedException erro = assertThrows(
                UnauthorizedException.class, () -> filtro.handle(ctx));

        assertEquals(FiltroAutenticacao.MENSAGEM_SESSAO_ENCERRADA, erro.getMessage());
        verify(ctx, never()).attribute("usuarioId", USUARIO_ID);
    }

    @Test
    @DisplayName("Conta que não existe mais: recusa")
    void contaInexistenteRecusa() {
        enviarNoCabecalho(tokenValido());
        when(usuarioRepository.buscarSituacaoDeAcesso(org.mockito.ArgumentMatchers.eq(USUARIO_ID), org.mockito.ArgumentMatchers.any()))
                .thenReturn(Optional.empty());

        assertThrows(UnauthorizedException.class, () -> filtro.handle(ctx));
    }

    @Test
    @DisplayName("Token emitido ANTES da troca de senha: recusa")
    void tokenAnteriorATrocaDeSenhaRecusa() {
        enviarNoCabecalho(tokenValido());
        // A senha foi trocada daqui a uma hora, ou seja, depois da emissão do token.
        contaAtivaComSenhaAlteradaEm(Instant.now().plusSeconds(3600));

        UnauthorizedException erro = assertThrows(
                UnauthorizedException.class, () -> filtro.handle(ctx));

        assertEquals(FiltroAutenticacao.MENSAGEM_SESSAO_ENCERRADA, erro.getMessage());
    }

    @Test
    @DisplayName("Token emitido DEPOIS da troca de senha: vale")
    void tokenPosteriorATrocaDeSenhaVale() {
        enviarNoCabecalho(tokenValido());
        contaAtivaComSenhaAlteradaEm(Instant.now().minusSeconds(3600));

        assertDoesNotThrow(() -> filtro.handle(ctx));
    }

    @Test
    @DisplayName("Token emitido no mesmo segundo da troca de senha: vale (quem trocou entra de novo)")
    void tokenNoMesmoSegundoDaTrocaVale() {
        String token = tokenValido();
        Instant emitidoEm = JWT.decode(token).getIssuedAtAsInstant();

        enviarNoCabecalho(token);
        // A troca aconteceu 900 ms depois do início do segundo da emissão.
        contaAtivaComSenhaAlteradaEm(emitidoEm.plusMillis(900));

        assertDoesNotThrow(() -> filtro.handle(ctx));
    }
}
