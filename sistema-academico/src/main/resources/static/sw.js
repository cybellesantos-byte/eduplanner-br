/*
  Service worker do EduPlanner: o único trabalho dele é mostrar a notificação que o servidor
  manda (push), mesmo com o site fechado, e abrir a tela certa quando a pessoa clica.

  Fica em /sw.js (na raiz) para valer para o site inteiro. Não guarda nada em cache e não
  intercepta nenhuma requisição.
*/

/** Só caminhos do próprio site: "/tarefas" vale; "//outro-site" e "https://..." não. */
function linkSeguro(link) {
  return typeof link === 'string' && link.startsWith('/') && !link.startsWith('//')
    ? link
    : '/notificacoes';
}

// Uma versão nova deste arquivo passa a valer logo, sem esperar todas as abas fecharem.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', evento => evento.waitUntil(self.clients.claim()));

self.addEventListener('push', evento => {
  let dados = {};

  try {
    dados = evento.data ? evento.data.json() : {};
  } catch (erro) {
    dados = {};
  }

  const titulo = typeof dados.titulo === 'string' && dados.titulo ? dados.titulo : 'EduPlanner';
  const corpo = typeof dados.corpo === 'string' ? dados.corpo : '';

  evento.waitUntil(
    self.registration.showNotification(titulo, {
      body: corpo,
      // Com a mesma "tag", uma notificação nova SUBSTITUI a anterior (não empilha na central).
      // Mas, sem renotify, o Chrome troca em silêncio e a nova não aparece no canto da tela.
      tag: 'eduplanner',
      renotify: true,
      data: { link: linkSeguro(dados.link) }
    })
  );
});

self.addEventListener('notificationclick', evento => {
  evento.notification.close();

  const destino = new URL(linkSeguro(evento.notification.data && evento.notification.data.link), self.location.origin).href;

  evento.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then(janelas => {
      const aberta = janelas.find(janela => janela.url.startsWith(self.location.origin));

      if (aberta) {
        return aberta.navigate(destino).then(janela => janela && janela.focus());
      }

      return self.clients.openWindow(destino);
    })
  );
});
