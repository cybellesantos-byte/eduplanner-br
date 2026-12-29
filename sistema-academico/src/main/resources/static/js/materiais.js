// Avisa antes de enviar quando o PDF passa do tamanho permitido (o servidor confere de novo).
(function () {
    document.addEventListener('change', function (e) {
        var campo = e.target;
        if (!campo.matches || !campo.matches('input[type="file"][data-maximo]')) return;

        var arquivo = campo.files && campo.files[0];
        var grande = arquivo && arquivo.size > Number(campo.dataset.maximo);
        campo.setCustomValidity(grande ? 'O PDF pode ter no máximo 5 MB. Para arquivos maiores, use um link do Drive.' : '');
        if (grande) campo.reportValidity();
    });
})();
