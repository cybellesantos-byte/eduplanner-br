// "Quanto preciso tirar": com as notas já lançadas, a média desejada e quantas avaliações faltam,
// mostra a nota que precisa vir em cada uma das que faltam. A média é a ponderada pelos pesos, como no resto da tela.
(function () {
    function numero(texto) {
        var n = parseFloat(String(texto).replace(',', '.'));
        return isNaN(n) ? null : n;
    }

    function formatar(n) {
        return (Math.round(n * 100) / 100).toLocaleString('pt-BR', { maximumFractionDigits: 2 });
    }

    function calcular(caixa) {
        var saida = caixa.querySelector('[data-quanto-resposta]');
        var meta = numero(caixa.querySelector('[data-quanto-meta]').value);
        var faltam = numero(caixa.querySelector('[data-quanto-faltam]').value);
        var soma = numero(caixa.dataset.soma) || 0;
        var pesos = numero(caixa.dataset.pesos) || 0;
        var campoPeso = caixa.querySelector('[data-quanto-peso]');
        var peso = campoPeso.value.trim() === '' ? 1 : numero(campoPeso.value);

        saida.className = 'disc-quanto__resposta';
        if (meta === null || meta < 0 || meta > 10 || faltam === null || faltam < 1 || faltam !== Math.floor(faltam) || peso === null || peso <= 0) {
            saida.textContent = 'Preencha a média que você quer, quantas avaliações faltam e o peso de cada uma.';
            return;
        }

        var pesoQueFalta = peso * faltam;
        var precisa = (meta * (pesos + pesoQueFalta) - soma) / pesoQueFalta;
        var plural = faltam > 1;
        if (precisa <= 0) {
            saida.textContent = 'Você já chegou nessa média, mesmo tirando 0 ' + (plural ? 'nas que faltam.' : 'na que falta.');
            saida.classList.add('disc-quanto__resposta--bom');
        } else if (precisa > 10) {
            saida.textContent = 'Não dá mais para chegar a ' + formatar(meta) + ' nem com 10 ' + (plural ? 'nas que faltam.' : 'na que falta.');
            saida.classList.add('disc-quanto__resposta--ruim');
        } else {
            saida.textContent = 'Você precisa tirar ' + formatar(precisa) + (plural ? ' em cada uma das ' + faltam + ' que faltam.' : ' na que falta.');
            saida.classList.add('disc-quanto__resposta--bom');
        }
    }

    document.addEventListener('input', function (e) {
        var caixa = e.target.closest && e.target.closest('[data-quanto]');
        if (caixa) calcular(caixa);
    });
    document.addEventListener('submit', function (e) {
        if (e.target.closest && e.target.closest('[data-quanto]')) e.preventDefault();
    });
})();
