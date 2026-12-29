// Uma barrinha e uma frase curta dizendo o que ainda falta na senha.
// Quem manda continua sendo o servidor (SenhaValidator): se uma regra mudar lá, mude aqui também.
(function () {
    "use strict";

    var REGRAS = [
        ["8 caracteres", function (s) { return s.length >= 8; }],
        ["letra maiúscula", function (s) { return /[A-Z]/.test(s); }],
        ["letra minúscula", function (s) { return /[a-z]/.test(s); }],
        ["número", function (s) { return /[0-9]/.test(s); }],
        ["símbolo (ex.:\u00a0@)", function (s) { return /[^A-Za-z0-9\s]/.test(s); }]
    ];
    var INICIO = "Mínimo de 8 caracteres, com maiúscula, minúscula, número e símbolo.";

    document.querySelectorAll("input[data-regras-senha]").forEach(function (campo) {
        var caixa = document.createElement("div");
        caixa.className = "regras-senha";
        caixa.id = campo.id + "-regras";

        var barra = document.createElement("div");
        barra.className = "regras-senha__barra";
        barra.setAttribute("aria-hidden", "true");
        var partes = REGRAS.map(function () {
            return barra.appendChild(document.createElement("span"));
        });

        var frase = document.createElement("p");
        frase.setAttribute("aria-live", "polite");
        caixa.append(barra, frase);

        (campo.closest(".input-wrapper") || campo).insertAdjacentElement("afterend", caixa);
        campo.setAttribute("aria-describedby", caixa.id);

        // A frase fixa do HTML só serve para quem está sem JavaScript.
        var dica = campo.form && campo.form.querySelector("[data-dica-senha]");
        if (dica) {
            dica.remove(); // "hidden" não vence o d-block do Bootstrap
        }

        function conferir() {
            var senha = campo.value;
            var faltam = REGRAS.filter(function (regra) { return !regra[1](senha); })
                .map(function (regra) { return regra[0]; });
            if (senha.indexOf(" ") !== -1) {
                faltam.push("tirar os espaços");
            }

            var cumpridas = REGRAS.length - REGRAS.filter(function (regra) { return !regra[1](senha); }).length;
            partes.forEach(function (parte, i) {
                parte.classList.toggle("cheia", senha.length > 0 && i < cumpridas);
            });

            var texto = !senha ? INICIO : faltam.length ? "Falta: " + faltam.join(", ") + "." : "✓ Senha pronta";
            frase.textContent = texto;
            // Impede o envio e diz o que falta, sem recarregar a página.
            campo.setCustomValidity(senha && faltam.length ? texto : "");
        }

        campo.addEventListener("input", conferir);
        conferir();
    });
})();
