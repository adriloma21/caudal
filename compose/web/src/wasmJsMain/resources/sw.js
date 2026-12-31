// Para abrir Caudal sin internet. Los .wasm llevan su huella en el nombre, así que nunca cambian: se bajan una vez.
// Lo demás se pide siempre primero a la red, y así nunca se queda una versión vieja.
const CACHE = 'caudal'
const BASE = ['./', 'arranque.js', 'caudal.js', 'archivo.ttf', 'synergym.png', 'version.txt', 'notas.json', 'icono.svg', 'manifest.webmanifest', 'iconos/icono-192.png']

// una página de error no puede quedarse guardada en el sitio de un .wasm
const vale = (u, r) => r.ok && (!String(u).endsWith('.wasm') || r.headers.get('content-type') === 'application/wasm')

// si el navegador se quedó con una mala, se vuelve a pedir saltándose lo que tenga guardado
const deLaRed = (pedido, url) => fetch(pedido).then((r) => (vale(url, r) ? r : fetch(pedido.url, { cache: 'reload' })))

self.addEventListener('install', (e) => e.waitUntil(caches.open(CACHE).then((c) => c.addAll(BASE)).then(() => self.skipWaiting())))
self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()))
self.addEventListener('message', (e) => {
  // los .wasm que usa esta versión: se guardan, y se tiran los de las anteriores
  const usados = e.data
  if (!Array.isArray(usados) || !usados.length) return
  e.waitUntil(caches.open(CACHE).then(async (c) => {
    for (const p of await c.keys()) if (p.url.endsWith('.wasm') && !usados.includes(p.url)) await c.delete(p)
    for (const u of usados) {
      const ya = await c.match(u)
      if (ya && vale(u, ya)) continue
      const r = await fetch(u)
      if (vale(u, r)) await c.put(u, r)
    }
  }))
})
self.addEventListener('fetch', (e) => {
  const pedido = e.request, url = new URL(pedido.url)
  // lo de fuera (precios, Google) y el intermediario no pasan por aquí
  if (pedido.method !== 'GET' || url.origin !== self.location.origin || !url.href.startsWith(self.registration.scope)) return
  const guardar = (r) => { if (vale(url, r)) { const copia = r.clone(); e.waitUntil(caches.open(CACHE).then((c) => c.put(url.origin + url.pathname, copia))) } return r }
  const guardada = () => caches.match(pedido, { ignoreSearch: true })
  if (url.pathname.endsWith('.wasm')) return e.respondWith(guardada().then((r) => (r && vale(url, r) ? r : deLaRed(pedido, url).then(guardar))))
  e.respondWith(fetch(pedido).then(guardar).catch(() => guardada().then((r) => r || Response.error())))
})
