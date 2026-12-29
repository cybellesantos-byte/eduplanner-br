package br.com.sistemaacademico.controller;

import br.com.sistemaacademico.repository.MeusDadosRepositoryJdbc;
import io.javalin.http.Context;

/** "Baixar meus dados": o arquivo com tudo o que o sistema guarda de quem está logado. */
public class MeusDadosController {

    private final MeusDadosRepositoryJdbc repositorio;

    public MeusDadosController(MeusDadosRepositoryJdbc repositorio) {
        this.repositorio = repositorio;
    }

    public void baixar(Context ctx) {
        // o número da conta vem do login conferido pelo filtro, nunca do pedido
        Long usuarioId = ctx.attribute("usuarioId");

        ctx.header("Content-Disposition", "attachment; filename=\"meus-dados-eduplanner.json\"");
        ctx.contentType("application/json; charset=utf-8").result(repositorio.exportar(usuarioId));
    }
}
