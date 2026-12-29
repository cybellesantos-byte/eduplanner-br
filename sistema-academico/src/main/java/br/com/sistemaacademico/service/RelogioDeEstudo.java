package br.com.sistemaacademico.service;

import br.com.sistemaacademico.model.ModoDeEstudo;
import br.com.sistemaacademico.model.SessaoEstudo;

import java.time.Duration;
import java.time.Instant;

/**
 * As contas do cronômetro, sem banco e sem tela: só números. Por isso dá para testar cada regra isolada.
 *
 * Tempo corrido = o que já foi somado ao pausar + o trecho que está rodando agora.
 * Tempo ESTUDADO = o que conta de verdade (no Pomodoro, as pausas ficam de fora).
 */
public final class RelogioDeEstudo {

    /** Ninguém estuda 12 horas seguidas: um cronômetro esquecido ligado é encerrado aqui. */
    public static final long LIMITE_EM_SEGUNDOS = 12L * 60 * 60;

    /** No Pomodoro, de quantos em quantos ciclos vem a pausa longa (quando a pessoa pede uma). */
    public static final int CICLOS_ATE_A_PAUSA_LONGA = 4;

    /** Em que ponto do Pomodoro a pessoa está: foco ou pausa, quanto falta e qual ciclo (começa em 1). */
    public record Fase(String nome, long restanteSeg, long ciclo) {

        public boolean emFoco() {
            return "FOCO".equals(nome);
        }
    }

    private RelogioDeEstudo() {
        throw new UnsupportedOperationException("Classe utilitária não pode ser instanciada.");
    }

    /** Segundos corridos até {@code agora}. Pausada ou encerrada: só o que já estava somado. */
    public static long decorridoSeg(SessaoEstudo sessao, Instant agora) {
        long total = sessao.getAcumuladoSeg();

        if (sessao.isRodando()) {
            total += Math.max(0, Duration.between(sessao.getRetomadaEm(), agora).getSeconds());
        }

        return total;
    }

    /** O tempo que conta como estudo, dado o tempo corrido. */
    public static long estudadoSeg(SessaoEstudo sessao, long decorridoSeg) {
        return switch (sessao.getModo()) {
            case LIVRE -> decorridoSeg;

            // A regressiva nunca estuda mais do que o tempo escolhido.
            case REGRESSIVA -> Math.min(decorridoSeg, sessao.getAlvoMin() * 60L);

            case POMODORO -> {
                Posicao p = posicao(sessao, decorridoSeg);

                // ciclos completos contam o foco inteiro; o ciclo em andamento conta no máximo o foco.
                yield p.ciclosCompletos() * p.foco() + Math.min(p.dentro(), p.foco());
            }
        };
    }

    /** A fase do Pomodoro. Nos outros modos não existe fase (devolve nulo). */
    public static Fase fase(SessaoEstudo sessao, long decorridoSeg) {
        if (sessao.getModo() != ModoDeEstudo.POMODORO) {
            return null;
        }

        Posicao p = posicao(sessao, decorridoSeg);
        long numero = p.ciclosCompletos() + 1;

        return p.dentro() < p.foco()
                ? new Fase("FOCO", p.foco() - p.dentro(), numero)
                : new Fase("PAUSA", p.foco() + p.pausa() - p.dentro(), numero);
    }

    /** Em que ciclo se está: quantos já terminaram, quanto andou no atual e o foco e a pausa dele. */
    private record Posicao(long ciclosCompletos, long dentro, long foco, long pausa) {
    }

    private static Posicao posicao(SessaoEstudo sessao, long decorridoSeg) {
        long foco = sessao.getFocoMin() * 60L;
        long pausa = sessao.getPausaMin() * 60L;
        long longa = sessao.getPausaLongaMin() == null ? pausa : sessao.getPausaLongaMin() * 60L;
        long ciclo = foco + pausa;

        // Um bloco são os ciclos até a pausa longa: o último deles troca a pausa curta pela longa.
        long ultimo = CICLOS_ATE_A_PAUSA_LONGA - 1;
        long bloco = ultimo * ciclo + foco + longa;
        long resto = decorridoSeg % bloco;
        long noBloco = Math.min(resto / ciclo, ultimo);

        return new Posicao(
                decorridoSeg / bloco * CICLOS_ATE_A_PAUSA_LONGA + noBloco,
                resto - noBloco * ciclo,
                foco,
                noBloco == ultimo ? longa : pausa);
    }

    /** Quanto falta na regressiva (nunca negativo). Nos outros modos, nulo. */
    public static Long restanteSeg(SessaoEstudo sessao, long decorridoSeg) {
        if (sessao.getModo() != ModoDeEstudo.REGRESSIVA) {
            return null;
        }

        return Math.max(0, sessao.getAlvoMin() * 60L - decorridoSeg);
    }

    /**
     * Com quantos segundos corridos a sessão se encerra sozinha: ao fim da regressiva ou ao bater o limite
     * de 12 horas (o que vier primeiro). Livre e Pomodoro só têm o limite.
     */
    public static long limiteAutomaticoSeg(SessaoEstudo sessao) {
        if (sessao.getModo() == ModoDeEstudo.REGRESSIVA) {
            return Math.min(sessao.getAlvoMin() * 60L, LIMITE_EM_SEGUNDOS);
        }

        return LIMITE_EM_SEGUNDOS;
    }

    /** O instante em que um relógio que está rodando chegou (ou chega) a {@code segundosCorridos}. */
    public static Instant instanteEm(SessaoEstudo sessao, long segundosCorridos) {
        return sessao.getRetomadaEm().plusSeconds(segundosCorridos - sessao.getAcumuladoSeg());
    }

    /** "05:07" ou "1:05:07": o relógio como a tela mostra. */
    public static String texto(long segundos) {
        long s = Math.max(0, segundos);
        long horas = s / 3600;
        long minutos = (s % 3600) / 60;
        long resto = s % 60;

        return horas > 0
                ? String.format("%d:%02d:%02d", horas, minutos, resto)
                : String.format("%02d:%02d", minutos, resto);
    }
}
