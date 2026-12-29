package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.MuitasTentativasException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Limite de tentativas de login (M4)")
class LimiteDeTentativasDeLoginTest {

    private static final long MINUTO = 60_000L;

    private final AtomicLong agora = new AtomicLong(1_000_000L);
    private LimiteDeTentativasDeLogin limite;

    @BeforeEach
    void criar() {
        limite = new LimiteDeTentativasDeLogin(agora::get);
    }

    private void errar(String ip, String email, int vezes) {
        for (int i = 0; i < vezes; i++) {
            limite.verificar(ip, email);
            limite.registrarFalha(ip, email);
            agora.addAndGet(1_000);
        }
    }

    @Test
    @DisplayName("Até 5 erros seguidos na mesma conta ainda deixam tentar; o 6º pedido é barrado")
    void sextaTentativaEBarrada() {
        errar("1.1.1.1", "ana@exemplo.com", 5);

        assertThrows(
                MuitasTentativasException.class,
                () -> limite.verificar("1.1.1.1", "ana@exemplo.com")
        );
    }

    @Test
    @DisplayName("4 erros ainda não bloqueiam")
    void quatroErrosNaoBloqueiam() {
        errar("1.1.1.1", "ana@exemplo.com", 4);

        assertDoesNotThrow(() -> limite.verificar("1.1.1.1", "ana@exemplo.com"));
    }

    @Test
    @DisplayName("O bloqueio vale mesmo se a senha agora estiver certa (quem confere a senha vem depois)")
    void bloqueioVemAntesDaSenha() {
        errar("1.1.1.1", "ana@exemplo.com", 5);

        // verificar() é chamado antes de qualquer conferência de senha.
        assertThrows(
                MuitasTentativasException.class,
                () -> limite.verificar("1.1.1.1", "ana@exemplo.com")
        );
    }

    @Test
    @DisplayName("E-mail em maiúsculas ou com espaços conta como o mesmo e-mail")
    void emailNormalizado() {
        errar("1.1.1.1", "Ana@Exemplo.com", 3);
        errar("1.1.1.1", "  ana@exemplo.com ", 2);

        assertThrows(
                MuitasTentativasException.class,
                () -> limite.verificar("1.1.1.1", "ANA@EXEMPLO.COM")
        );
    }

    @Test
    @DisplayName("Bloquear um IP numa conta não tranca a dona da conta, que entra de outro IP")
    void outroIpNaMesmaContaNaoEBloqueado() {
        errar("6.6.6.6", "ana@exemplo.com", 5);

        assertDoesNotThrow(() -> limite.verificar("2.2.2.2", "ana@exemplo.com"));
    }

    @Test
    @DisplayName("O mesmo IP continua podendo tentar OUTRA conta (até o limite por IP)")
    void mesmoIpOutraContaNaoEBloqueadoPelaTravaDeConta() {
        errar("6.6.6.6", "ana@exemplo.com", 5);

        assertDoesNotThrow(() -> limite.verificar("6.6.6.6", "bia@exemplo.com"));
    }

    @Test
    @DisplayName("20 erros de um IP, em contas diferentes, bloqueiam o IP inteiro")
    void limitePorIp() {
        for (int i = 0; i < 20; i++) {
            errar("6.6.6.6", "conta" + i + "@exemplo.com", 1);
        }

        assertThrows(
                MuitasTentativasException.class,
                () -> limite.verificar("6.6.6.6", "qualquer@exemplo.com")
        );
        assertDoesNotThrow(() -> limite.verificar("7.7.7.7", "qualquer@exemplo.com"));
    }

    @Test
    @DisplayName("Um login correto zera a contagem da conta")
    void sucessoZeraAConta() {
        errar("1.1.1.1", "ana@exemplo.com", 4);

        limite.registrarSucesso("1.1.1.1", "ana@exemplo.com");
        errar("1.1.1.1", "ana@exemplo.com", 4);

        assertDoesNotThrow(() -> limite.verificar("1.1.1.1", "ana@exemplo.com"));
    }

    @Test
    @DisplayName("Passados 15 minutos desde o erro que fechou a porta, ela reabre")
    void janelaReabre() {
        errar("1.1.1.1", "ana@exemplo.com", 5);
        assertThrows(
                MuitasTentativasException.class,
                () -> limite.verificar("1.1.1.1", "ana@exemplo.com")
        );

        agora.addAndGet(15 * MINUTO);

        assertDoesNotThrow(() -> limite.verificar("1.1.1.1", "ana@exemplo.com"));
    }

    @Test
    @DisplayName("A espera informada é o tempo que falta até o erro mais antigo sair da janela")
    void esperaInformada() {
        // 5 erros em instantes 0..4 s; o 1º erro sai da janela em 15 min.
        long inicio = agora.get();
        errar("1.1.1.1", "ana@exemplo.com", 5);

        long decorrido = agora.get() - inicio; // 5 s
        MuitasTentativasException erro = assertThrows(
                MuitasTentativasException.class,
                () -> limite.verificar("1.1.1.1", "ana@exemplo.com")
        );

        long esperado = (15 * MINUTO - decorrido) / 1000;
        assertEquals(esperado, erro.getSegundosParaTentarDeNovo());
        assertTrue(erro.getMessage().contains("15 minutos"));
    }

    @Test
    @DisplayName("E-mail inexistente é tratado igual: o bloqueio não revela quais contas existem")
    void naoDependeDaContaExistir() {
        errar("1.1.1.1", "naoexiste@exemplo.com", 5);

        assertThrows(
                MuitasTentativasException.class,
                () -> limite.verificar("1.1.1.1", "naoexiste@exemplo.com")
        );
    }

    @Test
    @DisplayName("Pedido sem e-mail ou sem IP não derruba o freio")
    void valoresNulos() {
        assertDoesNotThrow(() -> {
            limite.verificar(null, null);
            limite.registrarFalha(null, null);
            limite.registrarSucesso(null, null);
        });
    }

    @Test
    void contaAtacadaDeMuitosEnderecosTravaParaTodos() {
        for (int i = 0; i < LimiteDeTentativasDeLogin.MAXIMO_POR_EMAIL; i++) {
            limite.registrarFalha("10.1.0." + i, "alvo@exemplo.com");
        }

        assertThrows(MuitasTentativasException.class, () -> limite.verificar("9.9.9.9", "ALVO@exemplo.com"));
        assertDoesNotThrow(() -> limite.verificar("9.9.9.9", "outra@exemplo.com"));

        agora.addAndGet(LimiteDeTentativasDeLogin.JANELA_EM_MS);
        assertDoesNotThrow(() -> limite.verificar("9.9.9.9", "alvo@exemplo.com"));
    }
}
