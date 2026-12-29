// Modo de estudar os cartões: mostra a pergunta, a pessoa vira o cartão, e diz se acertou.
// Cartão que acertou sai da fila; o que errou volta para o fim, até acertar todos. Nada é guardado no servidor.
(function () {
    var area = document.querySelector('[data-estudo]');
    if (!area) return;

    var todos = Array.prototype.map.call(document.querySelectorAll('[data-cartao]'), function (li) {
        return { pergunta: li.dataset.pergunta, resposta: li.dataset.resposta };
    });
    var botao = area.querySelector('[data-estudo-cartao]');
    var rotulo = area.querySelector('[data-estudo-rotulo]');
    var texto = area.querySelector('[data-estudo-texto]');
    var dica = area.querySelector('[data-estudo-dica]');
    var acoes = area.querySelector('[data-estudo-acoes]');
    var fim = area.querySelector('[data-estudo-fim]');
    var resumo = area.querySelector('[data-estudo-resumo]');
    var progresso = area.querySelector('[data-estudo-progresso]');

    var fila, acertados, tentativas, virado;

    function embaralhar(lista) {
        var a = lista.slice();
        for (var i = a.length - 1; i > 0; i--) {
            var j = Math.floor(Math.random() * (i + 1));
            var t = a[i]; a[i] = a[j]; a[j] = t;
        }
        return a;
    }

    function comecar() {
        fila = embaralhar(todos);
        acertados = 0;
        tentativas = 0;
        mostrar();
    }

    function mostrar() {
        virado = false;
        if (fila.length === 0) {
            botao.hidden = true;
            acoes.hidden = true;
            fim.hidden = false;
            progresso.textContent = '';
            resumo.textContent = todos.length + (todos.length === 1 ? ' cartão' : ' cartões') + ' em ' + tentativas
                + (tentativas === 1 ? ' tentativa.' : ' tentativas.');
            return;
        }
        fim.hidden = true;
        botao.hidden = false;
        botao.classList.remove('estudo__cartao--resposta');
        rotulo.textContent = 'Pergunta';
        texto.textContent = fila[0].pergunta;
        dica.hidden = false;
        acoes.hidden = true;
        progresso.textContent = 'Acertados: ' + acertados + ' de ' + todos.length;
    }

    function virar() {
        if (virado || fila.length === 0) return;
        virado = true;
        botao.classList.add('estudo__cartao--resposta');
        rotulo.textContent = 'Resposta';
        texto.textContent = fila[0].resposta;
        dica.hidden = true;
        acoes.hidden = false;
    }

    function responder(acertou) {
        if (!virado) return;
        var cartao = fila.shift();
        tentativas++;
        if (acertou) acertados++; else fila.push(cartao);
        mostrar();
    }

    botao.addEventListener('click', virar);
    area.querySelector('[data-estudo-acertei]').addEventListener('click', function () { responder(true); });
    area.querySelector('[data-estudo-errei]').addEventListener('click', function () { responder(false); });
    area.querySelector('[data-estudo-reiniciar]').addEventListener('click', comecar);

    comecar();
})();
