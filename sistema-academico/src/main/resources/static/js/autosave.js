/*
  Salvar ao escolher (tela de Configurações).

  Um formulário marcado com data-autosave grava assim que a pessoa muda uma escolha, sem botão:
      <form method="post" action="/configuracoes/tema" data-autosave="cor">

  - cor e modo: a tela muda NA HORA (troca data-cor / data-modo do <html>) e o servidor grava em seguida;
  - avisos: os interruptores gravam ao clicar.
  - Aparece "Salvo" (ou o erro) em um aviso rápido na tela.
  - Se o servidor recusar, a página recarrega para mostrar o que realmente está salvo.

  Sem JavaScript, o formulário continua funcionando: o botão dentro de <noscript> aparece e envia.
*/
(() => {
  'use strict';

  const aviso = document.getElementById('avisoSalvo');
  let escondeDepois = null;

  function mostrar(texto, erro) {
    if (!aviso) return;

    aviso.textContent = texto;
    aviso.classList.toggle('aviso-salvo--erro', Boolean(erro));
    aviso.hidden = false;

    clearTimeout(escondeDepois);
    escondeDepois = setTimeout(() => { aviso.hidden = true; }, erro ? 3500 : 1800);
  }

  document.addEventListener('change', async evento => {
    const form = evento.target instanceof Element ? evento.target.closest('form[data-autosave]') : null;
    if (!form) return;

    // Efeito imediato: a pessoa vê a cor ou o modo novo antes mesmo de o servidor responder.
    const tipo = form.dataset.autosave;
    if (tipo === 'cor' && form.elements.temaCor) {
      document.documentElement.dataset.cor = form.elements.temaCor.value;
    }
    if (tipo === 'modo' && form.elements.temaModo) {
      document.documentElement.dataset.modo = form.elements.temaModo.value;
    }

    try {
      const resposta = await fetch(form.action, {
        method: 'POST',
        credentials: 'same-origin',
        headers: {
          'Content-Type': 'application/x-www-form-urlencoded',
          Accept: 'application/json'
        },
        body: new URLSearchParams(new FormData(form))
      });

      if (!resposta.ok) throw new Error('recusado');

      mostrar('Salvo');
    } catch (erro) {
      mostrar('Não foi possível salvar. Atualizando...', true);
      setTimeout(() => location.reload(), 1500);
    }
  });
})();
