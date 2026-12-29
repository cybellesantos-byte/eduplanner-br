/*
  Depois de adicionar, editar ou excluir algo, a página recarrega. Este arquivo guarda onde a pessoa
  estava e volta para lá, em vez de começar do topo.

  Só vale quando se volta para a MESMA tela, logo em seguida. Se houver mensagem de erro, a página fica
  no topo, para a pessoa conseguir ler.
*/
(() => {
  'use strict';

  const CHAVE = 'posicaoDaTela';
  const VALIDADE = 20000; // milissegundos

  window.addEventListener('pagehide', () => {
    sessionStorage.setItem(CHAVE, JSON.stringify({
      tela: location.pathname,
      y: window.scrollY,
      quando: Date.now()
    }));
  });

  const guardada = JSON.parse(sessionStorage.getItem(CHAVE) || 'null');
  sessionStorage.removeItem(CHAVE);

  if (!guardada || guardada.tela !== location.pathname || Date.now() - guardada.quando > VALIDADE) return;
  if (document.querySelector('.mensagem-erro')) return;

  window.scrollTo({ top: guardada.y, behavior: 'instant' });
})();
