package br.com.sistemaacademico.controller;

import io.javalin.http.Context;

import java.util.Map;

/**
 * Endereço de "saúde" para quem hospeda o sistema (Docker, Render, monitores).
 * Diferente do /ping, que só diz que o programa está de pé, este também confere
 * se o BANCO responde: um sistema ligado sem banco não serve a ninguém.
 *
 * Não devolve nenhum detalhe interno (nem endereço do banco, nem mensagem de
 * erro): quem pergunta só precisa saber "sim" ou "não".
 */
public class SaudeController {

    /** Pergunta ao banco se ele está respondendo. */
    @FunctionalInterface
    public interface VerificadorDeBanco {
        boolean bancoResponde();
    }

    private final VerificadorDeBanco verificadorDeBanco;

    public SaudeController(VerificadorDeBanco verificadorDeBanco) {
        this.verificadorDeBanco = verificadorDeBanco;
    }

    public void verificar(Context ctx) {
        boolean bancoOk;

        try {
            bancoOk = verificadorDeBanco.bancoResponde();
        } catch (RuntimeException e) {
            bancoOk = false;
        }

        if (bancoOk) {
            ctx.status(200).json(Map.of("status", "ok", "banco", "ok"));
            return;
        }

        ctx.status(503).json(Map.of("status", "indisponivel", "banco", "falha"));
    }
}