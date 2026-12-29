package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.exception.RepositoryException;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.model.ModoDeEstudo;
import br.com.sistemaacademico.model.SessaoEstudo;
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
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PostgreSQL de verdade: "um cronômetro por vez", o dono e as travas moram no banco. Sem Docker, é ignorado. */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("SessaoEstudoRepositoryJdbc (no banco real)")
class SessaoEstudoRepositoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private static final Instant T0 = Instant.parse("2026-11-16T15:00:00Z");

    private final SessaoEstudoRepository sessoes = new SessaoEstudoRepositoryJdbc();
    private final AtividadePlanejadaRepository atividades = new AtividadePlanejadaRepositoryJdbc();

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

    // ------------------------------------------------------- gravar e buscar

    @Test
    @DisplayName("Salva e busca de volta, com o modo, a configuração e a hora em que o relógio foi ligado")
    void salvaEBusca() {
        SessaoEstudo salva = sessoes.salvar(pomodoro(ana, 25, 5));

        SessaoEstudo lida = sessoes.buscarEmAndamento(ana).orElseThrow();

        assertEquals(salva.getId(), lida.getId());
        assertEquals(ModoDeEstudo.POMODORO, lida.getModo());
        assertEquals(25, lida.getFocoMin());
        assertEquals(5, lida.getPausaMin());
        assertNull(lida.getAlvoMin());
        assertEquals(T0, lida.getIniciadaEm());
        assertEquals(T0, lida.getRetomadaEm());
        assertEquals(0, lida.getAcumuladoSeg());
        assertTrue(lida.isRodando());
        assertFalse(lida.isEncerrada());
    }

    @Test
    @DisplayName("Regressiva e Livre também ida e volta (campos de outros modos ficam vazios)")
    void outrosModos() {
        Long regressiva = sessoes.salvar(regressiva(ana, 45)).getId();

        SessaoEstudo lida = sessoes.buscarPorId(regressiva, ana).orElseThrow();
        assertEquals(45, lida.getAlvoMin());
        assertNull(lida.getFocoMin());
        assertNull(lida.getPausaMin());

        sessoes.excluir(regressiva, ana);

        Long livre = sessoes.salvar(livre(ana)).getId();
        assertNull(sessoes.buscarPorId(livre, ana).orElseThrow().getAlvoMin());
    }

    @Test
    @DisplayName("UM cronômetro em andamento por pessoa: o banco recusa o segundo, mas outra pessoa pode ter o dela")
    void umPorPessoa() {
        sessoes.salvar(livre(ana));

        RepositoryException erro = assertThrows(RepositoryException.class, () -> sessoes.salvar(livre(ana)));
        assertEquals("23505", ((SQLException) erro.getCause()).getSQLState(), "violação de unicidade");

        sessoes.salvar(livre(bia));
        assertTrue(sessoes.buscarEmAndamento(bia).isPresent());
    }

    @Test
    @DisplayName("Depois de encerrada, a pessoa pode começar outra")
    void depoisDeEncerrarPodeIniciarOutra() {
        Long primeira = sessoes.salvar(livre(ana)).getId();

        assertTrue(sessoes.finalizar(primeira, ana, T0.plusSeconds(100), 100, 100));

        sessoes.salvar(livre(ana));

        assertEquals(1, sessoes.listarEncerradas(ana, T0.minusSeconds(1), T0.plusSeconds(1)).size());
        assertTrue(sessoes.buscarEmAndamento(ana).isPresent());
    }

    // --------------------------------------------------- pausar, retomar, fim

    @Test
    @DisplayName("Pausar soma o trecho que rodava e para o relógio; pausar de novo NÃO soma outra vez")
    void pausaSomaUmaVez() {
        Long id = sessoes.salvar(livre(ana)).getId();

        assertTrue(sessoes.pausar(id, ana, T0.plusSeconds(90)));

        SessaoEstudo pausada = sessoes.buscarPorId(id, ana).orElseThrow();
        assertEquals(90, pausada.getAcumuladoSeg());
        assertNull(pausada.getRetomadaEm());
        assertFalse(pausada.isRodando());

        // clique duplo: nada muda
        assertFalse(sessoes.pausar(id, ana, T0.plusSeconds(500)));
        assertEquals(90, sessoes.buscarPorId(id, ana).orElseThrow().getAcumuladoSeg());
    }

    @Test
    @DisplayName("Retomar só age se estiver pausada; depois de retomar e pausar de novo, os trechos se somam")
    void retomaESomaOsTrechos() {
        Long id = sessoes.salvar(livre(ana)).getId();

        assertFalse(sessoes.retomar(id, ana, T0.plusSeconds(10)), "já está rodando");

        sessoes.pausar(id, ana, T0.plusSeconds(60));

        assertTrue(sessoes.retomar(id, ana, T0.plusSeconds(1000)));
        assertEquals(T0.plusSeconds(1000), sessoes.buscarPorId(id, ana).orElseThrow().getRetomadaEm());

        assertTrue(sessoes.pausar(id, ana, T0.plusSeconds(1040)));
        assertEquals(60 + 40, sessoes.buscarPorId(id, ana).orElseThrow().getAcumuladoSeg());
    }

    @Test
    @DisplayName("Pausar com um relógio 'no passado' nunca diminui o tempo guardado")
    void pausaNaoDiminui() {
        Long id = sessoes.salvar(livre(ana)).getId();

        sessoes.pausar(id, ana, T0.minusSeconds(500));

        assertEquals(0, sessoes.buscarPorId(id, ana).orElseThrow().getAcumuladoSeg());
    }

    @Test
    @DisplayName("Encerrar grava quando acabou, o tempo corrido e o estudado, e para o relógio; encerrar de novo é falso")
    void finaliza() {
        Long id = sessoes.salvar(pomodoro(ana, 25, 5)).getId();

        assertTrue(sessoes.finalizar(id, ana, T0.plusSeconds(1700), 1700, 1500));

        SessaoEstudo lida = sessoes.buscarPorId(id, ana).orElseThrow();
        assertTrue(lida.isEncerrada());
        assertEquals(T0.plusSeconds(1700), lida.getFinalizadaEm());
        assertEquals(1700, lida.getAcumuladoSeg());
        assertEquals(1500, lida.getEstudadoSeg());
        assertNull(lida.getRetomadaEm());
        assertTrue(sessoes.buscarEmAndamento(ana).isEmpty());

        assertFalse(sessoes.finalizar(id, ana, T0.plusSeconds(9000), 9000, 9000));
        assertFalse(sessoes.pausar(id, ana, T0.plusSeconds(9000)), "encerrada não pausa");
        assertFalse(sessoes.retomar(id, ana, T0.plusSeconds(9000)), "encerrada não retoma");
    }

    @Test
    @DisplayName("Excluir remove de verdade; excluir de novo devolve falso")
    void exclui() {
        Long id = sessoes.salvar(livre(ana)).getId();

        assertTrue(sessoes.excluir(id, ana));
        assertTrue(sessoes.buscarPorId(id, ana).isEmpty());
        assertFalse(sessoes.excluir(id, ana));
    }

    // ------------------------------------------------------------- histórico

    @Test
    @DisplayName("Lista só as ENCERRADAS do período (início incluído, fim excluído), da mais antiga à mais nova")
    void listaEncerradasDoPeriodo() {
        criarEncerrada(ana, T0.minusSeconds(1), 60);                 // antes do período
        Long meio = criarEncerrada(ana, T0.plusSeconds(3600), 120);  // dentro
        Long inicio = criarEncerrada(ana, T0, 60);                   // exatamente no início: entra
        criarEncerrada(ana, T0.plusSeconds(7200), 60);               // exatamente no fim: fica de fora
        sessoes.salvar(livre(ana));                                  // em andamento: não é "encerrada"

        List<Long> ids = sessoes.listarEncerradas(ana, T0, T0.plusSeconds(7200)).stream()
                .map(SessaoEstudo::getId).toList();

        assertEquals(List.of(inicio, meio), ids);
    }

    // -------------------------------------------------------- dono e cascatas

    @Test
    @DisplayName("Uma pessoa nunca enxerga, pausa, retoma, encerra nem exclui a sessão de outra")
    void isolamentoPorPessoa() {
        Long id = sessoes.salvar(livre(ana)).getId();

        assertTrue(sessoes.buscarPorId(id, bia).isEmpty());
        assertTrue(sessoes.buscarEmAndamento(bia).isEmpty());
        assertFalse(sessoes.pausar(id, bia, T0.plusSeconds(50)));
        assertFalse(sessoes.retomar(id, bia, T0.plusSeconds(50)));
        assertFalse(sessoes.finalizar(id, bia, T0.plusSeconds(50), 50, 50));
        assertFalse(sessoes.excluir(id, bia));
        assertTrue(sessoes.listarEncerradas(bia, T0.minusSeconds(10), T0.plusSeconds(10)).isEmpty());

        SessaoEstudo intacta = sessoes.buscarPorId(id, ana).orElseThrow();
        assertTrue(intacta.isRodando());
        assertEquals(0, intacta.getAcumuladoSeg());
    }

    @Test
    @DisplayName("Apagar a disciplina mantém a sessão (sem disciplina); apagar a pessoa apaga as sessões")
    void cascatas() throws SQLException {
        executar("INSERT INTO disciplinas (nome, carga_horaria, total_aulas, usuario_id, data_criacao, data_atualizacao) "
                + "VALUES ('Cálculo', 60, 30, " + ana + ", now(), now())");
        Long disciplina = Long.valueOf(consultar("SELECT id FROM disciplinas WHERE usuario_id = " + ana));

        SessaoEstudo nova = livre(ana);
        nova.setDisciplinaId(disciplina);
        Long id = sessoes.salvar(nova).getId();

        executar("DELETE FROM disciplinas WHERE id = " + disciplina);
        assertNull(sessoes.buscarPorId(id, ana).orElseThrow().getDisciplinaId());

        executar("DELETE FROM usuarios WHERE id = " + ana);
        assertEquals("0", consultar("SELECT count(*) FROM sessoes_estudo"));
    }

    // --------------------------------------------- ligado a uma atividade

    @Test
    @DisplayName("A sessão guarda a atividade a que pertence e devolve na leitura")
    void guardaAAtividade() {
        Long atividade = novaAtividade(ana, "Estudar derivação");

        SessaoEstudo ligada = livre(ana);
        ligada.setAtividadeId(atividade);
        Long id = sessoes.salvar(ligada).getId();

        assertEquals(atividade, sessoes.buscarPorId(id, ana).orElseThrow().getAtividadeId());
        assertEquals(atividade, sessoes.buscarEmAndamento(ana).orElseThrow().getAtividadeId());

        sessoes.excluir(id, ana);
        Long solta = sessoes.salvar(livre(ana)).getId();
        assertNull(sessoes.buscarPorId(solta, ana).orElseThrow().getAtividadeId());
    }

    @Test
    @DisplayName("Apagar a atividade mantém a sessão no histórico, só sem o vínculo")
    void apagarAtividadeMantemASessao() {
        Long atividade = novaAtividade(ana, "Vai ser apagada");
        Long encerrada = criarEncerradaDaAtividade(ana, atividade, T0, 600);

        assertTrue(atividades.excluir(atividade, ana));

        SessaoEstudo lida = sessoes.buscarPorId(encerrada, ana).orElseThrow();
        assertNull(lida.getAtividadeId());
        assertEquals(600, lida.getEstudadoSeg(), "o tempo estudado continua no histórico");
    }

    @Test
    @DisplayName("Soma o tempo estudado por atividade: só sessões ENCERRADAS, agrupadas, e só da própria pessoa")
    void somaPorAtividade() {
        Long derivacao = novaAtividade(ana, "Derivação");
        Long lista = novaAtividade(ana, "Lista");
        Long semEstudo = novaAtividade(ana, "Sem estudo");
        Long daBia = novaAtividade(bia, "Da Bia");

        criarEncerradaDaAtividade(ana, derivacao, T0, 600);
        criarEncerradaDaAtividade(ana, derivacao, T0.plusSeconds(1000), 900);
        criarEncerradaDaAtividade(ana, lista, T0.plusSeconds(2000), 300);
        criarEncerradaDaAtividade(bia, daBia, T0, 7200);

        // uma sessão ainda em andamento, ligada à "lista": não entra na soma
        SessaoEstudo emAndamento = livre(ana);
        emAndamento.setAtividadeId(lista);
        sessoes.salvar(emAndamento);

        Map<Long, Long> total = sessoes.somarEstudadoPorAtividade(ana, List.of(derivacao, lista, semEstudo, daBia));

        assertEquals(Map.of(derivacao, 1500L, lista, 300L), total, "sem estudo e da Bia ficam de fora");
        assertEquals(Map.of(daBia, 7200L), sessoes.somarEstudadoPorAtividade(bia, List.of(derivacao, daBia)),
                "a Bia só enxerga o que é dela");
        assertTrue(sessoes.somarEstudadoPorAtividade(ana, List.of()).isEmpty());
    }

    // ------------------------------------------------------ travas do banco

    @Test
    @DisplayName("O banco recusa modo inventado, configuração de outro modo, valores fora da faixa e estado incoerente")
    void travasDoBanco() {
        String base = "INSERT INTO sessoes_estudo (usuario_id, modo, alvo_min, foco_min, pausa_min, iniciada_em";

        // modo inventado
        assertThrows(SQLException.class, () -> executar(base + ") VALUES (" + ana + ", 'XYZ', NULL, NULL, NULL, now())"));
        // livre com configuração
        assertThrows(SQLException.class, () -> executar(base + ") VALUES (" + ana + ", 'LIVRE', 10, NULL, NULL, now())"));
        // regressiva sem alvo, com alvo zero e acima de 720
        assertThrows(SQLException.class, () -> executar(base + ") VALUES (" + ana + ", 'REGRESSIVA', NULL, NULL, NULL, now())"));
        assertThrows(SQLException.class, () -> executar(base + ") VALUES (" + ana + ", 'REGRESSIVA', 0, NULL, NULL, now())"));
        assertThrows(SQLException.class, () -> executar(base + ") VALUES (" + ana + ", 'REGRESSIVA', 721, NULL, NULL, now())"));
        // pomodoro fora da faixa ou incompleto
        assertThrows(SQLException.class, () -> executar(base + ") VALUES (" + ana + ", 'POMODORO', NULL, 181, 5, now())"));
        assertThrows(SQLException.class, () -> executar(base + ") VALUES (" + ana + ", 'POMODORO', NULL, 25, 61, now())"));
        assertThrows(SQLException.class, () -> executar(base + ") VALUES (" + ana + ", 'POMODORO', NULL, 25, NULL, now())"));
        // encerrada sem o tempo estudado, e com o relógio ainda rodando
        assertThrows(SQLException.class, () -> executar(base + ", finalizada_em) VALUES (" + ana + ", 'LIVRE', NULL, NULL, NULL, now(), now())"));
        assertThrows(SQLException.class, () -> executar(base + ", finalizada_em, estudado_seg, retomada_em) VALUES ("
                + ana + ", 'LIVRE', NULL, NULL, NULL, now(), now(), 10, now())"));
        // tempo negativo guardado
        assertThrows(SQLException.class, () -> executar(base + ", acumulado_seg) VALUES (" + ana + ", 'LIVRE', NULL, NULL, NULL, now(), -1)"));
    }

    // --------------------------------------------------------------- apoio

    private Long criarEncerrada(Long usuarioId, Instant iniciadaEm, int segundos) {
        SessaoEstudo s = livre(usuarioId);
        s.setIniciadaEm(iniciadaEm);
        s.setRetomadaEm(iniciadaEm);

        Long id = sessoes.salvar(s).getId();
        sessoes.finalizar(id, usuarioId, iniciadaEm.plusSeconds(segundos), segundos, segundos);
        return id;
    }

    private Long novaAtividade(Long usuarioId, String titulo) {
        AtividadePlanejada a = new AtividadePlanejada();
        a.setUsuarioId(usuarioId);
        a.setDia(java.time.LocalDate.of(2030, 3, 13));
        a.setTitulo(titulo);

        return atividades.salvar(a).getId();
    }

    private Long criarEncerradaDaAtividade(Long usuarioId, Long atividadeId, Instant iniciadaEm, int segundos) {
        SessaoEstudo s = livre(usuarioId);
        s.setIniciadaEm(iniciadaEm);
        s.setRetomadaEm(iniciadaEm);
        s.setAtividadeId(atividadeId);

        Long id = sessoes.salvar(s).getId();
        sessoes.finalizar(id, usuarioId, iniciadaEm.plusSeconds(segundos), segundos, segundos);
        return id;
    }

    private static SessaoEstudo livre(Long usuarioId) {
        SessaoEstudo s = new SessaoEstudo();
        s.setUsuarioId(usuarioId);
        s.setModo(ModoDeEstudo.LIVRE);
        s.setIniciadaEm(T0);
        s.setAcumuladoSeg(0);
        s.setRetomadaEm(T0);
        return s;
    }

    private static SessaoEstudo regressiva(Long usuarioId, int alvoMin) {
        SessaoEstudo s = livre(usuarioId);
        s.setModo(ModoDeEstudo.REGRESSIVA);
        s.setAlvoMin(alvoMin);
        return s;
    }

    private static SessaoEstudo pomodoro(Long usuarioId, int focoMin, int pausaMin) {
        SessaoEstudo s = livre(usuarioId);
        s.setModo(ModoDeEstudo.POMODORO);
        s.setFocoMin(focoMin);
        s.setPausaMin(pausaMin);
        return s;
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
