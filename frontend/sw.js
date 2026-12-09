// Service worker: a App funciona sem rede no parque (introspeção, secção 6.3) – os títulos ficam no localStorage.
const CACHE = 'parkride-v3';
const ESSENCIAIS = ['/', '/index.html', '/app.js', '/comum.js', '/estilos.css', '/manifest.webmanifest', '/icone.svg', '/mapa.js', '/portal.js'];
self.addEventListener('install', e => e.waitUntil(caches.open(CACHE).then(c => c.addAll(ESSENCIAIS)).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(
  caches.keys().then(ks => Promise.all(ks.filter(k => k !== CACHE).map(k => caches.delete(k)))).then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
  const url = new URL(e.request.url);
  if (e.request.method !== 'GET' || url.pathname.startsWith('/ws') || url.pathname.startsWith('/sim')) return;
  if (url.hostname.endsWith('tile.openstreetmap.org')) return; // os mosaicos do mapa não vão para a cache
  e.respondWith(fetch(e.request).then(r => {
    const copia = r.clone();
    caches.open(CACHE).then(c => c.put(e.request, copia));
    return r;
  }).catch(() => caches.match(e.request)));
});
