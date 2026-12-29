package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.LoginRequest;
import br.com.sistemaacademico.dto.UsuarioRequest;
import br.com.sistemaacademico.exception.ConflictException;
import br.com.sistemaacademico.exception.UnauthorizedException;
import br.com.sistemaacademico.model.Usuario;
import br.com.sistemaacademico.repository.UsuarioRepository;
import br.com.sistemaacademico.security.CodificadorSenha;
import br.com.sistemaacademico.security.JwtTokenService;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * M5: o log não pode guardar e-mail nem senha. Arquivos de log costumam ser
 * copiados, enviados a terceiros e guardados por muito tempo, e dado pessoal ali
 * vira um problema (LGPD).
 */
@DisplayName("Logs sem dados pessoais (M5)")
class LogsSemDadosPessoaisTest {

    private static final String EMAIL = "pessoa.secreta@exemplo.com";
    private static final String SENHA = "SenhaForte@123";

    private final Logger raiz = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
    private final ListAppender<ILoggingEvent> registro = new ListAppender<>();
    private Level nivelOriginal;

    private UsuarioRepository repositorio;

    @BeforeEach
    void capturarLogs() {
        nivelOriginal = raiz.getLevel();
        raiz.setLevel(Level.TRACE);
        registro.start();
        raiz.addAppender(registro);

        repositorio = mock(UsuarioRepository.class);
    }

    @AfterEach
    void soltarLogs() {
        raiz.detachAppender(registro);
        raiz.setLevel(nivelOriginal);
    }

    private void conferirQueNadaPessoalFoiRegistrado() {
        assertFalse(registro.list.isEmpty(), "o teste não capturou nenhum log");

        for (ILoggingEvent evento : registro.list) {
            String texto = evento.getFormattedMessage();

            assertFalse(texto.toLowerCase().contains(EMAIL), "e-mail no log: " + texto);
            assertFalse(texto.contains(SENHA), "senha no log: " + texto);
        }
    }

    private Usuario usuario(Long id, String email) {
        return new Usuario(
                id, "Pessoa", email, CodificadorSenha.gerarHash(SENHA), true,
                LocalDateTime.now(), LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("Cadastro com e-mail já usado (conflito) não registra o e-mail")
    void cadastroComEmailDuplicado() {
        when(repositorio.existePorEmail(EMAIL)).thenReturn(true);

        assertThrows(
                ConflictException.class,
                () -> new UsuarioService(repositorio)
                        .cadastrar(new UsuarioRequest("Pessoa", EMAIL, SENHA))
        );

        conferirQueNadaPessoalFoiRegistrado();
    }

    @Test
    @DisplayName("Cadastro bem-sucedido não registra e-mail nem senha")
    void cadastroComSucesso() {
        when(repositorio.existePorEmail(EMAIL)).thenReturn(false);
        when(repositorio.salvar(any(Usuario.class))).thenReturn(usuario(1L, EMAIL));

        new UsuarioService(repositorio)
                .cadastrar(new UsuarioRequest("Pessoa", EMAIL, SENHA));

        conferirQueNadaPessoalFoiRegistrado();
    }

    @Test
    @DisplayName("Troca de e-mail para um já usado (conflito) não registra o e-mail")
    void atualizacaoComEmailDuplicado() {
        when(repositorio.buscarPorId(1L)).thenReturn(Optional.of(usuario(1L, "antigo@exemplo.com")));
        when(repositorio.existePorEmail(EMAIL)).thenReturn(true);

        // trocar o e-mail exige a senha atual (a da conta, que é SENHA)
        UsuarioRequest pedido = new UsuarioRequest("Pessoa", EMAIL, null);
        pedido.setSenhaAtual(SENHA);

        assertThrows(
                ConflictException.class,
                () -> new UsuarioService(repositorio).atualizar(1L, pedido)
        );

        conferirQueNadaPessoalFoiRegistrado();
    }

    @Test
    @DisplayName("Troca de e-mail com a senha atual errada não registra o e-mail nem a senha digitada")
    void atualizacaoComSenhaErrada() {
        when(repositorio.buscarPorId(1L)).thenReturn(Optional.of(usuario(1L, "antigo@exemplo.com")));

        UsuarioRequest pedido = new UsuarioRequest("Pessoa", EMAIL, null);
        pedido.setSenhaAtual("OutraSenha@999");

        assertThrows(
                UnauthorizedException.class,
                () -> new UsuarioService(repositorio).atualizar(1L, pedido)
        );

        conferirQueNadaPessoalFoiRegistrado();
    }

    @Test
    @DisplayName("Login recusado (e-mail inexistente ou senha errada) não registra o e-mail digitado")
    void loginRecusado() {
        AutenticacaoService autenticacao =
                new AutenticacaoService(repositorio, new JwtTokenService());

        // e-mail inexistente
        when(repositorio.buscarPorEmail(EMAIL)).thenReturn(Optional.empty());
        assertThrows(UnauthorizedException.class,
                () -> autenticacao.autenticar(new LoginRequest(EMAIL, SENHA)));

        // senha errada
        when(repositorio.buscarPorEmail(EMAIL)).thenReturn(Optional.of(usuario(2L, EMAIL)));
        assertThrows(UnauthorizedException.class,
                () -> autenticacao.autenticar(new LoginRequest(EMAIL, "OutraSenha@999")));

        conferirQueNadaPessoalFoiRegistrado();
    }

    @Test
    @DisplayName("Controle: o teste enxerga o e-mail se ele for registrado (o teste não é cego)")
    void controleDoProprioTeste() {
        LoggerFactory.getLogger("controle").info("Email={}", EMAIL);

        assertTrue(
                registro.list.stream().anyMatch(e -> e.getFormattedMessage().contains(EMAIL))
        );
    }
}
