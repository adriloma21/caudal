// Para abrir Caudal sin internet. Siempre se pide primero a la red, así que nunca se queda una versión vieja.
const CACHE = 'caudal'
const BASE = ['./', 'arca.js', 'caudal.js', 'caudal.css', '../archivo-1.woff2', 'archivo.woff2', 'version.txt', 'notas.json', 'gota.svg', 'icono.svg', 'synergym.png', 'manifest.webmanifest', 'iconos/icono-192.png', 'iconos/apple-180.png']
const DE_CAUDAL = new Set(BASE.map((x) => new URL(x, self.registration.scope).href))

self.addEventListener('install', (e) => e.waitUntil(caches.open(CACHE).then((c) => c.addAll(BASE)).then(() => self.skipWaiting())))
// se tira lo que dejaran versiones anteriores y ya no se use
self.addEventListener('activate', (e) => e.waitUntil(caches.open(CACHE)
  .then(async (c) => { for (const p of await c.keys()) if (!DE_CAUDAL.has(p.url)) await c.delete(p) })
  .then(() => self.clients.claim())))
self.addEventListener('fetch', (e) => {
  const pedido = e.request, url = new URL(pedido.url), limpia = url.origin + url.pathname
  // lo de fuera (precios, Google) y el servidor de /api no pasan por aquí
  if (pedido.method !== 'GET' || !DE_CAUDAL.has(limpia)) return
  e.respondWith(fetch(pedido).then((r) => {
    if (r.ok) { const copia = r.clone(); e.waitUntil(caches.open(CACHE).then((c) => c.put(limpia, copia))) }
    return r
  }).catch(() => caches.match(limpia).then((r) => r || Response.error())))
})
