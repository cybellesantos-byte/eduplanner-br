package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.model.EtapaAtividade;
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
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PostgreSQL de verdade: o dono, a ordem e a cascata das etapas moram no banco. Sem Docker, é ignorado. */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("EtapaAtividadeRepositoryJdbc e a ordem do dia (no banco real)")
class EtapaAtividadeRepositoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private static final LocalDate DIA = LocalDate.of(2030, 3, 13);

    private final AtividadePlanejadaRepository atividades = new AtividadePlanejadaRepositoryJdbc();
    private final EtapaAtividadeRepository etapas = new EtapaAtividadeRepositoryJdbc();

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

        ana = Long.valueOf(consultar("SELECT id FROM usuarios WHERE email = 'ana@exemplo.com'"));
        bia = Long.valueOf(consultar("SELECT id FROM usuarios WHERE email = 'bia@exemplo.com'"));
    }

    // -------------------------------------------------------------- etapas

    @Test
    @DisplayName("Salva as etapas no fim da lista e lista na ordem em que foram criadas")
    void salvaEListaNaOrdem() {
        Long atividade = novaAtividade(ana, "Estudar");

        etapas.salvar(etapa(ana, atividade, "Primeira"));
        etapas.salvar(etapa(ana, atividade, "Segunda"));
        etapas.salvar(etapa(ana, atividade, "Terceira"));

        List<String> titulos = etapas.listarPorAtividades(ana, List.of(atividade)).stream()
                .map(EtapaAtividade::getTitulo).toList();

        assertEquals(List.of("Primeira", "Segunda", "Terceira"), titulos);
        assertEquals(3, etapas.contarDaAtividade(atividade, ana));
    }

    @Test
    @DisplayName("Uma consulta traz as etapas de várias atividades; lista vazia não consulta nada")
    void listaVariasAtividades() {
        Long a1 = novaAtividade(ana, "Um");
        Long a2 = novaAtividade(ana, "Dois");
        Long a3 = novaAtividade(ana, "Sem etapas");

        etapas.salvar(etapa(ana, a1, "A1-e1"));
        etapas.salvar(etapa(ana, a2, "A2-e1"));
        etapas.salvar(etapa(ana, a1, "A1-e2"));

        List<EtapaAtividade> todas = etapas.listarPorAtividades(ana, List.of(a1, a2, a3));

        assertEquals(List.of("A1-e1", "A1-e2", "A2-e1"), todas.stream().map(EtapaAtividade::getTitulo).toList());
        assertTrue(etapas.listarPorAtividades(ana, List.of()).isEmpty());
    }

    @Test
    @DisplayName("Marcar e desmarcar a etapa vão e voltam")
    void marcaEDesmarca() {
        Long atividade = novaAtividade(ana, "Estudar");
        Long id = etapas.salvar(etapa(ana, atividade, "Ler")).getId();

        assertFalse(etapas.buscarPorId(id, ana).orElseThrow().isConcluida());

        assertTrue(etapas.marcarConcluida(id, ana, true));
        assertTrue(etapas.buscarPorId(id, ana).orElseThrow().isConcluida());

        assertTrue(etapas.marcarConcluida(id, ana, false));
        assertFalse(etapas.buscarPorId(id, ana).orElseThrow().isConcluida());
    }

    @Test
    @DisplayName("Uma pessoa nunca enxerga, marca nem exclui a etapa de outra")
    void isolamentoPorPessoa() {
        Long atividade = novaAtividade(ana, "Da Ana");
        Long id = etapas.salvar(etapa(ana, atividade, "Etapa da Ana")).getId();

        assertTrue(etapas.buscarPorId(id, bia).isEmpty());
        assertFalse(etapas.marcarConcluida(id, bia, true));
        assertFalse(etapas.excluir(id, bia));
        assertTrue(etapas.listarPorAtividades(bia, List.of(atividade)).isEmpty());
        assertEquals(0, etapas.contarDaAtividade(atividade, bia));

        EtapaAtividade intacta = etapas.buscarPorId(id, ana).orElseThrow();
        assertEquals("Etapa da Ana", intacta.getTitulo());
        assertFalse(intacta.isConcluida());
    }

    @Test
    @DisplayName("Excluir remove de verdade; excluir de novo devolve falso")
    void exclui() {
        Long atividade = novaAtividade(ana, "Estudar");
        Long id = etapas.salvar(etapa(ana, atividade, "Apagar")).getId();

        assertTrue(etapas.excluir(id, ana));
        assertTrue(etapas.buscarPorId(id, ana).isEmpty());
        assertFalse(etapas.excluir(id, ana));
    }

    @Test
    @DisplayName("Apagar a atividade apaga as etapas dela e só dela")
    void cascataDaAtividade() throws SQLException {
        Long apagada = novaAtividade(ana, "Vai embora");
        Long fica = novaAtividade(ana, "Fica");

        etapas.salvar(etapa(ana, apagada, "Some"));
        etapas.salvar(etapa(ana, fica, "Continua"));

        assertTrue(atividades.excluir(apagada, ana));

        assertEquals("1", consultar("SELECT count(*) FROM atividade_etapas"));
        assertEquals(1, etapas.contarDaAtividade(fica, ana));
    }

    @Test
    @DisplayName("Apagar a pessoa apaga as etapas")
    void cascataDaPessoa() throws SQLException {
        Long atividade = novaAtividade(ana, "Estudar");
        etapas.salvar(etapa(ana, atividade, "Ler"));

        executar("DELETE FROM usuarios WHERE id = " + ana);

        assertEquals("0", consultar("SELECT count(*) FROM atividade_etapas"));
    }

    @Test
    @DisplayName("O banco recusa etapa com título vazio")
    void travaDoBanco() {
        Long atividade = novaAtividade(ana, "Estudar");

        assertThrows(SQLException.class, () -> executar(
                "INSERT INTO atividade_etapas (usuario_id, atividade_id, titulo) VALUES ("
                        + ana + ", " + atividade + ", '   ')"));
    }

    // ------------------------------------------------------- ordem do dia

    @Test
    @DisplayName("definirOrdem grava a ordem da lista e a listagem passa a seguir essa ordem")
    void definirOrdemMudaAListagem() {
        Long a = novaAtividade(ana, "A");
        Long b = novaAtividade(ana, "B");
        Long c = novaAtividade(ana, "C");

        assertEquals(List.of("A", "B", "C"), titulosDoDia(ana));

        atividades.definirOrdem(ana, List.of(c, a, b));

        assertEquals(List.of("C", "A", "B"), titulosDoDia(ana));
    }

    @Test
    @DisplayName("definirOrdem ignora atividades de outra pessoa")
    void definirOrdemNaoMexeNoDeOutraPessoa() {
        Long daAna1 = novaAtividade(ana, "Ana 1");
        Long daAna2 = novaAtividade(ana, "Ana 2");
        Long daBia = novaAtividade(bia, "Bia");

        atividades.definirOrdem(bia, List.of(daAna2, daAna1, daBia));

        assertEquals(List.of("Ana 1", "Ana 2"), titulosDoDia(ana), "a ordem da Ana não pode mudar");
    }

    // --------------------------------------------------------------- apoio

    private List<String> titulosDoDia(Long usuarioId) {
        return atividades.listarPorPeriodo(usuarioId, DIA, DIA).stream().map(AtividadePlanejada::getTitulo).toList();
    }

    private Long novaAtividade(Long usuarioId, String titulo) {
        AtividadePlanejada a = new AtividadePlanejada();
        a.setUsuarioId(usuarioId);
        a.setDia(DIA);
        a.setTitulo(titulo);

        return atividades.salvar(a).getId();
    }

    private static EtapaAtividade etapa(Long usuarioId, Long atividadeId, String titulo) {
        EtapaAtividade e = new EtapaAtividade();
        e.setUsuarioId(usuarioId);
        e.setAtividadeId(atividadeId);
        e.setTitulo(titulo);
        return e;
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
