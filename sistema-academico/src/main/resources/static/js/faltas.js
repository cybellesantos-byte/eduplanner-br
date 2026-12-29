// Botões de + e - falta sem recarregar a página (e sem voltar para o topo da tela).
// O número muda na hora; os pedidos vão um de cada vez para o servidor e, quando o último
// responde, os pedaços marcados com data-atualiza são trocados pelos que o servidor desenhou.
// Sem JavaScript, o formulário comum continua funcionando.
(function () {
    var fila = Promise.resolve();
    var pendentes = 0;

    function ajustarBotoes(caixa, faltas, total) {
        caixa.querySelectorAll('form[data-falta]').forEach(function (form) {
            var mais = form.elements.acao.value === 'mais';
            form.querySelector('button').disabled = mais ? faltas >= total : faltas <= 0;
        });
    }

    function atualizarTela(html) {
        var novo = new DOMParser().parseFromString(html, 'text/html');
        var pedacos = document.querySelectorAll('[data-atualiza]');

        pedacos.forEach(function (antigo) {
            var chave = antigo.getAttribute('data-atualiza');
            var atual = novo.querySelector('[data-atualiza="' + chave + '"]');
            if (!atual) {
                throw new Error('resposta inesperada');
            }
            antigo.replaceWith(document.importNode(atual, true));
        });
    }

    document.addEventListener('submit', function (evento) {
        var form = evento.target;
        if (!form.matches('form[data-falta]')) {
            return;
        }
        evento.preventDefault();

        var caixa = form.closest('[data-total-aulas]');
        var numero = caixa.querySelector('[data-faltas]');
        var total = Number(caixa.getAttribute('data-total-aulas'));
        var faltas = Number(numero.textContent) + (form.elements.acao.value === 'mais' ? 1 : -1);
        if (faltas < 0 || faltas > total) {
            return;
        }

        var corpo = new URLSearchParams(new FormData(form));
        numero.textContent = faltas;
        ajustarBotoes(caixa, faltas, total);
        pendentes++;

        fila = fila
            .then(function () {
                return fetch(form.action, { method: 'POST', body: corpo, credentials: 'same-origin' });
            })
            .then(function (resposta) {
                if (!resposta.ok) {
                    throw new Error('falha ao salvar');
                }
                return resposta.text();
            })
            .then(function (html) {
                pendentes--;
                if (pendentes === 0) {
                    atualizarTela(html);
                }
            })
            // Deu errado (sem internet, sessão vencida...): recarrega e mostra o que está salvo.
            .catch(function () {
                window.location.reload();
            });
    });
})();
