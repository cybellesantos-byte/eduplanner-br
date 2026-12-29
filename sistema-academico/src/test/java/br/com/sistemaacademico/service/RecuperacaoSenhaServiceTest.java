package br.com.sistemaacademico.service;

import br.com.sistemaacademico.email.EmailException;
import br.com.sistemaacademico.email.EnviadorEmail;
import br.com.sistemaacademico.exception.ValidationException;
import br.com.sistemaacademico.model.Usuario;
import br.com.sistemaacademico.repository.TokenRecuperacaoSenhaRepository;
import br.com.sistemaacademico.repository.UsuarioRepository;
import br.com.sistemaacademico.security.CodificadorSenha;
import br.com.sistemaacademico.security.GeradorTokenRecuperacao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RecuperacaoSenhaService")
class RecuperacaoSenhaServiceTest {

    private static final String URL_BASE = "https://eduplanner.exemplo.com";
    private static final String SENHA_FORTE = "NovaSenha@123";

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private TokenRecuperacaoSenhaRepository tokenRepository;

    @Mock
    private EnviadorEmail enviadorEmail;

    private RecuperacaoSenhaService service;

    @BeforeEach
    void criarServico() {
        // Executor que roda na hora, para o teste não depender de threads.
        service = new RecuperacaoSenhaService(
                usuarioRepository,
                tokenRepository,
                enviadorEmail,
                URL_BASE,
                Runnable::run
        );
    }

    private Usuario usuario(boolean ativo) {
        return new Usuario(
                7L, "Ana", "ana@exemplo.com", "hash",
                ativo, LocalDateTime.now(), LocalDateTime.now()
        );
    }

    private void emailDisponivel() {
        when(enviadorEmail.disponivel()).thenReturn(true);
    }

    // ------------------------------------------------------------------
    // solicitar
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Conta existente: cria o token e envia o link por e-mail")
    void contaExistenteRecebeLink() {
        emailDisponivel();
        when(usuarioRepository.buscarPorEmail("ana@exemplo.com"))
                .thenReturn(Optional.of(usuario(true)));
        when(tokenRepository.contarCriadosNosUltimosSegundos(eq(7L), anyLong()))
                .thenReturn(0L);

        service.solicitar("ana@exemplo.com");

        ArgumentCaptor<String> hashGravado = ArgumentCaptor.forClass(String.class);
        verify(tokenRepository).criar(
                eq(7L),
                hashGravado.capture(),
                eq(RecuperacaoSenhaService.VALIDADE_EM_SEGUNDOS)
        );

        ArgumentCaptor<String> texto = ArgumentCaptor.forClass(String.class);
        verify(enviadorEmail).enviar(
                eq("ana@exemplo.com"),
                eq(RecuperacaoSenhaService.ASSUNTO),
                texto.capture()
        );

        // O e-mail leva o token; o banco recebe só o HASH dele.
        String linhaDoLink = texto.getValue().lines()
                .filter(l -> l.startsWith(URL_BASE + "/redefinir-senha?token="))
                .findFirst()
                .orElseThrow();
        String token = linhaDoLink.substring(
                (URL_BASE + "/redefinir-senha?token=").length()
        );

        assertEquals(GeradorTokenRecuperacao.hash(token), hashGravado.getValue());
        assertFalse(texto.getValue().contains(hashGravado.getValue()));
        assertTrue(texto.getValue().contains("30 minutos"));
    }

    @Test
    @DisplayName("Conta inexistente: não cria token, não envia e-mail e não dá erro")
    void contaInexistenteNaoFazNada() {
        emailDisponivel();
        when(usuarioRepository.buscarPorEmail("ninguem@exemplo.com"))
                .thenReturn(Optional.empty());

        assertDoesNotThrow(() -> service.solicitar("ninguem@exemplo.com"));

        verifyNoInteractions(tokenRepository);
        verify(enviadorEmail, never()).enviar(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Conta desativada: RECEBE o link (é por ele que a pessoa volta)")
    void contaDesativadaRecebeLink() {
        emailDisponivel();
        when(usuarioRepository.buscarPorEmail("ana@exemplo.com"))
                .thenReturn(Optional.of(usuario(false)));

        service.solicitar("ana@exemplo.com");

        verify(tokenRepository).criar(eq(7L), anyString(), anyLong());
        verify(enviadorEmail).enviar(eq("ana@exemplo.com"), anyString(), anyString());
    }

    @Test
    @DisplayName("Passou do limite de pedidos por hora: ignora em silêncio")
    void limiteDePedidosPorHora() {
        emailDisponivel();
        when(usuarioRepository.buscarPorEmail("ana@exemplo.com"))
                .thenReturn(Optional.of(usuario(true)));
        when(tokenRepository.contarCriadosNosUltimosSegundos(
                7L, RecuperacaoSenhaService.JANELA_DO_LIMITE_EM_SEGUNDOS))
                .thenReturn((long) RecuperacaoSenhaService.LIMITE_DE_PEDIDOS_NA_JANELA);

        assertDoesNotThrow(() -> service.solicitar("ana@exemplo.com"));

        verify(tokenRepository, never()).criar(anyLong(), anyString(), anyLong());
        verify(enviadorEmail, never()).enviar(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Logo abaixo do limite ainda envia")
    void abaixoDoLimiteAindaEnvia() {
        emailDisponivel();
        when(usuarioRepository.buscarPorEmail("ana@exemplo.com"))
                .thenReturn(Optional.of(usuario(true)));
        when(tokenRepository.contarCriadosNosUltimosSegundos(eq(7L), anyLong()))
                .thenReturn((long) RecuperacaoSenhaService.LIMITE_DE_PEDIDOS_NA_JANELA - 1);

        service.solicitar("ana@exemplo.com");

        verify(enviadorEmail).enviar(eq("ana@exemplo.com"), anyString(), anyString());
    }

    @Test
    @DisplayName("O e-mail digitado é normalizado (espaços e maiúsculas)")
    void normalizaOEmail() {
        emailDisponivel();
        when(usuarioRepository.buscarPorEmail("ana@exemplo.com"))
                .thenReturn(Optional.empty());

        service.solicitar("  ANA@Exemplo.COM ");

        verify(usuarioRepository).buscarPorEmail("ana@exemplo.com");
    }

    @Test
    @DisplayName("Texto sem @ nem chega a consultar o banco")
    void textoSemArrobaNaoConsultaOBanco() {
        emailDisponivel();

        assertDoesNotThrow(() -> service.solicitar("isso-nao-e-email"));

        verifyNoInteractions(usuarioRepository);
        verifyNoInteractions(tokenRepository);
    }

    @Test
    @DisplayName("E-mail em branco pede para informar o e-mail")
    void emailEmBranco() {
        emailDisponivel();

        assertThrows(ValidationException.class, () -> service.solicitar("  "));
        assertThrows(ValidationException.class, () -> service.solicitar(null));
    }

    @Test
    @DisplayName("Sem servidor de e-mail, a recuperação não funciona")
    void semServidorDeEmail() {
        when(enviadorEmail.disponivel()).thenReturn(false);

        assertFalse(service.disponivel());
        assertThrows(IllegalStateException.class,
                () -> service.solicitar("ana@exemplo.com"));

        verifyNoInteractions(usuarioRepository);
        verifyNoInteractions(tokenRepository);
    }

    @Test
    @DisplayName("Falha no envio não derruba o pedido nem revela nada")
    void falhaNoEnvioNaoPropaga() {
        emailDisponivel();
        when(usuarioRepository.buscarPorEmail("ana@exemplo.com"))
                .thenReturn(Optional.of(usuario(true)));
        when(tokenRepository.contarCriadosNosUltimosSegundos(eq(7L), anyLong()))
                .thenReturn(0L);
        org.mockito.Mockito.doThrow(new EmailException("servidor fora do ar"))
                .when(enviadorEmail).enviar(anyString(), anyString(), anyString());

        assertDoesNotThrow(() -> service.solicitar("ana@exemplo.com"));
    }

    // ------------------------------------------------------------------
    // linkValido
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Token vazio ou nulo nunca é válido e nem consulta o banco")
    void tokenVazioNaoEValido() {
        assertFalse(service.linkValido(null));
        assertFalse(service.linkValido("  "));

        verifyNoInteractions(tokenRepository);
    }

    @Test
    @DisplayName("A validade é consultada pelo hash, não pelo token")
    void validadeConsultaPeloHash() {
        when(tokenRepository.estaValido(GeradorTokenRecuperacao.hash("meu-token")))
                .thenReturn(true);

        assertTrue(service.linkValido("meu-token"));
    }

    // ------------------------------------------------------------------
    // redefinirSenha
    // ------------------------------------------------------------------

    private void linkVale(String token) {
        when(tokenRepository.estaValido(GeradorTokenRecuperacao.hash(token)))
                .thenReturn(true);
    }

    @Test
    @DisplayName("Link válido e senha boa: grava a senha como hash BCrypt")
    void redefineComSucesso() {
        linkVale("tok");
        when(tokenRepository.redefinirSenha(
                eq(GeradorTokenRecuperacao.hash("tok")), anyString()))
                .thenReturn(true);

        service.redefinirSenha("tok", SENHA_FORTE, SENHA_FORTE);

        ArgumentCaptor<String> hashDaSenha = ArgumentCaptor.forClass(String.class);
        verify(tokenRepository).redefinirSenha(
                eq(GeradorTokenRecuperacao.hash("tok")),
                hashDaSenha.capture()
        );

        assertFalse(hashDaSenha.getValue().contains(SENHA_FORTE));
        assertTrue(CodificadorSenha.verificar(SENHA_FORTE, hashDaSenha.getValue()));
    }

    @Test
    @DisplayName("Link inválido ou vencido: recusa e não grava nada")
    void linkInvalidoNaoGrava() {
        when(tokenRepository.estaValido(anyString())).thenReturn(false);

        ValidationException erro = assertThrows(
                ValidationException.class,
                () -> service.redefinirSenha("tok", SENHA_FORTE, SENHA_FORTE)
        );

        assertEquals(RecuperacaoSenhaService.MENSAGEM_LINK_INVALIDO, erro.getMessage());
        verify(tokenRepository, never()).redefinirSenha(anyString(), anyString());
    }

    @Test
    @DisplayName("Senha fraca é recusada ANTES de gastar o link")
    void senhaFracaNaoGastaOLink() {
        linkVale("tok");

        assertThrows(
                ValidationException.class,
                () -> service.redefinirSenha("tok", "fraca", "fraca")
        );

        verify(tokenRepository, never()).redefinirSenha(anyString(), anyString());
    }

    @Test
    @DisplayName("Confirmação diferente é recusada ANTES de gastar o link")
    void confirmacaoDiferenteNaoGastaOLink() {
        linkVale("tok");

        ValidationException erro = assertThrows(
                ValidationException.class,
                () -> service.redefinirSenha("tok", SENHA_FORTE, "OutraSenha@123")
        );

        assertEquals("A confirmação da senha não confere.", erro.getMessage());
        verify(tokenRepository, never()).redefinirSenha(anyString(), anyString());
    }

    @Test
    @DisplayName("Se o link foi gasto entre a conferência e a troca, recusa")
    void linkGastoNoMeioDoCaminho() {
        linkVale("tok");
        when(tokenRepository.redefinirSenha(anyString(), anyString()))
                .thenReturn(false);

        ValidationException erro = assertThrows(
                ValidationException.class,
                () -> service.redefinirSenha("tok", SENHA_FORTE, SENHA_FORTE)
        );

        assertEquals(RecuperacaoSenhaService.MENSAGEM_LINK_INVALIDO, erro.getMessage());
    }

    @Test
    @DisplayName("Token em branco é tratado como link inválido")
    void tokenEmBranco() {
        assertThrows(
                ValidationException.class,
                () -> service.redefinirSenha("", SENHA_FORTE, SENHA_FORTE)
        );
    }
}
