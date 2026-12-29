package br.com.sistemaacademico.controller;

import io.javalin.http.Context;

import java.util.Map;

public class PageController {

    public void exibirLogin(Context ctx) {
        ctx.render("login.html", Map.of(
                "titulo", "Login - EduPlanner"
        ));
    }
}