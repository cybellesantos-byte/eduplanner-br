package br.com.sistemaacademico.config;

import br.com.sistemaacademico.Application;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

@DisplayName("Banco fora do ar e configuração")
class ConfiguracaoDoBancoTest {

    @AfterEach
    void limpar() {
        DatabaseConnection.fechar();
        System.clearProperty("DB_URL");
        System.clearProperty("DB_PASSWORD");
    }

    @Test
    @DisplayName("bancoResponde() devolve false (sem lançar exceção) quando o banco não está lá")
    void bancoForaDoArDevolveFalse() {
        // Porta 1: ninguém escuta. A conexão é recusada na hora.
        System.setProperty("DB_URL", "jdbc:postgresql://localhost:1/inexistente");
        System.setProperty("DB_PASSWORD", "qualquer-uma");

        assertFalse(DatabaseConnection.bancoResponde());
    }

    @Test
    @DisplayName("O motivo mostrado ao operador é só a primeira linha da causa mais profunda")
    void motivoDaFalha() {
        Throwable erro = new RuntimeException(
                "Flyway falhou",
                new IllegalStateException("pool não iniciou",
                        new java.net.ConnectException("Connection refused\n\tat linha-da-pilha"))
        );

        assertEquals("Connection refused", Application.motivoDaFalha(erro));
    }

    @Test
    @DisplayName("Uma falha passageira ao ligar o banco é tentada de novo")
    void falhaPassageiraTentaDeNovo() {
        AtomicInteger chamadas = new AtomicInteger();

        Application.tentarVariasVezes(() -> {
            if (chamadas.incrementAndGet() < 3) {
                throw new IllegalStateException("Broken pipe");
            }
        }, 5, Duration.ZERO);

        assertEquals(3, chamadas.get());
    }

    @Test
    @DisplayName("Se o banco não voltar, desiste depois do limite e devolve o erro")
    void desisteDepoisDoLimite() {
        AtomicInteger chamadas = new AtomicInteger();

        assertThrows(IllegalStateException.class, () -> Application.tentarVariasVezes(() -> {
            chamadas.incrementAndGet();
            throw new IllegalStateException("banco fora do ar");
        }, 4, Duration.ZERO));

        assertEquals(4, chamadas.get());
    }

    @Test
    @DisplayName("Sem mensagem, usa o nome da exceção (e nunca falha)")
    void motivoSemMensagem() {
        assertEquals("NullPointerException", Application.motivoDaFalha(new NullPointerException()));
    }
}