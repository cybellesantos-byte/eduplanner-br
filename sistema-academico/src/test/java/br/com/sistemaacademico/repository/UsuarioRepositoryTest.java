package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.exception.ConflictException;
import br.com.sistemaacademico.model.SituacaoDeAcesso;
import br.com.sistemaacademico.model.Usuario;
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
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * PostgreSQL de verdade: o que importa aqui é a coluna senha_alterada_em
 * (TIMESTAMPTZ) e o que o banco devolve de verdade. Sem Docker, é ignorado.
 */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("UsuarioRepositoryJdbc (situação de acesso e troca de senha)")
class UsuarioRepositoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private final UsuarioRepository repository = new UsuarioRepositoryJdbc();

    private Long usuarioId;

    @BeforeAll
    static void apontarOSistemaParaOBancoDeTeste() {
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
    void prepararUsuario() throws SQLException {
        executar("DELETE FROM usuarios");
        executar(
                "INSERT INTO usuarios (nome, email, senha, ativo, data_criacao, data_atualizacao) "
                        + "VALUES ('Ana', 'ana@exemplo.com', 'senha-antiga', true, now(), now())"
        );

        usuarioId = Long.valueOf(consultar("SELECT id FROM usuarios").get(0));
    }

    @Test
    @DisplayName("Conta nova: ativa, e senha 'alterada' no começo dos tempos (logins atuais valem)")
    void contaNovaTemSenhaAlteradaNoComecoDosTempos() {
        SituacaoDeAcesso situacao = repository.buscarSituacaoDeAcesso(usuarioId, null).orElseThrow();

        assertTrue(situacao.ativo());
        assertEquals(Instant.EPOCH, situacao.senhaAlteradaEm());
    }

    @Test
    @DisplayName("Conta que não existe devolve vazio")
    void contaInexistente() {
        assertEquals(Optional.empty(), repository.buscarSituacaoDeAcesso(999_999L, null));
    }

    @Test
    @DisplayName("Trocar a senha grava o hash novo e registra o instante da troca")
    void trocarASenhaRegistraOInstante() throws SQLException {
        Instant antes = Instant.now().minusSeconds(2);

        repository.atualizarSenha(usuarioId, "hash-novo");

        assertEquals("hash-novo", consultar("SELECT senha FROM usuarios").get(0));

        Instant troca = repository.buscarSituacaoDeAcesso(usuarioId, null).orElseThrow().senhaAlteradaEm();

        assertTrue(troca.isAfter(antes), "o instante da troca deve ser agora, e não o começo dos tempos");
        assertTrue(Duration.between(troca, Instant.now()).abs().getSeconds() < 30);
    }

    @Test
    @DisplayName("Desativar a conta aparece na situação de acesso")
    void desativarAparece() {
        repository.desativar(usuarioId);

        assertFalse(repository.buscarSituacaoDeAcesso(usuarioId, null).orElseThrow().ativo());
    }

    @Test
    @DisplayName("Trocar a senha de uma conta não mexe na de outra")
    void naoMexeEmOutraConta() throws SQLException {
        executar(
                "INSERT INTO usuarios (nome, email, senha, ativo, data_criacao, data_atualizacao) "
                        + "VALUES ('Bia', 'bia@exemplo.com', 'senha-da-bia', true, now(), now())"
        );
        Long biaId = Long.valueOf(consultar("SELECT id FROM usuarios WHERE email='bia@exemplo.com'").get(0));

        repository.atualizarSenha(usuarioId, "hash-novo");

        assertEquals("senha-da-bia", consultar("SELECT senha FROM usuarios WHERE id = " + biaId).get(0));
        assertEquals(Instant.EPOCH, repository.buscarSituacaoDeAcesso(biaId, null).orElseThrow().senhaAlteradaEm());
    }

    // ------------------------------------------------------- cor do tema

    @Test
    @DisplayName("Conta nova começa com a cor azul")
    void contaNovaComecaAzul() throws SQLException {
        assertEquals("azul", consultar("SELECT tema_cor FROM usuarios").get(0));
        assertEquals("azul", repository.buscarPorId(usuarioId).orElseThrow().getTemaCor());
    }

    @Test
    @DisplayName("Salvar um usuário grava a cor escolhida, e ela volta na leitura")
    void salvarGravaACor() {
        Usuario novo = novoUsuario("cor@exemplo.com");
        novo.setTemaCor("terracota");

        Usuario salvo = repository.salvar(novo);

        assertEquals("terracota", repository.buscarPorId(salvo.getId()).orElseThrow().getTemaCor());
        assertEquals("terracota", repository.buscarPorEmail("cor@exemplo.com").orElseThrow().getTemaCor());
    }

    @Test
    @DisplayName("Trocar a cor grava a nova e não mexe na cor de outra conta")
    void trocarCorNaoMexeEmOutraConta() throws SQLException {
        Usuario bia = novoUsuario("bia2@exemplo.com");
        bia.setTemaCor("rosa");
        Long biaId = repository.salvar(bia).getId();

        repository.atualizarTemaCor(usuarioId, "verde-musgo");

        assertEquals("verde-musgo", repository.buscarPorId(usuarioId).orElseThrow().getTemaCor());
        assertEquals("rosa", repository.buscarPorId(biaId).orElseThrow().getTemaCor());
    }

    @Test
    @DisplayName("O banco recusa uma cor que não existe")
    void bancoRecusaCorInventada() {
        assertThrows(RuntimeException.class, () -> repository.atualizarTemaCor(usuarioId, "roxo"));
    }

    // ------------------------------------------------------- modo do tema

    @Test
    @DisplayName("Conta nova começa em modo automático (segue o computador)")
    void contaNovaComecaAutomatica() throws SQLException {
        assertEquals("automatico", consultar("SELECT tema_modo FROM usuarios").get(0));
        assertEquals("automatico", repository.buscarPorId(usuarioId).orElseThrow().getTemaModo());
    }

    @Test
    @DisplayName("Trocar o modo grava o novo e não mexe no de outra conta nem na cor")
    void trocarModoNaoMexeEmOutraContaNemNaCor() {
        Usuario bia = novoUsuario("bia3@exemplo.com");
        bia.setTemaCor("rosa");
        Long biaId = repository.salvar(bia).getId();

        repository.atualizarTemaModo(usuarioId, "escuro");

        assertEquals("escuro", repository.buscarPorId(usuarioId).orElseThrow().getTemaModo());
        assertEquals("azul", repository.buscarPorId(usuarioId).orElseThrow().getTemaCor());
        assertEquals("automatico", repository.buscarPorId(biaId).orElseThrow().getTemaModo());
        assertEquals("rosa", repository.buscarPorId(biaId).orElseThrow().getTemaCor());
    }

    @Test
    @DisplayName("O banco recusa um modo que não existe")
    void bancoRecusaModoInventado() {
        assertThrows(RuntimeException.class, () -> repository.atualizarTemaModo(usuarioId, "noturno"));
    }

    // ------------------------------------------------ preferências de notificação

    @Test
    @DisplayName("Conta nova começa com os três avisos ligados")
    void contaNovaComAvisosLigados() {
        Usuario usuario = repository.buscarPorId(usuarioId).orElseThrow();

        assertTrue(usuario.isNotifTarefas() && usuario.isNotifEventos() && usuario.isNotifResumo());
    }

    @Test
    @DisplayName("Salvar as preferências troca só os avisos, não mexe em outra conta nem na cor e no modo")
    void salvarPreferenciasNaoMexeEmMaisNada() {
        Usuario bia = novoUsuario("bia4@exemplo.com");
        bia.setTemaCor("rosa");
        Long biaId = repository.salvar(bia).getId();

        repository.atualizarPreferenciasDeNotificacao(usuarioId, false, true, false);

        Usuario ana = repository.buscarPorId(usuarioId).orElseThrow();
        assertFalse(ana.isNotifTarefas());
        assertTrue(ana.isNotifEventos());
        assertFalse(ana.isNotifResumo());
        assertEquals("azul", ana.getTemaCor());
        assertEquals("automatico", ana.getTemaModo());

        Usuario outra = repository.buscarPorId(biaId).orElseThrow();
        assertTrue(outra.isNotifTarefas() && outra.isNotifEventos() && outra.isNotifResumo());
        assertEquals("rosa", outra.getTemaCor());
    }

    // ---------------------------------------------- duplicidade (D2: 409, e não 500)

    private Usuario novoUsuario(String email) {
        return new Usuario(
                null, "Maria Souza", email, "hash",
                true, LocalDateTime.now(), LocalDateTime.now()
        );
    }

    @Test
    @DisplayName("Salvar com e-mail que já existe vira conflito com a mensagem do e-mail")
    void emailDuplicadoViraConflito() {
        ConflictException erro = assertThrows(
                ConflictException.class,
                () -> repository.salvar(novoUsuario("ana@exemplo.com"))
        );

        assertEquals("Email já cadastrado.", erro.getMessage());
    }

    @Test
    @DisplayName("Salvar um usuário novo e diferente continua funcionando")
    void salvarUsuarioNovoFunciona() {
        Usuario salvo = repository.salvar(novoUsuario("nova@exemplo.com"));

        assertTrue(salvo.getId() != null && salvo.getId() > 0);
    }

    @Test
    @DisplayName("Trocar o e-mail para um que já existe vira conflito, e nada muda")
    void atualizarParaEmailExistenteViraConflito() throws SQLException {
        Usuario bia = repository.salvar(novoUsuario("bia@exemplo.com"));
        bia.setEmail("ana@exemplo.com");

        ConflictException erro = assertThrows(
                ConflictException.class,
                () -> repository.atualizar(bia)
        );

        assertEquals("Email já cadastrado.", erro.getMessage());
        assertEquals(
                "bia@exemplo.com",
                consultar("SELECT email FROM usuarios WHERE id = " + bia.getId()).get(0)
        );
    }

    @Test
    @DisplayName("Dez cadastros ao mesmo tempo com o mesmo e-mail: um vence e nove viram conflito (nenhum erro interno)")
    void corridaDeCadastrosComOMesmoEmail() throws Exception {
        int tentativas = 10;
        ExecutorService pool = Executors.newFixedThreadPool(tentativas);
        CountDownLatch largada = new CountDownLatch(1);
        List<Future<String>> resultados = new ArrayList<>();

        for (int i = 0; i < tentativas; i++) {
            resultados.add(pool.submit(() -> {
                largada.await();

                try {
                    repository.salvar(novoUsuario("corrida@exemplo.com"));
                    return "ok";

                } catch (ConflictException e) {
                    return "conflito: " + e.getMessage();

                } catch (RuntimeException e) {
                    return "ERRO INTERNO: " + e.getClass().getSimpleName();
                }
            }));
        }

        largada.countDown();

        List<String> desfechos = new ArrayList<>();
        for (Future<String> resultado : resultados) {
            desfechos.add(resultado.get());
        }

        pool.shutdown();

        assertEquals(1, desfechos.stream().filter("ok"::equals).count(), desfechos.toString());
        assertEquals(
                9,
                desfechos.stream().filter("conflito: Email já cadastrado."::equals).count(),
                desfechos.toString()
        );
        assertEquals(
                "1",
                consultar("SELECT count(*) FROM usuarios WHERE email = 'corrida@exemplo.com'").get(0)
        );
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
