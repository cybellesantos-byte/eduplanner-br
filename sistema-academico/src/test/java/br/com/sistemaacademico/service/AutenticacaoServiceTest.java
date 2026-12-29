package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.LoginRequest;
import br.com.sistemaacademico.dto.LoginResponse;
import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.model.Usuario;
import br.com.sistemaacademico.repository.UsuarioRepository;
import br.com.sistemaacademico.security.CodificadorSenha;
import br.com.sistemaacademico.security.TokenService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Testes unitários do AutenticacaoService")
class AutenticacaoServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private TokenService tokenService;

    @InjectMocks
    private AutenticacaoService autenticacaoService;

    private static final Long USUARIO_ID = 1L;
    private static final String NOME = "Maria José";
    private static final String EMAIL = "maria@email.com";
    private static final String SENHA = "Senha@123";
    private static final String TOKEN = "token-jwt-teste";

    @Test
    @DisplayName("Deve autenticar usuário quando credenciais forem válidas")
    void deveAutenticarUsuarioQuandoCredenciaisForemValidas() {

        Usuario usuario = criarUsuarioAtivo();

        when(usuarioRepository.buscarPorEmail(EMAIL))
                .thenReturn(Optional.of(usuario));

        when(tokenService.gerarToken(USUARIO_ID, EMAIL))
                .thenReturn(TOKEN);

        LoginResponse response = autenticacaoService.autenticar(
                criarLoginRequest(EMAIL, SENHA)
        );

        assertEquals(TOKEN, response.getToken());
        assertEquals(USUARIO_ID, response.getUsuarioId());
        assertEquals(NOME, response.getNome());

        verify(usuarioRepository,
                times(1)).buscarPorEmail(EMAIL);

        verify(tokenService,
                times(1)).gerarToken(USUARIO_ID, EMAIL);
    }

    @Test
    @DisplayName("Deve normalizar email antes de buscar usuário")
    void deveNormalizarEmailAntesDeBuscarUsuario() {

        Usuario usuario = criarUsuarioAtivo();

        when(usuarioRepository.buscarPorEmail(EMAIL))
                .thenReturn(Optional.of(usuario));

        when(tokenService.gerarToken(USUARIO_ID, EMAIL))
                .thenReturn(TOKEN);

        autenticacaoService.autenticar(
                criarLoginRequest(" MARIA@EMAIL.COM ", SENHA)
        );

        verify(usuarioRepository,
                times(1)).buscarPorEmail(EMAIL);

        verify(tokenService,
                times(1)).gerarToken(USUARIO_ID, EMAIL);
    }

    @Test
    @DisplayName("Deve lançar UnauthorizedException quando email não estiver cadastrado")
    void deveLancarUnauthorizedExceptionQuandoEmailNaoEstiverCadastrado() {

        when(usuarioRepository.buscarPorEmail(EMAIL))
                .thenReturn(Optional.empty());

        UnauthorizedException exception = assertThrows(
                UnauthorizedException.class,
                () -> autenticacaoService.autenticar(
                        criarLoginRequest(EMAIL, SENHA)
                )
        );

        assertEquals("Email ou senha inválidos.",
                exception.getMessage());

        verify(usuarioRepository,
                times(1)).buscarPorEmail(EMAIL);

        verifyNoInteractions(tokenService);
    }

    @Test
    @DisplayName("Deve lançar UnauthorizedException quando senha estiver incorreta")
    void deveLancarUnauthorizedExceptionQuandoSenhaEstiverIncorreta() {

        Usuario usuario = criarUsuarioAtivo();

        when(usuarioRepository.buscarPorEmail(EMAIL))
                .thenReturn(Optional.of(usuario));

        UnauthorizedException exception = assertThrows(
                UnauthorizedException.class,
                () -> autenticacaoService.autenticar(
                        criarLoginRequest(EMAIL, "SenhaErrada@123")
                )
        );

        assertEquals("Email ou senha inválidos.",
                exception.getMessage());

        verify(usuarioRepository,
                times(1)).buscarPorEmail(EMAIL);

        verifyNoInteractions(tokenService);
    }

    @Test
    @DisplayName("Conta inativa responde igual a senha errada: não revela que a conta existe")
    void contaInativaNaoRevelaQueExiste() {

        Usuario usuario = criarUsuarioInativo();

        when(usuarioRepository.buscarPorEmail(EMAIL))
                .thenReturn(Optional.of(usuario));

        // Mesmo com a senha CERTA, a mensagem é a genérica.
        UnauthorizedException exception = assertThrows(
                UnauthorizedException.class,
                () -> autenticacaoService.autenticar(
                        criarLoginRequest(EMAIL, SENHA)
                )
        );

        assertEquals("Email ou senha inválidos.",
                exception.getMessage());

        verify(usuarioRepository,
                times(1)).buscarPorEmail(EMAIL);

        verifyNoInteractions(tokenService);
    }

    @Test
    @DisplayName("Conta inativa com senha errada: a mesma mensagem")
    void contaInativaComSenhaErrada() {

        when(usuarioRepository.buscarPorEmail(EMAIL))
                .thenReturn(Optional.of(criarUsuarioInativo()));

        UnauthorizedException exception = assertThrows(
                UnauthorizedException.class,
                () -> autenticacaoService.autenticar(
                        criarLoginRequest(EMAIL, "SenhaErrada@123")
                )
        );

        assertEquals("Email ou senha inválidos.",
                exception.getMessage());
    }

    @Test
    @DisplayName("Senha maior que o limite do BCrypt é recusada, sem erro interno")
    void senhaMuitoLongaNaoCausaErro() {

        when(usuarioRepository.buscarPorEmail(EMAIL))
                .thenReturn(Optional.of(criarUsuarioAtivo()));

        UnauthorizedException exception = assertThrows(
                UnauthorizedException.class,
                () -> autenticacaoService.autenticar(
                        criarLoginRequest(EMAIL, "Aa1@".repeat(26))
                )
        );

        assertEquals("Email ou senha inválidos.",
                exception.getMessage());
    }

    @Test
    @DisplayName("Deve lançar UnauthorizedException quando request for nulo")
    void deveLancarUnauthorizedExceptionQuandoRequestForNulo() {

        UnauthorizedException exception = assertThrows(
                UnauthorizedException.class,
                () -> autenticacaoService.autenticar(null)
        );

        assertEquals("Email ou senha inválidos.",
                exception.getMessage());

        verifyNoInteractions(usuarioRepository);
        verifyNoInteractions(tokenService);
    }

    @Test
    @DisplayName("Deve lançar UnauthorizedException quando email for vazio")
    void deveLancarUnauthorizedExceptionQuandoEmailForVazio() {

        UnauthorizedException exception = assertThrows(
                UnauthorizedException.class,
                () -> autenticacaoService.autenticar(
                        criarLoginRequest("", SENHA)
                )
        );

        assertEquals("Email ou senha inválidos.",
                exception.getMessage());

        verifyNoInteractions(usuarioRepository);
        verifyNoInteractions(tokenService);
    }

    @Test
    @DisplayName("Deve lançar UnauthorizedException quando senha for vazia")
    void deveLancarUnauthorizedExceptionQuandoSenhaForVazia() {

        UnauthorizedException exception = assertThrows(
                UnauthorizedException.class,
                () -> autenticacaoService.autenticar(
                        criarLoginRequest(EMAIL, "")
                )
        );

        assertEquals("Email ou senha inválidos.",
                exception.getMessage());

        verifyNoInteractions(usuarioRepository);
        verifyNoInteractions(tokenService);
    }

    private LoginRequest criarLoginRequest(String email, String senha) {
        return new LoginRequest(email, senha);
    }

    private Usuario criarUsuarioAtivo() {
        return criarUsuario(true);
    }

    private Usuario criarUsuarioInativo() {
        return criarUsuario(false);
    }

    private Usuario criarUsuario(boolean ativo) {
        return new Usuario(
                USUARIO_ID,
                NOME,
                EMAIL,
                CodificadorSenha.gerarHash(SENHA),
                ativo,
                LocalDateTime.now(),
                LocalDateTime.now()
        );
    }

    @Test
    void loginComHashAntigoRegravaComOCustoNovo() {
        String antigo = at.favre.lib.crypto.bcrypt.BCrypt.withDefaults().hashToString(12, SENHA.toCharArray());
        Usuario usuario = new Usuario(
                USUARIO_ID, NOME, EMAIL, antigo, true, LocalDateTime.now(), LocalDateTime.now());
        when(usuarioRepository.buscarPorEmail(EMAIL)).thenReturn(java.util.Optional.of(usuario));

        autenticacaoService.autenticar(new LoginRequest(EMAIL, SENHA));

        verify(usuarioRepository).atualizarHash(
                eq(USUARIO_ID),
                eq(antigo),
                argThat(novo -> !CodificadorSenha.precisaAtualizar(novo)
                        && CodificadorSenha.verificar(SENHA, novo)));
    }
}
