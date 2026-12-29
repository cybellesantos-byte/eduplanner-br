package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.model.AssinaturaPush;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PostgreSQL de verdade. Sem Docker, é ignorado. */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("AssinaturaPushRepositoryJdbc (aparelhos inscritos, no banco real)")
class AssinaturaPushRepositoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private static final String ENDPOINT_A = "https://fcm.googleapis.com/fcm/send/aaa";
    private static final String ENDPOINT_B = "https://fcm.googleapis.com/fcm/send/bbb";

    private final AssinaturaPushRepository repositorio = new AssinaturaPushRepositoryJdbc();

    private Long ana;
    private Long bia;

    @BeforeAll
    static void apontarParaOBancoDeTeste() {
        System.setProperty("DB_URL", POSTGRES.getJdbcUrl());
        System.setProperty("DB_USER", POSTGRES.getUsername());
        System.setProperty("DB_PASSWORD", POSTGRES.getPassword());

        DatabaseConnection.fechar();
        MigracaoBanco.executar();
    }

    @AfterAll
    static void restaurar() {
        DatabaseConnection.fechar();

        System.clearProperty("DB_URL");
        System.clearProperty("DB_USER");
        System.clearProperty("DB_PASSWORD");
    }

    @BeforeEach
    void prepararContas() throws SQLException {
        executar("DELETE FROM usuarios");
        executar("INSERT INTO usuarios (nome, email, senha, ativo, data_criacao, data_atualizacao) VALUES "
                + "('Ana', 'ana@exemplo.com', 'hash', true, now(), now()), "
                + "('Bia', 'bia@exemplo.com', 'hash', true, now(), now())");

        ana = consultarId("ana@exemplo.com");
        bia = consultarId("bia@exemplo.com");
    }

    private AssinaturaPush aparelho(Long usuario, String endpoint, String chave) {
        return new AssinaturaPush(null, usuario, endpoint, chave, "autenticacao-1234567");
    }

    @Test
    @DisplayName("Salva e lista os aparelhos da conta, só os dela")
    void salvaELista() {
        repositorio.salvar(aparelho(ana, ENDPOINT_A, "chave-do-aparelho-a-123"));
        repositorio.salvar(aparelho(ana, ENDPOINT_B, "chave-do-aparelho-b-123"));
        repositorio.salvar(aparelho(bia, "https://updates.push.services.mozilla.com/x", "chave-da-bia-1234567"));

        List<AssinaturaPush> daAna = repositorio.listarPorUsuario(ana);

        assertEquals(List.of(ENDPOINT_A, ENDPOINT_B), daAna.stream().map(AssinaturaPush::endpoint).toList());
        assertEquals(1, repositorio.listarPorUsuario(bia).size());
    }

    @Test
    @DisplayName("O mesmo aparelho inscrito de novo não duplica: renova as chaves")
    void mesmoAparelhoNaoDuplica() {
        repositorio.salvar(aparelho(ana, ENDPOINT_A, "chave-antiga-123456789"));
        repositorio.salvar(aparelho(ana, ENDPOINT_A, "chave-nova-1234567890"));

        List<AssinaturaPush> lista = repositorio.listarPorUsuario(ana);

        assertEquals(1, lista.size());
        assertEquals("chave-nova-1234567890", lista.get(0).chaveP256dh());
    }

    @Test
    @DisplayName("Se outra pessoa entrar no mesmo navegador, o aparelho passa a ser dela (e deixa de ser da anterior)")
    void aparelhoMudaDeDono() {
        repositorio.salvar(aparelho(ana, ENDPOINT_A, "chave-do-aparelho-a-123"));
        repositorio.salvar(aparelho(bia, ENDPOINT_A, "chave-do-aparelho-a-123"));

        assertTrue(repositorio.listarPorUsuario(ana).isEmpty(), "a Ana não deve mais receber neste aparelho");
        assertEquals(1, repositorio.listarPorUsuario(bia).size());
    }

    @Test
    @DisplayName("Só o dono remove o aparelho")
    void soODonoRemove() {
        repositorio.salvar(aparelho(ana, ENDPOINT_A, "chave-do-aparelho-a-123"));

        assertFalse(repositorio.excluirDoUsuario(bia, ENDPOINT_A), "a Bia não pode remover o aparelho da Ana");
        assertEquals(1, repositorio.listarPorUsuario(ana).size());

        assertTrue(repositorio.excluirDoUsuario(ana, ENDPOINT_A));
        assertTrue(repositorio.listarPorUsuario(ana).isEmpty());
    }

    @Test
    @DisplayName("Remover por endereço (aparelho que o serviço de push disse não existir mais)")
    void removerPorEndereco() {
        repositorio.salvar(aparelho(ana, ENDPOINT_A, "chave-do-aparelho-a-123"));
        repositorio.salvar(aparelho(ana, ENDPOINT_B, "chave-do-aparelho-b-123"));

        repositorio.excluirPorEndpoint(ENDPOINT_A);

        assertEquals(List.of(ENDPOINT_B), repositorio.listarPorUsuario(ana).stream().map(AssinaturaPush::endpoint).toList());
    }

    @Test
    @DisplayName("Apagar a conta apaga os aparelhos dela (ON DELETE CASCADE)")
    void apagarContaApagaAparelhos() throws SQLException {
        repositorio.salvar(aparelho(ana, ENDPOINT_A, "chave-do-aparelho-a-123"));

        executar("DELETE FROM usuarios WHERE id = " + ana);

        assertEquals("0", consultar("SELECT count(*) FROM push_assinaturas"));
    }

    @Test
    @DisplayName("O banco recusa endereço que não é https ou é grande demais, mesmo que o Java deixasse passar")
    void bancoRecusaEnderecoRuim() {
        assertThrows(RuntimeException.class, () -> repositorio.salvar(aparelho(ana, "http://fcm.googleapis.com/x", "chave-1234567890123")));
        assertThrows(RuntimeException.class, () -> repositorio.salvar(
                aparelho(ana, "https://fcm.googleapis.com/" + "a".repeat(1100), "chave-1234567890123")));
    }

    // ------------------------------------------------------------------ apoio

    private static Long consultarId(String email) throws SQLException {
        return Long.valueOf(consultar("SELECT id FROM usuarios WHERE email = '" + email + "'"));
    }

    private static String consultar(String sql) throws SQLException {
        try (Connection c = abrir(); Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) {
            r.next();
            return r.getString(1);
        }
    }

    private static void executar(String sql) throws SQLException {
        try (Connection c = abrir(); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private static Connection abrir() throws SQLException {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
