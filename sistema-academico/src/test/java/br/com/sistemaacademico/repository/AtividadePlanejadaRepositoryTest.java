package br.com.sistemaacademico.repository;

import br.com.sistemaacademico.config.DatabaseConnection;
import br.com.sistemaacademico.config.MigracaoBanco;
import br.com.sistemaacademico.model.AtividadePlanejada;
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
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** PostgreSQL de verdade: o dono, a ordem do dia e as travas (CHECK) moram no banco. Sem Docker, é ignorado. */
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("AtividadePlanejadaRepositoryJdbc (no banco real)")
class AtividadePlanejadaRepositoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private static final LocalDate SEGUNDA = LocalDate.of(2026, 11, 9);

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

    @Test
    @DisplayName("Salva e busca de volta com todos os campos, incluindo horário e duração")
    void salvaEBusca() {
        AtividadePlanejada salva = atividades.salvar(nova(ana, SEGUNDA, "Lista de limites", LocalTime.of(14, 0), 90));

        assertTrue(salva.getId() > 0);

        AtividadePlanejada lida = atividades.buscarPorId(salva.getId(), ana).orElseThrow();
        assertEquals("Lista de limites", lida.getTitulo());
        assertEquals(SEGUNDA, lida.getDia());
        assertEquals(LocalTime.of(14, 0), lida.getHoraInicio());
        assertEquals(90, lida.getDuracaoMin());
        assertFalse(lida.isConcluida());
    }

    @Test
    @DisplayName("Horário e duração são opcionais")
    void camposOpcionais() {
        AtividadePlanejada salva = atividades.salvar(nova(ana, SEGUNDA, "Sem hora", null, null));

        AtividadePlanejada lida = atividades.buscarPorId(salva.getId(), ana).orElseThrow();
        assertNull(lida.getHoraInicio());
        assertNull(lida.getDuracaoMin());
        assertNull(lida.getDisciplinaId());
    }

    @Test
    @DisplayName("Uma pessoa nunca enxerga, altera, marca nem exclui a atividade de outra")
    void isolamentoPorPessoa() {
        AtividadePlanejada daAna = atividades.salvar(nova(ana, SEGUNDA, "Da Ana", null, null));

        assertTrue(atividades.buscarPorId(daAna.getId(), bia).isEmpty());
        assertFalse(atividades.marcarConcluida(daAna.getId(), bia, true));
        assertFalse(atividades.excluir(daAna.getId(), bia));

        AtividadePlanejada tentativa = nova(bia, SEGUNDA, "Invasão", null, null);
        tentativa.setId(daAna.getId());
        assertFalse(atividades.atualizar(tentativa));

        AtividadePlanejada intacta = atividades.buscarPorId(daAna.getId(), ana).orElseThrow();
        assertEquals("Da Ana", intacta.getTitulo());
        assertFalse(intacta.isConcluida());
        assertTrue(atividades.listarPorPeriodo(bia, SEGUNDA, SEGUNDA.plusDays(6)).isEmpty());
    }

    @Test
    @DisplayName("Lista só o período pedido (as duas pontas incluídas), em ordem: dia, horário (sem horário por último), ordem")
    void listaPorPeriodoEmOrdem() {
        atividades.salvar(nova(ana, SEGUNDA.plusDays(7), "Semana seguinte", null, null));
        atividades.salvar(nova(ana, SEGUNDA.minusDays(1), "Semana anterior", null, null));
        atividades.salvar(nova(ana, SEGUNDA, "Sem hora (criada primeiro)", null, null));
        atividades.salvar(nova(ana, SEGUNDA, "Tarde", LocalTime.of(16, 0), null));
        atividades.salvar(nova(ana, SEGUNDA, "Manhã", LocalTime.of(8, 0), null));
        atividades.salvar(nova(ana, SEGUNDA.plusDays(6), "Domingo", null, null));

        List<String> titulos = atividades.listarPorPeriodo(ana, SEGUNDA, SEGUNDA.plusDays(6)).stream()
                .map(AtividadePlanejada::getTitulo).toList();

        assertEquals(List.of("Manhã", "Tarde", "Sem hora (criada primeiro)", "Domingo"), titulos);
    }

    @Test
    @DisplayName("Marcar como feita e desmarcar vão e voltam")
    void marcaEDesmarca() {
        Long id = atividades.salvar(nova(ana, SEGUNDA, "Estudar", null, null)).getId();

        assertTrue(atividades.marcarConcluida(id, ana, true));
        assertTrue(atividades.buscarPorId(id, ana).orElseThrow().isConcluida());

        assertTrue(atividades.marcarConcluida(id, ana, false));
        assertFalse(atividades.buscarPorId(id, ana).orElseThrow().isConcluida());
    }

    @Test
    @DisplayName("Atualizar muda os campos e pode mudar o dia")
    void atualiza() {
        AtividadePlanejada salva = atividades.salvar(nova(ana, SEGUNDA, "Antes", null, null));

        salva.setTitulo("Depois");
        salva.setDia(SEGUNDA.plusDays(2));
        salva.setDuracaoMin(45);
        assertTrue(atividades.atualizar(salva));

        AtividadePlanejada lida = atividades.buscarPorId(salva.getId(), ana).orElseThrow();
        assertEquals("Depois", lida.getTitulo());
        assertEquals(SEGUNDA.plusDays(2), lida.getDia());
        assertEquals(45, lida.getDuracaoMin());
    }

    @Test
    @DisplayName("Excluir remove de verdade; excluir de novo devolve falso")
    void exclui() {
        Long id = atividades.salvar(nova(ana, SEGUNDA, "Apagar", null, null)).getId();

        assertTrue(atividades.excluir(id, ana));
        assertTrue(atividades.buscarPorId(id, ana).isEmpty());
        assertFalse(atividades.excluir(id, ana));
    }

    @Test
    @DisplayName("Apagar a disciplina mantém a atividade (sem disciplina); apagar a pessoa apaga as atividades")
    void cascatas() throws SQLException {
        executar("INSERT INTO disciplinas (nome, carga_horaria, total_aulas, usuario_id, data_criacao, data_atualizacao) "
                + "VALUES ('Cálculo', 60, 30, " + ana + ", now(), now())");
        Long disciplina = Long.valueOf(consultar("SELECT id FROM disciplinas WHERE usuario_id = " + ana));

        AtividadePlanejada nova = nova(ana, SEGUNDA, "Com disciplina", null, null);
        nova.setDisciplinaId(disciplina);
        Long id = atividades.salvar(nova).getId();

        executar("DELETE FROM disciplinas WHERE id = " + disciplina);
        assertNull(atividades.buscarPorId(id, ana).orElseThrow().getDisciplinaId());

        executar("DELETE FROM usuarios WHERE id = " + ana);
        assertEquals("0", consultar("SELECT count(*) FROM atividades_planejadas"));
    }

    @Test
    @DisplayName("O banco recusa título vazio, duração fora de 1..1440 e 'feita' sem data de conclusão")
    void travasDoBanco() {
        String base = "INSERT INTO atividades_planejadas (usuario_id, dia, titulo, duracao_min, concluida) VALUES (";

        assertThrows(SQLException.class, () -> executar(base + ana + ", '2026-11-09', '   ', null, false)"));
        assertThrows(SQLException.class, () -> executar(base + ana + ", '2026-11-09', 'Ok', 0, false)"));
        assertThrows(SQLException.class, () -> executar(base + ana + ", '2026-11-09', 'Ok', 1441, false)"));
        assertThrows(SQLException.class, () -> executar(base + ana + ", '2026-11-09', 'Ok', 30, true)"));
    }

    // ------------------------------------------------ ligadas a tarefas

    private Long novaTarefa(Long usuarioId, String titulo) throws SQLException {
        executar("INSERT INTO tarefas (titulo, data_entrega, prioridade, status, usuario_id, data_criacao, data_atualizacao) "
                + "VALUES ('" + titulo + "', '2030-03-20', 'MEDIA', 'PENDENTE', " + usuarioId + ", now(), now())");

        return Long.valueOf(consultar("SELECT max(id) FROM tarefas WHERE usuario_id = " + usuarioId));
    }

    private Long atividadeDaTarefa(Long usuarioId, Long tarefaId, LocalDate dia, boolean concluida) {
        AtividadePlanejada a = nova(usuarioId, dia, "Trabalhar", null, null);
        a.setTarefaId(tarefaId);
        Long id = atividades.salvar(a).getId();

        if (concluida) {
            atividades.marcarConcluida(id, usuarioId, true);
        }

        return id;
    }

    @Test
    @DisplayName("A atividade guarda a tarefa a que pertence e devolve na leitura; sem tarefa, vazio")
    void guardaATarefa() throws SQLException {
        Long tarefa = novaTarefa(ana, "Trabalho");

        Long ligada = atividadeDaTarefa(ana, tarefa, SEGUNDA, false);
        Long comum = atividades.salvar(nova(ana, SEGUNDA, "Comum", null, null)).getId();

        assertEquals(tarefa, atividades.buscarPorId(ligada, ana).orElseThrow().getTarefaId());
        assertNull(atividades.buscarPorId(comum, ana).orElseThrow().getTarefaId());
    }

    @Test
    @DisplayName("Próximo dia planejado por tarefa: o MENOR dia entre as atividades pendentes; concluídas e outras pessoas ficam de fora")
    void proximoDiaPorTarefa() throws SQLException {
        Long comTres = novaTarefa(ana, "Com três atividades");
        Long soConcluida = novaTarefa(ana, "Só concluída");
        Long semAtividade = novaTarefa(ana, "Sem atividade");
        Long daBia = novaTarefa(bia, "Da Bia");

        atividadeDaTarefa(ana, comTres, SEGUNDA.plusDays(3), false);
        atividadeDaTarefa(ana, comTres, SEGUNDA.plusDays(1), false);   // o menor dia pendente
        atividadeDaTarefa(ana, comTres, SEGUNDA, true);                // mais cedo, mas já feita: não conta
        atividadeDaTarefa(ana, soConcluida, SEGUNDA, true);
        atividadeDaTarefa(bia, daBia, SEGUNDA, false);

        Map<Long, LocalDate> dias = atividades.proximoDiaPorTarefa(ana, List.of(comTres, soConcluida, semAtividade, daBia));

        assertEquals(Map.of(comTres, SEGUNDA.plusDays(1)), dias,
                "só a tarefa com atividade pendente aparece, no menor dia pendente");
        assertEquals(Map.of(daBia, SEGUNDA), atividades.proximoDiaPorTarefa(bia, List.of(comTres, daBia)),
                "a Bia só enxerga o que é dela");
        assertTrue(atividades.proximoDiaPorTarefa(ana, List.of()).isEmpty());
    }

    @Test
    @DisplayName("Apagar a tarefa mantém a atividade (sem a ligação)")
    void apagarATarefaMantemAAtividade() throws SQLException {
        Long tarefa = novaTarefa(ana, "Vai ser apagada");
        Long atividade = atividadeDaTarefa(ana, tarefa, SEGUNDA, false);

        executar("DELETE FROM tarefas WHERE id = " + tarefa);

        AtividadePlanejada lida = atividades.buscarPorId(atividade, ana).orElseThrow();
        assertNull(lida.getTarefaId());
        assertEquals("Trabalhar", lida.getTitulo());
    }

    // --------------------------------------------------------------- apoio

    private static AtividadePlanejada nova(Long usuarioId, LocalDate dia, String titulo, LocalTime hora, Integer duracao) {
        AtividadePlanejada a = new AtividadePlanejada();
        a.setUsuarioId(usuarioId);
        a.setDia(dia);
        a.setTitulo(titulo);
        a.setHoraInicio(hora);
        a.setDuracaoMin(duracao);
        return a;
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
