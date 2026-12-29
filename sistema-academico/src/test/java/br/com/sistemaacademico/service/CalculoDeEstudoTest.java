package br.com.sistemaacademico.service;

import br.com.sistemaacademico.dto.EscalaDeEstudo;
import br.com.sistemaacademico.model.AtividadePlanejada;
import br.com.sistemaacademico.model.ModoDeEstudo;
import br.com.sistemaacademico.model.SessaoEstudo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("CalculoDeEstudo (as contas do tempo de estudo)")
class CalculoDeEstudoTest {

    private static final ZoneId RECIFE = ZoneId.of("America/Recife");
    private static final LocalDate HOJE = LocalDate.of(2026, 11, 16);

    // ------------------------------------------------------------ planejado

    @Test
    @DisplayName("Planejado: soma a duração das atividades de cada dia; sem duração, não entra")
    void planejadoPorDia() {
        Map<LocalDate, Integer> porDia = CalculoDeEstudo.planejadoPorDia(List.of(
                atividade(HOJE, 60),
                atividade(HOJE, 30),
                atividade(HOJE.plusDays(2), 120),
                atividade(HOJE.plusDays(1), null)));

        assertEquals(90, porDia.get(HOJE));
        assertEquals(120, porDia.get(HOJE.plusDays(2)));
        assertNull(porDia.get(HOJE.plusDays(1)), "atividade sem duração não planeja tempo nenhum");
        assertEquals(2, porDia.size());
    }

    @Test
    @DisplayName("Planejado: sem atividades, mapa vazio")
    void planejadoVazio() {
        assertTrue(CalculoDeEstudo.planejadoPorDia(List.of()).isEmpty());
    }

    // ------------------------------------------------------------- estudado

    @Test
    @DisplayName("Estudado: soma as sessões de cada dia e ignora a sessão ainda em andamento")
    void estudadoPorDia() {
        Map<LocalDate, Long> porDia = CalculoDeEstudo.estudadoPorDia(List.of(
                encerrada("2026-11-16T15:00:00Z", 1500),
                encerrada("2026-11-16T20:00:00Z", 600),
                encerrada("2026-11-14T15:00:00Z", 900),
                emAndamento("2026-11-16T21:00:00Z")), RECIFE);

        assertEquals(2100, porDia.get(HOJE));
        assertEquals(900, porDia.get(LocalDate.of(2026, 11, 14)));
        assertEquals(2, porDia.size());
    }

    @Test
    @DisplayName("Estudado: o dia é o do FUSO do sistema, não o de Greenwich (23:30 em Recife ainda é o mesmo dia)")
    void estudadoUsaOFusoDoSistema() {
        // 02:30 UTC de segunda = 23:30 de DOMINGO em Recife (UTC-3)
        Map<LocalDate, Long> porDia = CalculoDeEstudo.estudadoPorDia(List.of(encerrada("2026-11-16T02:30:00Z", 1200)), RECIFE);

        assertEquals(1200, porDia.get(LocalDate.of(2026, 11, 15)));
        assertNull(porDia.get(HOJE));

        // 03:00 UTC = 00:00 em Recife: já é segunda
        porDia = CalculoDeEstudo.estudadoPorDia(List.of(encerrada("2026-11-16T03:00:00Z", 1200)), RECIFE);
        assertEquals(1200, porDia.get(HOJE));
    }

    // ------------------------------------------------------------ sequência

    @Test
    @DisplayName("Sequência: conta os dias seguidos até hoje")
    void sequenciaComHoje() {
        Set<LocalDate> dias = Set.of(HOJE, HOJE.minusDays(1), HOJE.minusDays(2));

        assertEquals(3, CalculoDeEstudo.sequenciaAtual(dias, HOJE));
    }

    @Test
    @DisplayName("Sequência: hoje ainda sem estudo NÃO quebra a sequência (conta a partir de ontem)")
    void sequenciaSemHojeAindaVale() {
        Set<LocalDate> dias = Set.of(HOJE.minusDays(1), HOJE.minusDays(2));

        assertEquals(2, CalculoDeEstudo.sequenciaAtual(dias, HOJE));
    }

    @Test
    @DisplayName("Sequência: um dia sem estudo (que não seja hoje) para a contagem")
    void sequenciaParaNoBuraco() {
        // hoje, ontem, [anteontem faltou], 3 dias atrás
        Set<LocalDate> dias = Set.of(HOJE, HOJE.minusDays(1), HOJE.minusDays(3), HOJE.minusDays(4));

        assertEquals(2, CalculoDeEstudo.sequenciaAtual(dias, HOJE));
    }

    @Test
    @DisplayName("Sequência: zero quando não estudou nem hoje nem ontem, e quando nunca estudou")
    void sequenciaZerada() {
        assertEquals(0, CalculoDeEstudo.sequenciaAtual(Set.of(HOJE.minusDays(2), HOJE.minusDays(3)), HOJE));
        assertEquals(0, CalculoDeEstudo.sequenciaAtual(Set.of(), HOJE));
        assertEquals(1, CalculoDeEstudo.sequenciaAtual(Set.of(HOJE), HOJE));
    }

    // ----------------------------------------------------------- percentuais

    @Test
    @DisplayName("Percentual da barra: em relação ao maior, arredondado; sem maior ou sem valor, zero")
    void percentual() {
        assertEquals(100, CalculoDeEstudo.percentual(600, 600));
        assertEquals(50, CalculoDeEstudo.percentual(300, 600));
        assertEquals(33, CalculoDeEstudo.percentual(1, 3));
        assertEquals(67, CalculoDeEstudo.percentual(2, 3));
        assertEquals(0, CalculoDeEstudo.percentual(0, 600));
        assertEquals(0, CalculoDeEstudo.percentual(50, 0), "sem maior não divide por zero");
        assertEquals(0, CalculoDeEstudo.percentual(-5, 600));
    }

    @Test
    @DisplayName("Cumprido: estudado / planejado; nada planejado = nulo; pode passar de 100%")
    void cumprido() {
        assertEquals(67, CalculoDeEstudo.cumpridoPct(40, 60));
        assertEquals(100, CalculoDeEstudo.cumpridoPct(60, 60));
        assertEquals(150, CalculoDeEstudo.cumpridoPct(90, 60), "estudou mais que o planejado");
        assertEquals(0, CalculoDeEstudo.cumpridoPct(0, 60));
        assertNull(CalculoDeEstudo.cumpridoPct(40, 0), "sem planejamento não existe 'cumprido'");
    }

    // ------------------------------------------------------------------ régua

    private static List<String> textos(EscalaDeEstudo escala) {
        return escala.marcas().stream().map(EscalaDeEstudo.MarcaDaEscala::texto).toList();
    }

    private static List<Integer> alturas(EscalaDeEstudo escala) {
        return escala.marcas().stream().map(EscalaDeEstudo.MarcaDaEscala::posicaoPct).toList();
    }

    @Test
    @DisplayName("Régua: 2 horas viram 0, 30min, 1h, 1h30 e 2h, com as linhas a cada quarto da altura")
    void reguaDeDuasHoras() {
        EscalaDeEstudo escala = CalculoDeEstudo.escala(120);

        assertEquals(120, escala.maximoMin());
        assertEquals(List.of("0", "30min", "1h", "1h30", "2h"), textos(escala));
        assertEquals(List.of(0, 25, 50, 75, 100), alturas(escala));
    }

    @Test
    @DisplayName("Régua: 7 horas viram 0, 2h, 4h, 6h e 8h (o topo sempre cobre o maior valor)")
    void reguaDeSeteHoras() {
        EscalaDeEstudo escala = CalculoDeEstudo.escala(420);

        assertEquals(480, escala.maximoMin());
        assertEquals(List.of("0", "2h", "4h", "6h", "8h"), textos(escala));
        assertEquals(List.of(0, 25, 50, 75, 100), alturas(escala));
    }

    @Test
    @DisplayName("Régua: valores pequenos usam passos pequenos (25 min = 0, 10, 20 e 30 min; 70 min = de 20 em 20)")
    void reguaPequena() {
        assertEquals(List.of("0", "10min", "20min", "30min"), textos(CalculoDeEstudo.escala(25)));
        assertEquals(30, CalculoDeEstudo.escala(25).maximoMin());

        EscalaDeEstudo setenta = CalculoDeEstudo.escala(70);
        assertEquals(80, setenta.maximoMin());
        assertEquals(List.of("0", "20min", "40min", "1h", "1h20"), textos(setenta));
    }

    @Test
    @DisplayName("Régua: o topo nunca fica abaixo do maior valor, e nunca passa de 4 degraus (testando de 1 a 3000 minutos)")
    void reguaSempreCobreOMaior() {
        for (long maior = 1; maior <= 3000; maior++) {
            EscalaDeEstudo escala = CalculoDeEstudo.escala(maior);

            assertTrue(escala.maximoMin() >= maior, "o topo " + escala.maximoMin() + " não cobre " + maior);
            assertTrue(escala.marcas().size() <= 5, "linhas demais para " + maior + ": " + escala.marcas().size());
            assertEquals(0, escala.marcas().get(0).posicaoPct(), "a primeira linha é o zero");
            assertEquals(100, escala.marcas().get(escala.marcas().size() - 1).posicaoPct(), "a última linha é o topo");
        }
    }

    @Test
    @DisplayName("Régua sem nenhum dado: de 0 a 1h, nunca vazia e sem dividir por zero")
    void reguaSemDados() {
        for (long maior : new long[]{0, -5}) {
            EscalaDeEstudo escala = CalculoDeEstudo.escala(maior);

            assertEquals(60, escala.maximoMin());
            assertEquals(List.of("0", "30min", "1h"), textos(escala));
            assertEquals(List.of(0, 50, 100), alturas(escala));
        }
    }

    @Test
    @DisplayName("Régua: valores enormes caem no maior passo (um dia inteiro) sem estourar")
    void reguaEnorme() {
        EscalaDeEstudo escala = CalculoDeEstudo.escala(100_000);

        assertTrue(escala.maximoMin() >= 100_000 && escala.marcas().size() >= 2);
    }

    @Test
    @DisplayName("Classe utilitária não pode ser instanciada")
    void naoInstancia() throws Exception {
        var construtor = CalculoDeEstudo.class.getDeclaredConstructor();
        construtor.setAccessible(true);

        var erro = assertThrows(java.lang.reflect.InvocationTargetException.class, construtor::newInstance);
        assertTrue(erro.getCause() instanceof UnsupportedOperationException);
    }

    // --------------------------------------------------------------- apoio

    private static AtividadePlanejada atividade(LocalDate dia, Integer duracaoMin) {
        AtividadePlanejada a = new AtividadePlanejada();
        a.setDia(dia);
        a.setDuracaoMin(duracaoMin);
        return a;
    }

    private static SessaoEstudo encerrada(String iniciadaEm, int estudadoSeg) {
        SessaoEstudo s = new SessaoEstudo();
        s.setModo(ModoDeEstudo.LIVRE);
        s.setIniciadaEm(Instant.parse(iniciadaEm));
        s.setFinalizadaEm(Instant.parse(iniciadaEm).plusSeconds(estudadoSeg));
        s.setEstudadoSeg(estudadoSeg);
        return s;
    }

    private static SessaoEstudo emAndamento(String iniciadaEm) {
        SessaoEstudo s = new SessaoEstudo();
        s.setModo(ModoDeEstudo.LIVRE);
        s.setIniciadaEm(Instant.parse(iniciadaEm));
        return s;
    }
}
