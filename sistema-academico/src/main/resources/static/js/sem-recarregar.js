/*
  Adicionar, editar, concluir e excluir SEM recarregar a página.

  O toque responde na hora (a janela fecha, o item excluído some, aparece "Salvando...") e o envio vai por
  trás. Quando o servidor responde, o miolo da tela é trocado pelo que ele devolveu: é o mesmo HTML que
  viria na recarga, então não há regra repetida aqui.

  Ficam de fora os formulários que outro script já trata (faltas, marcar no Planejamento) e os marcados
  com data-recarregar. Sem JavaScript, tudo continua enviando normalmente. Se o envio falhar, a página
  recarrega para mostrar o que realmente está salvo.
*/
(() => {
  'use strict';

  let fila = Promise.resolve();
  let pendentes = 0;
  let aviso = null;
  let some = null;

  function avisar(texto, duracao) {
    if (!aviso) {
      aviso = document.createElement('div');
      aviso.className = 'aviso-salvo';
      aviso.setAttribute('role', 'status');
      document.body.appendChild(aviso);
    }
    clearTimeout(some);
    aviso.textContent = texto;
    aviso.hidden = !texto;
    if (texto && duracao) some = setTimeout(() => { aviso.hidden = true; }, duracao);
  }

  /** Troca o miolo (menos o topo, que tem o sino e o botão do menu) e as janelas de formulário. */
  function trocarTela(novo) {
    const atual = document.querySelector('.app-main');
    const topo = atual.querySelector(':scope > header');

    Array.from(atual.children).forEach(filho => { if (filho !== topo) filho.remove(); });
    Array.from(novo.querySelector('.app-main').children)
      .filter(filho => filho.tagName !== 'HEADER')
      .forEach(filho => atual.appendChild(document.adoptNode(filho)));

    document.querySelectorAll('body > dialog.janela--form').forEach(janela => janela.remove());
    novo.querySelectorAll('body > dialog.janela--form')
      .forEach(janela => document.body.appendChild(document.adoptNode(janela)));
  }

  function aplicar(endereco, html) {
    const destino = new URL(endereco, location.href);
    const novo = new DOMParser().parseFromString(html, 'text/html');

    // Foi para outra tela (por exemplo, a sessão venceu): segue para lá do jeito comum.
    if (destino.pathname !== location.pathname || !novo.querySelector('.app-main')) {
      location.assign(destino.href);
      return;
    }

    history.replaceState(null, '', destino.pathname + destino.search);
    trocarTela(novo);

    const erro = document.querySelector('.app-main .mensagem-erro');
    if (erro) {
      avisar('');
      erro.scrollIntoView({ block: 'center' });
      return;
    }

    const sucesso = document.querySelector('.app-main .mensagem-sucesso');
    avisar(sucesso ? sucesso.textContent.trim() : 'Salvo', 2500);
  }

  // No window, para rodar depois dos outros scripts: quem já tratou o envio chamou preventDefault.
  window.addEventListener('submit', evento => {
    const form = evento.target;
    if (evento.defaultPrevented || !(form instanceof HTMLFormElement)) return;
    if (form.method !== 'post' || 'recarregar' in form.dataset) return;
    if (!form.closest('.app-main, dialog')) return;

    evento.preventDefault();

    const endereco = form.getAttribute('action') || location.href;
    const corpo = new URLSearchParams(new FormData(form));

    if (/\/excluir$/.test(endereco)) {
      const item = form.closest('[data-item], tr, li, article');
      if (item) item.hidden = true;
    }

    form.closest('dialog')?.close();
    form.querySelectorAll('button').forEach(botao => { botao.disabled = true; });
    avisar('Salvando...');
    pendentes++;

    fila = fila
      .then(() => fetch(endereco, {
        method: 'POST',
        credentials: 'same-origin',
        headers: { Accept: 'text/html' },
        body: corpo,
        // Se a pessoa trocar de tela antes da resposta, o envio ainda termina.
        keepalive: corpo.toString().length < 60000
      }))
      .then(resposta => {
        if (!resposta.ok) throw new Error('recusado');
        return resposta.text().then(html => {
          pendentes--;
          if (pendentes === 0) aplicar(resposta.url, html);
        });
      })
      .catch(() => location.reload());
  });
})();
