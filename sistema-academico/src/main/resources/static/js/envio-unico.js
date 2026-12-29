// Formulários marcados com data-envio-unico só são enviados uma vez: o botão trava e avisa.
// Sem isso, um toque duplo na nova senha usava o link duas vezes e mostrava "link inválido".
(function () {
    document.querySelectorAll('form[data-envio-unico]').forEach(function (form) {
        var botao = form.querySelector('button[type="submit"]');
        var textoOriginal = botao.textContent;

        form.addEventListener('submit', function (evento) {
            if (form.dataset.enviando) {
                evento.preventDefault();
                return;
            }
            form.dataset.enviando = 'sim';
            botao.disabled = true;
            botao.textContent = form.dataset.envioUnico;
        });

        // Ao voltar para a página pelo botão "voltar", o navegador a mostra como estava: destrava.
        window.addEventListener('pageshow', function () {
            delete form.dataset.enviando;
            botao.disabled = false;
            botao.textContent = textoOriginal;
        });
    });
})();
