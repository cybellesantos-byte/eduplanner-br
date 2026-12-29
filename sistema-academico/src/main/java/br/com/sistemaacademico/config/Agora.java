package br.com.sistemaacademico.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * O relógio do sistema: "que dia é hoje?" e "que horas são?" para o usuário.
 *
 * Por que isto existe: o servidor (por exemplo, um contêiner Docker) quase
 * sempre roda em UTC. Em UTC, às 21h de Brasília já é "amanhã", e tarefas que
 * vencem hoje apareciam como atrasadas três horas antes da hora. Usar
 * LocalDate.now() direto confia no fuso da máquina; aqui o fuso é uma decisão do
 * sistema, configurada em APP_TIMEZONE (padrão: America/Recife, o fuso da UFPB).
 *
 * Tudo o que depende de "hoje" ou de "agora" deve passar por esta classe.
 */
public final class Agora {

    private static final Logger logger =
            LoggerFactory.getLogger(Agora.class);

    public static final String ZONA_PADRAO = "America/Recife";

    private static volatile Clock relogio =
            Clock.system(resolverZona(lerConfiguracao()));

    private Agora() {
        throw new UnsupportedOperationException(
                "Classe utilitária não pode ser instanciada."
        );
    }

    public static LocalDate hoje() {
        return LocalDate.now(relogio);
    }

    public static LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }

    public static ZoneId zona() {
        return relogio.getZone();
    }

    /** O instante exato de agora (para medir tempo corrido; não depende do fuso). */
    public static Instant instante() {
        return Instant.now(relogio);
    }

    /**
     * Chamado quando o sistema liga: registra o fuso em uso. Um APP_TIMEZONE
     * inválido já impediu o sistema de carregar esta classe.
     */
    public static void validarConfiguracao() {
        logger.info(
                "Fuso horário do sistema: {} (hoje é {}).",
                zona(),
                hoje()
        );
    }

    /**
     * Transforma o texto configurado em um fuso. Vazio usa o padrão; um nome
     * que não existe impede o sistema de ligar, em vez de cair em silêncio
     * num fuso errado.
     */
    public static ZoneId resolverZona(String configurada) {
        String nome = configurada == null || configurada.isBlank()
                ? ZONA_PADRAO
                : configurada.trim();

        try {
            return ZoneId.of(nome);

        } catch (DateTimeException e) {
            throw new IllegalStateException(
                    "APP_TIMEZONE inválido: \"" + nome
                            + "\". Use um nome como America/Recife ou UTC.",
                    e
            );
        }
    }

    private static String lerConfiguracao() {
        String valor = System.getProperty("APP_TIMEZONE");

        if (valor == null || valor.isBlank()) {
            valor = System.getenv("APP_TIMEZONE");
        }

        return valor;
    }

    // ----------------------------------------------------------- para testes

    /** Só para testes: congela o relógio em um instante e em um fuso. */
    public static void fixarParaTestes(Instant instante, ZoneId zona) {
        relogio = Clock.fixed(instante, zona);
    }

    /** Só para testes: volta ao relógio real, com o fuso configurado. */
    public static void restaurarRelogio() {
        relogio = Clock.system(resolverZona(lerConfiguracao()));
    }
}
