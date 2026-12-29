package br.com.sistemaacademico.controller;

import io.javalin.http.Context;

public class LandingController {

    public void index(
            Context ctx
    ) {
        ctx.render(
                "templates/landing.html"
        );
    }

    public void login(
            Context ctx
    ) {
        ctx.render(
                "templates/login.html"
        );
    }
}