/*
  Menu lateral das telas internas (todas, menos o painel, que usa o dashboard.js).

  No celular o menu fica escondido e é aberto pelo botão do topo (#mobileToggle).
  O item destacado do menu e o nome no topo já vêm prontos do servidor.
*/
document.addEventListener('DOMContentLoaded', () => {
  const menu = document.getElementById('appSidebar'),
        botao = document.getElementById('mobileToggle');

  if (!menu || !botao) return;

  // A sobreposição escura (atrás do menu aberto) é criada aqui: o menu e o topo
  // são trocados pelo servidor como peças inteiras e não têm lugar para ela.
  const sobreposicao = document.createElement('div');
  sobreposicao.className = 'mobile-overlay';
  sobreposicao.id = 'mobileOverlay';
  document.body.appendChild(sobreposicao);

  function abrir(aberto) {
    menu.classList.toggle('open', aberto);
    sobreposicao.classList.toggle('active', aberto);
    botao.setAttribute('aria-expanded', String(aberto));
    botao.setAttribute('aria-label', aberto ? 'Fechar o menu' : 'Abrir o menu');
  }

  botao.addEventListener('click', () => abrir(!menu.classList.contains('open')));
  sobreposicao.addEventListener('click', () => abrir(false));
  document.addEventListener('keydown', e => { if (e.key === 'Escape') abrir(false); });
});
