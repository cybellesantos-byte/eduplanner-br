package br.com.sistemaacademico.service;

import br.com.sistemaacademico.model.ModoDeEstudo;
import br.com.sistemaacademico.model.SessaoEstudo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("RelogioDeEstudo (as contas do cronômetro)")
class RelogioDeEstudoTest {

    private static final Instant INICIO = Instant.parse("2026-11-16T12:00:00Z");

    // ---------------------------------------------------------- tempo corrido

    @Test
    @DisplayName("Rodando: soma o que já estava guardado com o trecho que está correndo")
    void decorridoRodando() {
        SessaoEstudo s = livre(100, INICIO);

        assertEquals(100, RelogioDeEstudo.decorridoSeg(s, INICIO));
        assertEquals(130, RelogioDeEstudo.decorridoSeg(s, INICIO.plusSeconds(30)));
        assertEquals(100 + 3600, RelogioDeEstudo.decorridoSeg(s, INICIO.plusSeconds(3600)));
    }

    @Test
    @DisplayName("Pausada: o tempo para onde estava, por mais que o relógio da parede ande")
    void decorridoPausado() {
        SessaoEstudo s = livre(100, null);

        assertEquals(100, RelogioDeEstudo.decorridoSeg(s, INICIO.plusSeconds(99999)));
    }

    @Test
    @DisplayName("Encerrada: só vale o que foi gravado; relógio da máquina 'voltando' nunca dá tempo negativo")
    void decorridoEncerradoOuRelogioVoltando() {
        SessaoEstudo encerrada = livre(500, null);
        encerrada.setFinalizadaEm(INICIO);
        encerrada.setEstudadoSeg(500);

        assertEquals(500, RelogioDeEstudo.decorridoSeg(encerrada, INICIO.plusSeconds(10_000)));

        SessaoEstudo rodando = livre(10, INICIO);
        assertEquals(10, RelogioDeEstudo.decorridoSeg(rodando, INICIO.minusSeconds(60)), "agora < retomada: soma 0");
    }

    // ---------------------------------------------------------- tempo estudado

    @Test
    @DisplayName("Livre: tudo o que correu é estudo")
    void estudadoLivre() {
        assertEquals(1234, RelogioDeEstudo.estudadoSeg(livre(0, null), 1234));
    }

    @Test
    @DisplayName("Regressiva: nunca estuda mais do que o tempo escolhido")
    void estudadoRegressiva() {
        SessaoEstudo s = regressiva(30, 0, null);

        assertEquals(600, RelogioDeEstudo.estudadoSeg(s, 600));
        assertEquals(1800, RelogioDeEstudo.estudadoSeg(s, 1800));
        assertEquals(1800, RelogioDeEstudo.estudadoSeg(s, 5000), "passou do alvo: só conta o alvo");
    }

    @Test
    @DisplayName("Pomodoro: as pausas não contam como estudo (foco 25 e pausa 5)")
    void estudadoPomodoro() {
        SessaoEstudo s = pomodoro(25, 5, 0, null);

        assertEquals(0, RelogioDeEstudo.estudadoSeg(s, 0));
        assertEquals(600, RelogioDeEstudo.estudadoSeg(s, 600), "dentro do foco");
        assertEquals(1500, RelogioDeEstudo.estudadoSeg(s, 1500), "foco inteiro");
        assertEquals(1500, RelogioDeEstudo.estudadoSeg(s, 1700), "dentro da pausa: não aumenta");
        assertEquals(1500, RelogioDeEstudo.estudadoSeg(s, 1799), "último segundo da pausa");
        assertEquals(1500 + 60, RelogioDeEstudo.estudadoSeg(s, 1800 + 60), "segundo ciclo, 1 min de foco");
        assertEquals(3000 + 100, RelogioDeEstudo.estudadoSeg(s, 3600 + 100), "terceiro ciclo");
    }

    // -------------------------------------------------------- fase do Pomodoro

    @Test
    @DisplayName("Pomodoro: foco, pausa e ciclo certos, inclusive nas fronteiras")
    void fasesDoPomodoro() {
        SessaoEstudo s = pomodoro(25, 5, 0, null);

        assertPhase(RelogioDeEstudo.fase(s, 0), "FOCO", 1500, 1);
        assertPhase(RelogioDeEstudo.fase(s, 1), "FOCO", 1499, 1);
        assertPhase(RelogioDeEstudo.fase(s, 1499), "FOCO", 1, 1);
        assertPhase(RelogioDeEstudo.fase(s, 1500), "PAUSA", 300, 1);
        assertPhase(RelogioDeEstudo.fase(s, 1799), "PAUSA", 1, 1);
        assertPhase(RelogioDeEstudo.fase(s, 1800), "FOCO", 1500, 2);
        assertPhase(RelogioDeEstudo.fase(s, 3600), "FOCO", 1500, 3);

        assertTrue(RelogioDeEstudo.fase(s, 10).emFoco());
        assertTrue(!RelogioDeEstudo.fase(s, 1600).emFoco());
    }

    @Test
    @DisplayName("Livre e Regressiva não têm fase; só a Regressiva tem 'restante'")
    void faseERestanteSoNoModoCerto() {
        assertNull(RelogioDeEstudo.fase(livre(0, null), 100));
        assertNull(RelogioDeEstudo.fase(regressiva(10, 0, null), 100));

        assertNull(RelogioDeEstudo.restanteSeg(livre(0, null), 100));
        assertNull(RelogioDeEstudo.restanteSeg(pomodoro(25, 5, 0, null), 100));

        assertEquals(500, RelogioDeEstudo.restanteSeg(regressiva(10, 0, null), 100));
        assertEquals(0, RelogioDeEstudo.restanteSeg(regressiva(10, 0, null), 600));
        assertEquals(0, RelogioDeEstudo.restanteSeg(regressiva(10, 0, null), 9999), "nunca negativo");
    }

    // ------------------------------------------------------ fim automático

    @Test
    @DisplayName("Limite automático: a regressiva termina no alvo; livre e pomodoro, nas 12 horas")
    void limiteAutomatico() {
        assertEquals(1800, RelogioDeEstudo.limiteAutomaticoSeg(regressiva(30, 0, null)));
        assertEquals(12 * 3600, RelogioDeEstudo.limiteAutomaticoSeg(livre(0, null)));
        assertEquals(12 * 3600, RelogioDeEstudo.limiteAutomaticoSeg(pomodoro(25, 5, 0, null)));

        // regressiva de 12 horas exatas: o limite é o mesmo; nunca passa de 12 horas
        assertEquals(12 * 3600, RelogioDeEstudo.limiteAutomaticoSeg(regressiva(720, 0, null)));
    }

    @Test
    @DisplayName("O instante em que o relógio chegou ao limite é calculado a partir da última retomada")
    void instanteDoLimite() {
        // já tinha 600 s guardados e foi retomada às 12:00; chega a 1800 s às 12:20
        SessaoEstudo s = regressiva(30, 600, INICIO);

        assertEquals(INICIO.plusSeconds(1200), RelogioDeEstudo.instanteEm(s, 1800));
    }

    // ---------------------------------------------------------------- texto

    @Test
    @DisplayName("O relógio em texto: mm:ss e, passando de uma hora, h:mm:ss; negativo vira zero")
    void textoDoRelogio() {
        assertEquals("00:00", RelogioDeEstudo.texto(0));
        assertEquals("00:09", RelogioDeEstudo.texto(9));
        assertEquals("05:07", RelogioDeEstudo.texto(307));
        assertEquals("25:00", RelogioDeEstudo.texto(1500));
        assertEquals("59:59", RelogioDeEstudo.texto(3599));
        assertEquals("1:00:00", RelogioDeEstudo.texto(3600));
        assertEquals("1:05:07", RelogioDeEstudo.texto(3907));
        assertEquals("12:00:00", RelogioDeEstudo.texto(12 * 3600));
        assertEquals("00:00", RelogioDeEstudo.texto(-5));
    }

    @Test
    @DisplayName("Classe utilitária não pode ser instanciada")
    void naoInstancia() throws Exception {
        var construtor = RelogioDeEstudo.class.getDeclaredConstructor();
        construtor.setAccessible(true);

        var erro = assertThrows(java.lang.reflect.InvocationTargetException.class, construtor::newInstance);
        assertTrue(erro.getCause() instanceof UnsupportedOperationException);
    }

    // --------------------------------------------------------------- apoio

    private static void assertPhase(RelogioDeEstudo.Fase fase, String nome, long restante, long ciclo) {
        assertEquals(nome, fase.nome());
        assertEquals(restante, fase.restanteSeg(), "restante em " + nome + " ciclo " + ciclo);
        assertEquals(ciclo, fase.ciclo());
    }

    private static SessaoEstudo livre(int acumulado, Instant retomadaEm) {
        SessaoEstudo s = new SessaoEstudo();
        s.setModo(ModoDeEstudo.LIVRE);
        s.setAcumuladoSeg(acumulado);
        s.setRetomadaEm(retomadaEm);
        return s;
    }

    private static SessaoEstudo regressiva(int alvoMin, int acumulado, Instant retomadaEm) {
        SessaoEstudo s = livre(acumulado, retomadaEm);
        s.setModo(ModoDeEstudo.REGRESSIVA);
        s.setAlvoMin(alvoMin);
        return s;
    }

    private static SessaoEstudo pomodoro(int focoMin, int pausaMin, int acumulado, Instant retomadaEm) {
        SessaoEstudo s = livre(acumulado, retomadaEm);
        s.setModo(ModoDeEstudo.POMODORO);
        s.setFocoMin(focoMin);
        s.setPausaMin(pausaMin);
        return s;
    }

    @Test
    @org.junit.jupiter.api.DisplayName("Pausa longa: troca a pausa do 4º ciclo, não conta como estudo e o bloco repete")
    void pausaLongaACadaQuatroCiclos() {
        br.com.sistemaacademico.model.SessaoEstudo s = new br.com.sistemaacademico.model.SessaoEstudo();
        s.setModo(br.com.sistemaacademico.model.ModoDeEstudo.POMODORO);
        s.setFocoMin(25);
        s.setPausaMin(5);
        s.setPausaLongaMin(15);

        long m = 60;
        // 3 ciclos de 30 (90 min) + 25 de foco = 115 min: começa a pausa longa do 4º ciclo
        conferir(s, 40 * m, "FOCO", 15 * m, 2, 35 * m);
        conferir(s, 115 * m, "PAUSA", 15 * m, 4, 100 * m);
        conferir(s, 125 * m, "PAUSA", 5 * m, 4, 100 * m);    // numa pausa curta já teria acabado
        conferir(s, 130 * m, "FOCO", 25 * m, 5, 100 * m);    // bloco novo
        conferir(s, 245 * m, "PAUSA", 15 * m, 8, 200 * m);

        s.setPausaLongaMin(null);                            // sem pausa longa: como era antes
        conferir(s, 115 * m, "PAUSA", 5 * m, 4, 100 * m);
        conferir(s, 120 * m, "FOCO", 25 * m, 5, 100 * m);
    }

    private static void conferir(br.com.sistemaacademico.model.SessaoEstudo s, long decorrido, String fase,
                                 long restante, long ciclo, long estudado) {
        RelogioDeEstudo.Fase f = RelogioDeEstudo.fase(s, decorrido);

        org.junit.jupiter.api.Assertions.assertEquals(
                new RelogioDeEstudo.Fase(fase, restante, ciclo), f, "fase aos " + decorrido + "s");
        org.junit.jupiter.api.Assertions.assertEquals(
                estudado, RelogioDeEstudo.estudadoSeg(s, decorrido), "estudado aos " + decorrido + "s");
    }

}
