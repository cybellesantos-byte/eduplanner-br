/*
  Tela de Planejamento: marcar uma atividade (ou uma etapa) como feita SEM recarregar a página.

  O círculo de cada atividade e de cada etapa é um formulário (POST .../concluir). Aqui o envio é
  interceptado: o navegador pede JSON, o servidor grava e devolve as contas novas, e a tela atualiza só o
  que mudou (o risco do item, o "2 de 3" do dia ou das etapas, as barras e o resumo da semana).

  Sem JavaScript, o formulário continua valendo: envia e a tela volta no mesmo dia.
  Se o servidor recusar, a página recarrega para mostrar o que realmente está salvo.
*/
(() => {
  'use strict';

  function texto(seletor, valor) {
    document.querySelectorAll(seletor).forEach(elemento => { elemento.textContent = String(valor); });
  }

  function atualizarContas(contas) {
    texto('[data-dia-feitas]', contas.diaFeitas);
    texto('[data-dia-total]', contas.diaTotal);
    texto('[data-semana-feitas]', contas.semanaFeitas);
    texto('[data-semana-total]', contas.semanaTotal);

    const barraDaSemana = document.querySelector('[data-semana-barra]');
    if (barraDaSemana) barraDaSemana.value = contas.semanaPercentual;

    // A faixa dos dias: o dia que mudou mostra o "2 de 3" e a barra novos.
    const chip = document.querySelector('.plan-dia[data-dia="' + contas.dia + '"]');
    if (chip) {
      const contagem = chip.querySelector('.plan-dia__contagem');
      if (contagem) contagem.textContent = contas.diaTotal === 0 ? 'vazio' : contas.diaFeitas + ' de ' + contas.diaTotal;

      const barra = chip.querySelector('.barra');
      if (barra) barra.value = contas.diaPercentual;
    }
  }

  /** "2 de 3 etapas" / "1 etapa" / "Etapas" (quando não há nenhuma). */
  function textoDeEtapas(feitas, total) {
    if (total === 0) return 'Etapas';
    return feitas + ' de ' + total + (total === 1 ? ' etapa' : ' etapas');
  }

  async function enviar(form) {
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

    return resposta.json();
  }

  function marcarAtividade(form, contas) {
    const item = form.closest('.plan-atividade');
    const botao = form.querySelector('button');
    const titulo = item.querySelector('.plan-atividade__texto b').textContent;

    item.classList.toggle('plan-atividade--feita', contas.concluida);
    botao.setAttribute('aria-pressed', String(contas.concluida));
    botao.setAttribute('aria-label', (contas.concluida ? 'Desmarcar: ' : 'Marcar como feita: ') + titulo);
    form.elements.feita.value = String(!contas.concluida);

    atualizarContas(contas);
  }

  function marcarEtapa(form, contas) {
    const item = form.closest('.plan-etapa');
    const botao = form.querySelector('button');
    const titulo = item.querySelector('.plan-etapa__titulo').textContent;

    item.classList.toggle('plan-etapa--feita', contas.concluida);
    botao.setAttribute('aria-pressed', String(contas.concluida));
    botao.setAttribute('aria-label', (contas.concluida ? 'Desmarcar: ' : 'Marcar como feita: ') + titulo);
    form.elements.feita.value = String(!contas.concluida);

    const resumo = form.closest('.plan-etapas').querySelector('[data-etapas-texto]');
    if (resumo) resumo.textContent = textoDeEtapas(contas.etapasFeitas, contas.etapasTotal);
  }

  document.addEventListener('submit', async evento => {
    const form = evento.target;
    if (!(form instanceof HTMLFormElement)) return;

    const ehAtividade = form.classList.contains('plan-marca');
    const ehEtapa = form.classList.contains('plan-etapa__marca');
    if (!ehAtividade && !ehEtapa) return;

    evento.preventDefault();

    const botao = form.querySelector('button');
    botao.disabled = true;

    try {
      const contas = await enviar(form);

      if (ehAtividade) marcarAtividade(form, contas);
      else marcarEtapa(form, contas);
    } catch (erro) {
      location.reload();
    } finally {
      botao.disabled = false;
    }
  });
})();
