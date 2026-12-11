// Service worker: a App abre sem rede no parque e mostra os títulos guardados (introspeção, secção 6.3).
// Os ficheiros compilados pelo Vite têm nomes com hash: guardam-se na cache à medida que são pedidos.
const CACHE = 'parkride-v4';
const ESSENCIAIS = ['/', '/index.html', '/manifest.webmanifest', '/icone.svg'];

self.addEventListener('install', e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(ESSENCIAIS)).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(
  caches.keys().then(ks => Promise.all(ks.filter(k => k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim())));

self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET' || url.origin !== location.origin) return; // mosaicos do mapa e outros domínios: sem cache
  if (url.pathname.startsWith('/ws') || url.pathname.startsWith('/sim')) return;
  e.respondWith(fetch(e.request).then(r => {
    if (r.ok) { const copia = r.clone(); caches.open(CACHE).then(c => c.put(e.request, copia)); }
    return r;
  }).catch(async () => {
    const guardada = await caches.match(e.request);
    // sem rede, qualquer página da aplicação (/pedido/…, /portal) abre a partir do index.html guardado
    return guardada || (e.request.mode === 'navigate' ? caches.match('/index.html') : Response.error());
  }));
});
