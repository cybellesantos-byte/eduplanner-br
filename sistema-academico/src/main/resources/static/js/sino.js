/*
  O sino do topo: pergunta ao servidor quantos avisos a pessoa tem e mostra o número.
  Os avisos em si ficam em /notificacoes. Sem JavaScript, o sino continua sendo um link
  para essa página, só que sem o número.
*/
document.addEventListener('DOMContentLoaded', () => {
  const sino = document.getElementById('sino');
  const contagem = document.getElementById('sinoContagem');

  if (!sino || !contagem) return;

  fetch('/notificacoes/resumo', { credentials: 'same-origin', headers: { Accept: 'application/json' } })
    .then(resposta => (resposta.ok ? resposta.json() : null))
    .then(resumo => {
      if (!resumo || !resumo.total) return;

      contagem.textContent = resumo.total > 9 ? '9+' : String(resumo.total);
      contagem.hidden = false;
      sino.classList.toggle('sino--urgente', resumo.urgentes > 0);
      sino.setAttribute('aria-label',
        'Notificações: ' + resumo.total + (resumo.total === 1 ? ' aviso' : ' avisos'));
    })
    .catch(() => {});
});

/*
  Sair: antes, desliga as notificações deste aparelho. Sem isso, num computador compartilhado a próxima
  pessoa continuaria vendo os avisos da conta que saiu. Fica aqui porque este arquivo está em todas as
  telas que têm o botão Sair.
*/
document.addEventListener('submit', evento => {
  const formulario = evento.target;

  if (!formulario.matches('.form-sair') || !('serviceWorker' in navigator)) return;

  evento.preventDefault();

  const desligar = async () => {
    const registro = await navigator.serviceWorker.getRegistration();
    const inscricao = registro && registro.pushManager && await registro.pushManager.getSubscription();
    if (!inscricao) return;

    await fetch('/push/cancelar', {
      method: 'POST',
      credentials: 'same-origin',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ endpoint: inscricao.endpoint })
    }).catch(() => {});
    await inscricao.unsubscribe();
  };

  // Sair nunca pode ficar preso: se o navegador demorar, segue depois de 3 segundos.
  Promise.race([desligar(), new Promise(pronto => setTimeout(pronto, 3000))])
    .catch(() => {})
    .then(() => formulario.submit());
});

/*
  O botão de sol e lua do topo: troca entre claro e escuro na hora e guarda a escolha na conta.
  "Seguir o computador" continua disponível em Configurações.
*/
document.addEventListener('DOMContentLoaded', () => {
  const botao = document.getElementById('botaoTema');
  if (!botao) return;

  const pagina = document.documentElement;
  const computadorEscuro = window.matchMedia('(prefers-color-scheme: dark)');
  const estaEscuro = () => pagina.dataset.modo === 'escuro'
    || (pagina.dataset.modo === 'automatico' && computadorEscuro.matches);

  const desenhar = () => {
    botao.querySelector('i').className = estaEscuro() ? 'bi bi-sun-fill' : 'bi bi-moon-fill';
    const acao = estaEscuro() ? 'Usar o modo claro' : 'Usar o modo escuro';
    botao.setAttribute('aria-label', acao);
    botao.title = acao;
  };

  botao.addEventListener('click', () => {
    const modo = estaEscuro() ? 'claro' : 'escuro';
    pagina.dataset.modo = modo;

    const opcao = document.querySelector('input[name="temaModo"][value="' + modo + '"]');
    if (opcao) opcao.checked = true;

    fetch('/configuracoes/modo', {
      method: 'POST',
      credentials: 'same-origin',
      headers: { Accept: 'application/json' },
      body: new URLSearchParams({ temaModo: modo })
    })
      .then(resposta => { if (!resposta.ok) throw new Error('recusado'); })
      .catch(() => location.reload());
  });

  // Também acompanha a escolha feita em Configurações e a troca de tema do computador.
  new MutationObserver(desenhar).observe(pagina, { attributes: true, attributeFilter: ['data-modo'] });
  computadorEscuro.addEventListener('change', desenhar);

  botao.hidden = false;
  desenhar();
});
