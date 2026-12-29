package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Usa um PostgreSQL de verdade, porque o que interessa aqui é o comportamento
 * das transações e do UPDATE ... RETURNING, que um banco de mentira não imita.
 * Sem Docker, estes testes são ignorados.
 */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("TokenRecuperacaoSenhaRepositoryJdbc")
class TokenRecuperacaoSenhaRepositoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private static final String HASH_A = "a".repeat(64);
    private static final String HASH_B = "b".repeat(64);
    private static final String HASH_C = "c".repeat(64);

    private final TokenRecuperacaoSenhaRepository repository =
            new TokenRecuperacaoSenhaRepositoryJdbc();

    private Long usuarioId;

    @BeforeAll
    static void apontarOSistemaParaOBancoDeTeste() {
        System.setProperty("DB_URL", POSTGRES.getJdbcUrl());
        System.setProperty("DB_USER", POSTGRES.getUsername());
        System.setProperty("DB_PASSWORD", POSTGRES.getPassword());

        DatabaseConnection.fechar();

        DataSource dataSource = DatabaseConnection.getDataSource();
        MigracaoBanco.executar();
        assertTrue(dataSource != null);
    }

    @AfterAll
    static void restaurar() {
        DatabaseConnection.fechar();

        System.clearProperty("DB_URL");
        System.clearProperty("DB_USER");
        System.clearProperty("DB_PASSWORD");
    }

    @BeforeEach
    void prepararUsuario() throws SQLException {
        executar("DELETE FROM tokens_recuperacao_senha");
        executar("DELETE FROM usuarios");

        executar(
                "INSERT INTO usuarios (nome, email, senha, ativo, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', 'senha-antiga', true, now(), now())"
        );

        usuarioId = Long.valueOf(consultar("SELECT id FROM usuarios").get(0));
    }

    @Test
    @DisplayName("Token criado é válido; token desconhecido não é")
    void criadoEValido() {
        repository.criar(usuarioId, HASH_A, 1800);

        assertTrue(repository.estaValido(HASH_A));
        assertFalse(repository.estaValido(HASH_B));
    }

    @Test
    @DisplayName("Redefinir troca a senha e o token só serve uma vez")
    void tokenSoServeUmaVez() throws SQLException {
        repository.criar(usuarioId, HASH_A, 1800);

        assertTrue(repository.redefinirSenha(HASH_A, "hash-da-senha-nova"));
        assertEquals("hash-da-senha-nova", consultar("SELECT senha FROM usuarios").get(0));

        assertFalse(repository.redefinirSenha(HASH_A, "outra-senha"));
        assertEquals("hash-da-senha-nova", consultar("SELECT senha FROM usuarios").get(0));
        assertFalse(repository.estaValido(HASH_A));
    }

    @Test
    @DisplayName("Redefinir pelo link registra o instante da troca (invalida os logins antigos)")
    void redefinirRegistraOInstanteDaTroca() throws SQLException {
        repository.criar(usuarioId, HASH_A, 1800);

        // Antes da troca: o "começo dos tempos" (0 segundos desde 1970), em qualquer fuso.
        assertEquals(
                "0",
                consultar("SELECT extract(epoch FROM senha_alterada_em)::bigint FROM usuarios").get(0)
        );

        assertTrue(repository.redefinirSenha(HASH_A, "hash-da-senha-nova"));

        assertEquals(
                "true",
                consultar("SELECT (senha_alterada_em > now() - INTERVAL '1 minute')::text FROM usuarios").get(0)
        );
    }

    @Test
    @DisplayName("Token vencido não troca a senha")
    void tokenVencidoNaoTrocaASenha() throws SQLException {
        repository.criar(usuarioId, HASH_A, 1800);
        executar(
                "UPDATE tokens_recuperacao_senha "
                        + "SET criado_em = now() - INTERVAL '2 hours', "
                        + "    expira_em = now() - INTERVAL '1 hour'"
        );

        assertFalse(repository.estaValido(HASH_A));
        assertFalse(repository.redefinirSenha(HASH_A, "hash-da-senha-nova"));
        assertEquals("senha-antiga", consultar("SELECT senha FROM usuarios").get(0));
    }

    @Test
    @DisplayName("Conta desativada redefine a senha pelo link E É REATIVADA (é assim que a pessoa volta)")
    void contaDesativadaVoltaPeloLink() throws SQLException {
        repository.criar(usuarioId, HASH_A, 1800);
        executar("UPDATE usuarios SET ativo = false");

        assertTrue(repository.estaValido(HASH_A));
        assertTrue(repository.redefinirSenha(HASH_A, "hash-da-senha-nova"));

        assertEquals("hash-da-senha-nova", consultar("SELECT senha FROM usuarios").get(0));
        assertEquals("true", consultar("SELECT ativo::text FROM usuarios").get(0));
    }

    @Test
    @DisplayName("O link usado numa conta desativada também só serve uma vez")
    void linkDeContaDesativadaTambemSoServeUmaVez() throws SQLException {
        repository.criar(usuarioId, HASH_A, 1800);
        executar("UPDATE usuarios SET ativo = false");

        assertTrue(repository.redefinirSenha(HASH_A, "hash-da-senha-nova"));

        executar("UPDATE usuarios SET ativo = false");
        assertFalse(repository.estaValido(HASH_A));
        assertFalse(repository.redefinirSenha(HASH_A, "outra-senha"));
        assertEquals("false", consultar("SELECT ativo::text FROM usuarios").get(0),
                "um link já usado não pode reativar a conta de novo");
    }

    @Test
    @DisplayName("Pedir um novo link invalida o anterior")
    void novoLinkInvalidaOAnterior() {
        repository.criar(usuarioId, HASH_A, 1800);
        repository.criar(usuarioId, HASH_B, 1800);

        assertFalse(repository.estaValido(HASH_A));
        assertTrue(repository.estaValido(HASH_B));
    }

    @Test
    @DisplayName("Trocar a senha invalida os outros links pendentes da conta")
    void trocarASenhaInvalidaOsOutros() throws SQLException {
        repository.criar(usuarioId, HASH_A, 1800);
        // Simula um segundo link pendente (sem passar pelo criar, que invalidaria o primeiro).
        executar(
                "INSERT INTO tokens_recuperacao_senha (usuario_id, token_hash, criado_em, expira_em) "
                        + "VALUES (" + usuarioId + ", '" + HASH_B + "', now(), now() + INTERVAL '30 minutes')"
        );

        assertTrue(repository.redefinirSenha(HASH_A, "hash-da-senha-nova"));

        assertFalse(repository.estaValido(HASH_B));
    }

    @Test
    @DisplayName("Conta só os pedidos recentes, dentro da janela")
    void contaSoOsPedidosRecentes() throws SQLException {
        repository.criar(usuarioId, HASH_A, 1800);
        repository.criar(usuarioId, HASH_B, 1800);
        repository.criar(usuarioId, HASH_C, 1800);

        assertEquals(3, repository.contarCriadosNosUltimosSegundos(usuarioId, 3600));

        executar(
                "UPDATE tokens_recuperacao_senha "
                        + "SET criado_em = now() - INTERVAL '3 hours', "
                        + "    expira_em = now() - INTERVAL '2 hours' "
                        + "WHERE token_hash = '" + HASH_A + "'"
        );

        assertEquals(2, repository.contarCriadosNosUltimosSegundos(usuarioId, 3600));
    }

    @Test
    @DisplayName("Se gravar a senha falha, o token NÃO é gasto (transação desfeita)")
    void falhaAoGravarDesfazTudo() {
        repository.criar(usuarioId, HASH_A, 1800);

        // A coluna senha aceita no máximo 255 caracteres: gravar 300 falha.
        String senhaGrande = "x".repeat(300);

        assertThrows(
                RuntimeException.class,
                () -> repository.redefinirSenha(HASH_A, senhaGrande)
        );

        assertTrue(repository.estaValido(HASH_A));
    }

    @Test
    @DisplayName("Dez pedidos ao mesmo tempo com o mesmo token: só um vence")
    void soUmVenceNaCorrida() throws Exception {
        repository.criar(usuarioId, HASH_A, 1800);

        int tentativas = 10;
        ExecutorService pool = Executors.newFixedThreadPool(tentativas);
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<Boolean>> resultados = new ArrayList<>();

        for (int i = 0; i < tentativas; i++) {
            String senha = "hash-da-senha-" + i;

            resultados.add(pool.submit(() -> {
                largada.await();
                return repository.redefinirSenha(HASH_A, senha);
            }));
        }

        largada.countDown();

        int vencedores = 0;
        for (Future<Boolean> resultado : resultados) {
            if (resultado.get()) {
                vencedores++;
            }
        }

        pool.shutdown();

        assertEquals(1, vencedores);
    }

    @Test
    @DisplayName("Apagar a conta apaga os tokens dela")
    void apagarContaApagaTokens() throws SQLException {
        repository.criar(usuarioId, HASH_A, 1800);

        executar("DELETE FROM usuarios");

        assertEquals("0", consultar("SELECT count(*) FROM tokens_recuperacao_senha").get(0));
    }

    // ------------------------------------------------------------------

    private static void executar(String sql) throws SQLException {
        try (Connection conexao = DatabaseConnection.getConnection();
             Statement comando = conexao.createStatement()) {
            comando.execute(sql);
        }
    }

    private static List<String> consultar(String sql) throws SQLException {
        List<String> valores = new ArrayList<>();

        try (Connection conexao = DatabaseConnection.getConnection();
             Statement comando = conexao.createStatement();
             ResultSet resultado = comando.executeQuery(sql)) {

            while (resultado.next()) {
                valores.add(resultado.getString(1));
            }
        }

        return valores;
    }
}
