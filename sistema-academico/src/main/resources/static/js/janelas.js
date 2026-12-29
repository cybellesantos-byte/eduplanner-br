/*
  Janelas flutuantes (modais) das telas internas.

  Esta primeira parte cuida da CONFIRMAÇÃO: um formulário marcado com
      data-confirmar="Excluir a tarefa X?"
  não é enviado na hora. Aparece uma janela por cima da tela perguntando se a pessoa
  tem certeza; só quando ela confirma o formulário é enviado.

  CRIAR E EDITAR: um botão marcado com
      data-editar="idDaJanela"  data-acao="/tarefas/7/editar"  data-campo-titulo="..."  ...
  abre a janela <dialog id="idDaJanela"> (que contém um formulário), aponta o formulário
  para data-acao e preenche cada campo cujo nome vem de data-campo-<nome>
  (data-campo-data-entrega preenche o campo dataEntrega). Os valores entram com
  .value, nunca como HTML. Dentro da janela, um botão com data-fechar cancela.
  Para CRIAR, o botão não traz data-campo-* (a janela abre vazia) e aponta data-acao para
  a rota de cadastro; data-janela-titulo e data-janela-botao trocam o título e o botão.

  Atributos opcionais no formulário de confirmação:
      data-confirmar-titulo   título da janela   (padrão: "Confirmar exclusão")
      data-confirmar-botao    texto do botão     (padrão: "Excluir")

  A janela usa o elemento nativo <dialog>, que já traz o que importa de graça:
  a tela atrás fica bloqueada, a tecla Esc fecha e o foco volta para onde estava.
  Sem JavaScript (ou sem <dialog>), o formulário continua funcionando: apenas envia.
*/
(() => {
  'use strict';

  const suportaDialog = typeof HTMLDialogElement === 'function';
  let janela = null;

  function criarJanela() {
    const d = document.createElement('dialog');
    d.className = 'janela';
    d.setAttribute('aria-labelledby', 'janelaTitulo');
    d.setAttribute('aria-describedby', 'janelaTexto');

    // Só estrutura fixa aqui; o texto (que pode ter o nome do item) entra com textContent.
    d.innerHTML =
      '<form method="dialog" class="janela__corpo">' +
        '<h2 class="janela__titulo" id="janelaTitulo"></h2>' +
        '<p class="janela__texto" id="janelaTexto"></p>' +
        '<div class="janela__acoes">' +
          '<button type="submit" value="cancelar" class="btn-outline" autofocus>Cancelar</button>' +
          '<button type="submit" value="confirmar" class="btn-danger" id="janelaConfirmar"></button>' +
        '</div>' +
      '</form>';

    // Clicar no fundo escurecido (fora da caixa) cancela.
    d.addEventListener('click', e => {
      if (e.target === d) d.close('cancelar');
    });

    document.body.appendChild(d);
    return d;
  }

  /** Mostra a janela e devolve uma promessa: true se a pessoa confirmou. */
  function perguntar({ titulo, mensagem, botao }) {
    janela = janela || criarJanela();

    janela.querySelector('#janelaTitulo').textContent = titulo;
    janela.querySelector('#janelaTexto').textContent = mensagem;
    janela.querySelector('#janelaConfirmar').textContent = botao;

    return new Promise(resolver => {
      janela.addEventListener('close', () => resolver(janela.returnValue === 'confirmar'), { once: true });
      janela.returnValue = '';
      janela.showModal();
    });
  }

  // ---------------------------------------------------------------- edição

  /** "campoDataEntrega" -> "dataEntrega" */
  function nomeDoCampo(chave) {
    const resto = chave.slice('campo'.length);
    return resto.charAt(0).toLowerCase() + resto.slice(1);
  }

  function abrirEdicao(botao) {
    const dialogo = document.getElementById(botao.dataset.editar);
    if (!dialogo || !suportaDialog) return;

    const form = dialogo.querySelector('form');

    // O mesmo formulário serve para criar ("Nova tarefa") e editar ("Editar tarefa"): o botão
    // que abriu diz o título e o texto do botão de salvar; sem isso, voltam ao padrão da janela.
    const titulo = dialogo.querySelector('.janela__titulo');
    const rotulo = dialogo.querySelector('[data-rotulo-salvar]');
    if (titulo) {
      titulo.dataset.padrao = titulo.dataset.padrao || titulo.textContent;
      titulo.textContent = botao.dataset.janelaTitulo || titulo.dataset.padrao;
    }
    if (rotulo) {
      rotulo.dataset.padrao = rotulo.dataset.padrao || rotulo.textContent;
      rotulo.textContent = botao.dataset.janelaBotao || rotulo.dataset.padrao;
    }

    // Campo ESCONDIDO não volta ao valor original com reset(): o navegador troca o valor "padrão" dele quando se
    // escreve nele. Por isso o valor original (o que a página trouxe) é guardado na primeira vez e devolvido a
    // cada abertura. Sem isso, "Nova atividade" herdaria a tarefa (tarefaId) da última vez em que o "Planejar"
    // abriu a mesma janela, e a atividade ficaria ligada à tarefa errada sem ninguém perceber.
    const escondidos = form.querySelectorAll('input[type="hidden"]');
    escondidos.forEach(oculto => {
      if (oculto.dataset.padrao === undefined) oculto.dataset.padrao = oculto.value;
    });

    form.reset(); // zera o que sobrou da última edição (campo sem valor no botão fica vazio)
    escondidos.forEach(oculto => { oculto.value = oculto.dataset.padrao; });
    form.action = botao.dataset.acao;

    for (const [chave, valor] of Object.entries(botao.dataset)) {
      if (!chave.startsWith('campo')) continue;
      const campo = form.elements[nomeDoCampo(chave)];
      if (campo) campo.value = valor;
    }

    // Quem abriu já escolheu o dia ("Adicionar atividade neste dia"): o campo do dia não aparece. Ele continua
    // no formulário, com o valor preenchido. Ao editar ou planejar uma tarefa, o campo volta.
    form.querySelectorAll('[data-so-sem-dia-fixo]').forEach(campo => {
      campo.hidden = botao.dataset.diaFixo === 'sim';
    });

    dialogo.showModal();
  }

  document.addEventListener('click', evento => {
    const alvo = evento.target instanceof Element ? evento.target : null;
    if (!alvo) return;

    const editar = alvo.closest('[data-editar]');
    if (editar) {
      abrirEdicao(editar);
      return;
    }

    const fechar = alvo.closest('[data-fechar]');
    if (fechar) {
      fechar.closest('dialog')?.close();
      return;
    }

    // Clicar no fundo escurecido (fora da caixa) fecha a janela de edição.
    if (alvo instanceof HTMLDialogElement && alvo.classList.contains('janela--form')) {
      alvo.close();
    }
  });

  document.addEventListener('submit', evento => {
    const form = evento.target;
    if (!(form instanceof HTMLFormElement) || !form.dataset.confirmar) return;

    // Já confirmado: deixa seguir.
    if (form.dataset.confirmado === 'sim') return;

    evento.preventDefault();

    const dados = {
      titulo: form.dataset.confirmarTitulo || 'Confirmar exclusão',
      mensagem: form.dataset.confirmar,
      botao: form.dataset.confirmarBotao || 'Excluir'
    };

    const decisao = suportaDialog
      ? perguntar(dados)
      : Promise.resolve(window.confirm(dados.mensagem));

    decisao.then(confirmou => {
      if (!confirmou) return;
      form.dataset.confirmado = 'sim';
      form.requestSubmit();
    });
  });
})();
