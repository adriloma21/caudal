// Para abrir Caudal sin internet. Siempre se pide primero a la red, así que nunca se queda una versión vieja.
const CACHE = 'caudal';
const BASE = ['./', 'caudal.js', 'caudal.css', 'archivo.ttf', 'version.txt', 'notas.json', 'gota.svg', 'icono.svg', 'synergym.png', 'manifest.webmanifest', 'iconos/icono-192.png', 'iconos/apple-180.png'];

self.addEventListener('install', (e) => e.waitUntil(caches.open(CACHE).then((c) => c.addAll(BASE)).then(() => self.skipWaiting())));
self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()));
self.addEventListener('fetch', (e) => {
  const pedido = e.request;
  // lo de fuera (precios, Google) no pasa por aquí, ni lo que se le pide al intermediario
  const url = new URL(pedido.url);
  if (pedido.method !== 'GET' || url.origin !== self.location.origin || url.pathname.startsWith('/api/')) return;
  e.respondWith(fetch(pedido).then((r) => {
    if (r.ok) { const copia = r.clone(); e.waitUntil(caches.open(CACHE).then((c) => c.put(pedido, copia))); }
    return r;
  }).catch(() => caches.match(pedido, { ignoreSearch: true }).then((r) => r || Response.error())));
});
