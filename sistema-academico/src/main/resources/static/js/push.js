/*
  Ativar as notificações do EduPlanner NESTE aparelho (tela de Configurações).

  Passos: o navegador pede permissão -> registra o service worker (/sw.js) -> cria a
  inscrição de push com a chave pública do servidor -> o servidor guarda o aparelho
  (POST /push/inscrever). Daí o servidor consegue mandar notificações mesmo com o site fechado.

  Sem suporte do navegador, sem as chaves no servidor ou com a permissão bloqueada, a tela
  explica o motivo em vez de falhar em silêncio.
*/
(() => {
  'use strict';

  const raiz = document.getElementById('aparelho');
  if (!raiz) return;

  const texto = document.getElementById('aparelhoTexto');
  const ativar = document.getElementById('aparelhoAtivar');
  const testar = document.getElementById('aparelhoTeste');
  const desativar = document.getElementById('aparelhoDesativar');

  let registro = null;
  let chavePublica = '';

  function mostrar(mensagem, { ativo, podeAtivar }) {
    texto.textContent = mensagem;
    ativar.hidden = !podeAtivar;
    testar.hidden = !ativo;
    desativar.hidden = !ativo;
  }

  /** A chave pública vem em Base64 "url-safe"; o navegador quer bytes. */
  function chaveEmBytes(base64) {
    const preenchida = (base64 + '='.repeat((4 - (base64.length % 4)) % 4)).replace(/-/g, '+').replace(/_/g, '/');
    const bruto = atob(preenchida);
    return Uint8Array.from(bruto, c => c.charCodeAt(0));
  }

  function enviar(caminho, corpo) {
    return fetch(caminho, {
      method: 'POST',
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(corpo || {})
    });
  }

  /** A inscrição foi feita com a chave pública que o servidor tem hoje? */
  function ehDaChaveAtual(inscricao) {
    const feita = inscricao.options && inscricao.options.applicationServerKey;
    if (!feita) return true; // o navegador não informa: não dá para comparar, segue

    const atual = chaveEmBytes(chavePublica);
    const antiga = new Uint8Array(feita);

    return antiga.length === atual.length && antiga.every((byte, i) => byte === atual[i]);
  }

  async function atualizar() {
    let inscricao = await registro.pushManager.getSubscription();

    // Se o servidor trocou de chaves, a inscrição antiga não recebe mais nada: descarta,
    // e a pessoa só precisa clicar em "Ativar" de novo (em vez de ver "ativado" sem receber).
    if (inscricao && !ehDaChaveAtual(inscricao)) {
      await inscricao.unsubscribe();
      inscricao = null;
    }

    if (inscricao) {
      // Reenvia ao servidor: conserta o caso de o servidor ter perdido o aparelho ou de a
      // mesma pessoa ter trocado de conta neste navegador. Não muda nada se já estiver certo.
      await enviar('/push/inscrever', inscricao.toJSON());
      mostrar('Ativado neste aparelho. Os avisos chegam como notificação, mesmo com o site fechado.',
        { ativo: true, podeAtivar: false });
      return;
    }

    if (Notification.permission === 'denied') {
      mostrar('As notificações estão bloqueadas neste navegador. Libere nas configurações do site '
        + '(o cadeado ao lado do endereço) e recarregue a página.', { ativo: false, podeAtivar: false });
      return;
    }

    mostrar('Receba os avisos como notificação neste aparelho, mesmo com o site fechado.',
      { ativo: false, podeAtivar: true });
  }

  ativar.addEventListener('click', async () => {
    ativar.disabled = true;

    try {
      const permissao = await Notification.requestPermission();

      if (permissao !== 'granted') {
        await atualizar();
        return;
      }

      await registro.pushManager.subscribe({
        userVisibleOnly: true,
        applicationServerKey: chaveEmBytes(chavePublica)
      });

      await atualizar();
    } catch (erro) {
      mostrar('Não foi possível ativar neste aparelho. Tente de novo.', { ativo: false, podeAtivar: true });
    } finally {
      ativar.disabled = false;
    }
  });

  desativar.addEventListener('click', async () => {
    const inscricao = await registro.pushManager.getSubscription();

    if (inscricao) {
      await enviar('/push/cancelar', { endpoint: inscricao.endpoint });
      await inscricao.unsubscribe();
    }

    await atualizar();
  });

  testar.addEventListener('click', async () => {
    testar.disabled = true;

    try {
      const resposta = await enviar('/push/teste');
      const dados = resposta.ok ? await resposta.json() : { entregues: 0 };

      texto.textContent = dados.entregues > 0
        ? 'Notificação de teste enviada. Ela deve aparecer em instantes.'
        : 'O teste não chegou a nenhum aparelho. Tente desativar e ativar de novo.';
    } finally {
      testar.disabled = false;
    }
  });

  (async () => {
    if (!('serviceWorker' in navigator) || !('PushManager' in window) || !('Notification' in window)) {
      mostrar('Este navegador não oferece notificações no aparelho.', { ativo: false, podeAtivar: false });
      return;
    }

    try {
      const estado = await (await fetch('/push/estado', { credentials: 'same-origin' })).json();

      if (!estado.disponivel) {
        mostrar('As notificações no aparelho não estão disponíveis no momento.',
          { ativo: false, podeAtivar: false });
        return;
      }

      chavePublica = estado.chave;
      registro = await navigator.serviceWorker.register('/sw.js');
      await navigator.serviceWorker.ready;

      await atualizar();
    } catch (erro) {
      mostrar('Não foi possível preparar as notificações neste navegador.', { ativo: false, podeAtivar: false });
    }
  })();
})();
