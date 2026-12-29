// Botão "Instalar agora": só aparece quando o navegador oferece a instalação (Chrome e Edge).
// Nos outros, ficam as instruções escritas na tela.
(function () {
    var botao = document.getElementById('instalarBotao');
    var titulo = document.getElementById('instalarTitulo');
    var texto = document.getElementById('instalarTexto');
    // só na página inicial: o botão fica sempre à vista e, sem oferta do navegador, abre o passo a passo
    var ajuda = document.getElementById('instalarAjuda');
    if (!botao) return;

    var oferta = null;

    function jaInstalado() {
        if (titulo) titulo.textContent = 'Já instalado';
        if (texto) texto.textContent = 'Você já pode abrir o EduPlanner pelo ícone deste aparelho.';
        if (ajuda) ajuda.hidden = true;
        botao.hidden = true;
    }

    if (window.matchMedia('(display-mode: standalone)').matches || window.navigator.standalone) {
        jaInstalado();
        return;
    }

    if (ajuda) botao.hidden = false;

    window.addEventListener('beforeinstallprompt', function (e) {
        e.preventDefault();
        oferta = e;
        botao.hidden = false;
    });

    botao.addEventListener('click', function () {
        if (!oferta) {
            if (ajuda) ajuda.hidden = !ajuda.hidden;
            return;
        }
        oferta.prompt();
        oferta = null;
        if (!ajuda) botao.hidden = true;
    });

    window.addEventListener('appinstalled', jaInstalado);
})();
