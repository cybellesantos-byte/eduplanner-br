package br.com.sistemaacademico.security;

import br.com.sistemaacademico.exception.MuitasTentativasException;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Teto por 24 horas, guardado na memória. Protege a cota de e-mails do dia: o freio de 15 minutos sozinho libera de
 * novo e deixa uma só pessoa gastar tudo.
 */
public class LimiteDiario {

    private static final long DIA_EM_MS = 24 * 60 * 60 * 1000L;
    private static final int LIMITE_DE_CHAVES = 50_000;

    private final int maximo;
    private final LongSupplier relogioEmMs;
    private final Map<String, Deque<Long>> usos = new HashMap<>();

    public LimiteDiario(int maximo) {
        this(maximo, System::currentTimeMillis);
    }

    public LimiteDiario(int maximo, LongSupplier relogioEmMs) {
        this.maximo = maximo;
        this.relogioEmMs = relogioEmMs;
    }

    /** Conta um uso; falso se a chave já chegou ao teto nas últimas 24 horas. */
    public synchronized boolean permitir(String chave) {
        return segundosDeEspera(chave) == 0;
    }

    /** O mesmo, mas avisa com o erro de "muitas tentativas". */
    public synchronized void exigir(String chave) {
        long espera = segundosDeEspera(chave);

        if (espera > 0) {
            throw new MuitasTentativasException(espera);
        }
    }

    private long segundosDeEspera(String chave) {
        long agora = relogioEmMs.getAsLong();

        if (usos.size() >= LIMITE_DE_CHAVES) {
            usos.values().removeIf(fila -> fila.peekLast() <= agora - DIA_EM_MS);
        }

        Deque<Long> fila = usos.computeIfAbsent(chave, k -> new ArrayDeque<>());

        while (!fila.isEmpty() && fila.peekFirst() <= agora - DIA_EM_MS) {
            fila.pollFirst();
        }

        if (fila.size() >= maximo) {
            return (fila.peekFirst() + DIA_EM_MS - agora + 999) / 1000;
        }

        fila.addLast(agora);
        return 0;
    }
}
