// "O que estudar hoje": o Dashboard mostra só o resumo; o botão abre o dia organizado numa janela.
(function () {
    var janela = document.getElementById('janelaEstudarHoje');
    if (!janela) return;

    function mostrar(form, feita) {
        var botao = form.querySelector('button');
        form.closest('li').classList.toggle('estudar-janela__feito', feita);
        botao.setAttribute('aria-pressed', feita);
        botao.querySelector('i').className = 'bi ' + (feita ? 'bi-check-circle-fill' : 'bi-circle');
        form.elements.feita.value = !feita;
    }

    // A bolinha marca e desmarca ali mesmo, sem sair da janela. Sem JavaScript, o formulário leva ao Planejamento.
    janela.addEventListener('submit', function (e) {
        var form = e.target.closest('[data-marcar]');
        if (!form) return;
        e.preventDefault();

        var feita = form.elements.feita.value === 'true';
        var dados = new URLSearchParams(new FormData(form));
        var botao = form.querySelector('button');
        botao.disabled = true;
        mostrar(form, feita);

        fetch(form.action, {
            method: 'POST',
            credentials: 'same-origin',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded', Accept: 'application/json' },
            body: dados
        }).then(function (resposta) {
            if (!resposta.ok) throw new Error(resposta.status);
            return resposta.json();
        }).catch(function () {
            // não salvou: recarrega para mostrar o que está guardado de verdade
            location.reload();
        }).finally(function () {
            botao.disabled = false;
        });
    });

    document.addEventListener('click', function (e) {
        if (e.target.closest('[data-abrir-dia]')) {
            janela.showModal();
        } else if (e.target.closest('[data-fechar-dia]') || e.target === janela) {
            janela.close();
        }
    });
})();
