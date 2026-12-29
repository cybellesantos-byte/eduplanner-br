package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.MuitasTentativasException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Limites do freio de tentativas: configuráveis e com mensagem que serve para qualquer uso")
class LimitesConfiguraveisTest {

    @AfterEach
    void limpar() {
        System.clearProperty("LIMITE_CADASTRO_POR_ORIGEM");
    }

    @Test
    @DisplayName("Com limites próprios, o freio fecha exatamente no número pedido (por conta e por origem)")
    void limitesProprios() {
        LimiteDeTentativasDeLogin limite = new LimiteDeTentativasDeLogin(2, 3);

        limite.registrarFalha("1.1.1.1", "a@x.com");
        limite.registrarFalha("1.1.1.1", "a@x.com");
        assertThrows(MuitasTentativasException.class, () -> limite.verificar("1.1.1.1", "a@x.com"));

        // outro e-mail da mesma origem: a conta nova está livre, mas a origem já tem 2 de 3
        assertDoesNotThrow(() -> limite.verificar("1.1.1.1", "b@x.com"));
        limite.registrarFalha("1.1.1.1", "b@x.com");
        assertThrows(MuitasTentativasException.class, () -> limite.verificar("1.1.1.1", "c@x.com"));
    }

    @Test
    @DisplayName("Limite menor que 1 é recusado")
    void limiteInvalido() {
        assertThrows(IllegalArgumentException.class, () -> new LimiteDeTentativasDeLogin(0, 20));
        assertThrows(IllegalArgumentException.class, () -> new LimiteDeTentativasDeLogin(5, 0));
    }

    @Test
    @DisplayName("LIMITE_CADASTRO_POR_ORIGEM muda o limite do cadastro; sem ela, vale o padrão de 20")
    void limiteDoCadastroVemDoAmbiente() {
        System.setProperty("LIMITE_CADASTRO_POR_ORIGEM", "2");
        LimiteDeTentativasDeLogin apertado = LimiteDeTentativasDeLogin.paraCadastro();

        apertado.registrarFalha("2.2.2.2", "a@x.com");
        apertado.registrarFalha("2.2.2.2", "b@x.com");
        assertThrows(MuitasTentativasException.class, () -> apertado.verificar("2.2.2.2", "c@x.com"));

        System.clearProperty("LIMITE_CADASTRO_POR_ORIGEM");
        LimiteDeTentativasDeLogin padrao = LimiteDeTentativasDeLogin.paraCadastro();

        for (int i = 0; i < 19; i++) {
            padrao.registrarFalha("3.3.3.3", "e" + i + "@x.com");
        }
        assertDoesNotThrow(() -> padrao.verificar("3.3.3.3", "novo@x.com"));
    }

    @Test
    @DisplayName("Valor inválido na variável derruba o sistema na hora de ligar, com mensagem clara")
    void valorInvalido() {
        for (String ruim : new String[]{"abc", "0", "-5"}) {
            System.setProperty("LIMITE_CADASTRO_POR_ORIGEM", ruim);

            IllegalStateException erro = assertThrows(IllegalStateException.class, LimiteDeTentativasDeLogin::paraCadastro);

            assertTrue(erro.getMessage().contains("LIMITE_CADASTRO_POR_ORIGEM"), erro.getMessage());
        }
    }

    @Test
    @DisplayName("A mensagem de espera não fala só de login: vale para senha, cadastro e recuperação")
    void mensagemGenerica() {
        String mensagem = new MuitasTentativasException(900).getMessage();

        assertTrue(mensagem.startsWith("Muitas tentativas."), mensagem);
        assertTrue(mensagem.contains("15 minutos"), mensagem);
        assertFalse(mensagem.contains("login"), mensagem);
    }
}
