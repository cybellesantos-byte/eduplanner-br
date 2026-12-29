/*
  Tela do Cronômetro: faz o relógio ANDAR e avisa quando uma fase termina.

  Quem guarda o tempo de verdade é o servidor (a hora em que o relógio foi ligado). Esta tela só recebe do
  servidor "faltam tantos segundos" e vai contando de segundo em segundo. Como o navegador pode atrasar um
  relógio numa aba escondida, a tela pergunta de novo ao servidor (GET /cronometro/estado) quando você volta
  para ela e de minuto em minuto. Assim o número na tela nunca se afasta do tempo verdadeiro.

  Sem JavaScript, a página mostra o tempo do momento em que foi aberta e os botões continuam funcionando.
*/
(() => {
  'use strict';

  // Atalhos do Pomodoro: um toque preenche foco, pausa e pausa longa.
  for (const atalho of document.querySelectorAll('[data-atalho]')) {
    atalho.addEventListener('click', () => {
      document.getElementById('cronoFoco').value = atalho.dataset.foco;
      document.getElementById('cronoPausa').value = atalho.dataset.pausa;
      document.getElementById('cronoPausaLonga').value = atalho.dataset.longa;
    });
  }

  const painel = document.querySelector('[data-crono]');
  if (!painel) return; // nenhum cronômetro ligado: nada para fazer

  const mostrador = painel.querySelector('[data-relogio]');
  const rotuloDaFase = painel.querySelector('[data-fase-nome]');
  const rotuloDoCiclo = painel.querySelector('[data-ciclo]');
  const extras = painel.querySelector('[data-extras]');
  const botaoDoSom = painel.querySelector('[data-som]');
  const textoDoSom = painel.querySelector('[data-som-texto]');
  const botaoDeNotificar = painel.querySelector('[data-notificar]');
  const tituloOriginal = document.title;

  const MODO = painel.dataset.modo;

  // O que o servidor disse por último + o instante (no relógio do navegador) em que disse.
  let estado = {
    rodando: painel.dataset.rodando === 'true',
    sentido: painel.dataset.sentido,
    relogioSeg: Number(painel.dataset.relogioSeg),
    fase: painel.dataset.fase || null,
    ciclo: Number(painel.dataset.ciclo || 0),
    recebidoEm: performance.now()
  };

  let tratandoOFim = false;

  // ------------------------------------------------------------- a conta

  function segundosAgora() {
    if (!estado.rodando) return estado.relogioSeg;

    const passou = (performance.now() - estado.recebidoEm) / 1000;

    return estado.sentido === 'desce'
      ? Math.max(0, estado.relogioSeg - passou)
      : estado.relogioSeg + passou;
  }

  function formatar(segundos) {
    const s = Math.max(0, Math.floor(segundos));
    const horas = Math.floor(s / 3600);
    const minutos = Math.floor((s % 3600) / 60);
    const resto = s % 60;
    const dois = n => String(n).padStart(2, '0');

    return horas > 0 ? horas + ':' + dois(minutos) + ':' + dois(resto) : dois(minutos) + ':' + dois(resto);
  }

  function desenhar() {
    const bruto = segundosAgora();

    // Contando para baixo, mostra o teto (0,4 s restantes ainda é "00:01"); para cima, mostra o piso.
    const mostrado = estado.sentido === 'desce' ? Math.ceil(bruto) : Math.floor(bruto);
    const texto = formatar(mostrado);

    if (mostrador.textContent !== texto) mostrador.textContent = texto;

    // A aba mostra o tempo também, para quem está em outra janela.
    document.title = (estado.rodando ? texto + ' · ' : 'Pausado · ') + tituloOriginal;

    if (estado.rodando && estado.sentido === 'desce' && bruto <= 0) aoChegarAZero();
  }

  // ----------------------------------------------------- falar com o servidor

  async function buscarEstado() {
    try {
      const resposta = await fetch('/cronometro/estado', {
        credentials: 'same-origin',
        headers: { Accept: 'application/json' }
      });

      return resposta.ok ? await resposta.json() : null;
    } catch (erro) {
      return null;
    }
  }

  function aplicar(novo) {
    estado = {
      rodando: novo.rodando,
      sentido: novo.sentido,
      relogioSeg: novo.relogioSeg,
      fase: novo.fase || null,
      ciclo: novo.ciclo || 0,
      recebidoEm: performance.now()
    };

    if (rotuloDaFase) rotuloDaFase.textContent = novo.faseRotulo || (estado.fase === 'PAUSA' ? 'Pausa' : 'Foco');
    if (rotuloDoCiclo) rotuloDoCiclo.textContent = 'ciclo ' + estado.ciclo;

    painel.classList.toggle('crono-painel--pausa-pomodoro', estado.fase === 'PAUSA');
    painel.dataset.rodando = String(estado.rodando);

    desenhar();
  }

  /** Acerta o relógio com o servidor. Se o cronômetro já acabou lá, recarrega para mostrar o histórico. */
  async function sincronizar() {
    const novo = await buscarEstado();
    if (!novo) return;

    if (!novo.ativa) {
      location.reload();
      return;
    }

    aplicar(novo);
  }

  // ------------------------------------------------------------ fim da fase

  function esperar(ms) {
    return new Promise(resolver => setTimeout(resolver, ms));
  }

  async function aoChegarAZero() {
    if (tratandoOFim) return;
    tratandoOFim = true;

    const faseQueAcabou = estado.fase;

    avisar(faseQueAcabou);

    // O servidor pode demorar uma fração de segundo para "virar": tenta algumas vezes antes de desistir.
    for (let tentativa = 0; tentativa < 6; tentativa++) {
      await esperar(1000);

      const novo = await buscarEstado();
      if (!novo) continue;

      if (!novo.ativa) {
        location.reload(); // a regressiva acabou: o histórico mostra a sessão
        return;
      }

      if (novo.fase !== faseQueAcabou) {
        aplicar(novo); // Pomodoro: virou de foco para pausa (ou o contrário)
        tratandoOFim = false;
        return;
      }
    }

    location.reload();
  }

  // ----------------------------------------------------------------- avisos

  let audio = null;

  function somLigado() {
    try {
      return localStorage.getItem('cronometroSom') !== 'desligado';
    } catch (erro) {
      return true;
    }
  }

  function destravarSom() {
    if (!audio && 'AudioContext' in window) {
      try { audio = new AudioContext(); } catch (erro) { audio = null; }
    }

    if (audio && audio.state === 'suspended') audio.resume().catch(() => {});
  }

  /** Três notinhas curtas. Se o navegador ainda não deixou tocar som, simplesmente não toca. */
  function tocar() {
    if (!somLigado() || !audio || audio.state !== 'running') return;

    [0, 0.22, 0.44].forEach((atraso, i) => {
      const oscilador = audio.createOscillator();
      const volume = audio.createGain();
      const inicio = audio.currentTime + atraso;

      oscilador.type = 'sine';
      oscilador.frequency.value = i === 2 ? 880 : 660;
      volume.gain.setValueAtTime(0.0001, inicio);
      volume.gain.exponentialRampToValueAtTime(0.25, inicio + 0.02);
      volume.gain.exponentialRampToValueAtTime(0.0001, inicio + 0.18);

      oscilador.connect(volume);
      volume.connect(audio.destination);
      oscilador.start(inicio);
      oscilador.stop(inicio + 0.2);
    });
  }

  function mensagemDeFim(fase) {
    if (MODO === 'POMODORO') return fase === 'FOCO' ? 'Hora da pausa!' : 'Pausa terminou: volte ao foco!';

    return 'O tempo acabou!';
  }

  function avisar(fase) {
    const mensagem = mensagemDeFim(fase);

    tocar();
    document.title = mensagem + ' · ' + tituloOriginal;

    if ('Notification' in window && Notification.permission === 'granted') {
      try { new Notification('EduPlanner', { body: mensagem }); } catch (erro) { /* sem notificação */ }
    }
  }

  // --------------------------------------------------------- botões extras

  extras.hidden = false;

  function mostrarSom() {
    const ligado = somLigado();

    botaoDoSom.setAttribute('aria-pressed', String(ligado));
    textoDoSom.textContent = ligado ? 'Som: ligado' : 'Som: desligado';
    botaoDoSom.querySelector('i').className = ligado ? 'bi bi-volume-up' : 'bi bi-volume-mute';
  }

  botaoDoSom.addEventListener('click', () => {
    destravarSom();

    try {
      localStorage.setItem('cronometroSom', somLigado() ? 'desligado' : 'ligado');
    } catch (erro) { /* sem armazenamento: o interruptor vale só até recarregar */ }

    mostrarSom();
    if (somLigado()) tocar(); // um toquinho de teste
  });

  mostrarSom();

  // O navegador só deixa tocar som depois de a pessoa mexer na página: o primeiro toque/clique destrava.
  document.addEventListener('pointerdown', destravarSom, { once: true });

  if ('Notification' in window && Notification.permission === 'default') {
    botaoDeNotificar.hidden = false;

    botaoDeNotificar.addEventListener('click', async () => {
      await Notification.requestPermission();
      botaoDeNotificar.hidden = Notification.permission !== 'default';
    });
  }

  // ---------------------------------------------------------------- partida

  desenhar();
  setInterval(desenhar, 250);

  // Voltou para a aba (ou o computador acordou): pergunta a hora certa ao servidor.
  document.addEventListener('visibilitychange', () => {
    if (document.visibilityState === 'visible') sincronizar();
  });

  // E, de minuto em minuto, confere se o relógio continua certo.
  setInterval(() => {
    if (document.visibilityState === 'visible' && estado.rodando) sincronizar();
  }, 60000);
})();
