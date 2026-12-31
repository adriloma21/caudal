// Caudal solo guarda desde una pestaña: la última que se abre releva a las demás, para que no se pisen los cambios.
if ('BroadcastChannel' in window) {
  const canal = new BroadcastChannel('caudal')
  canal.onmessage = () => {
    window.caudalRelevada = true
    canal.close()
    document.body.innerHTML = '<div id="espera">Caudal se ha abierto en otra pestaña. Recarga esta si quieres usarlo aquí.</div>'
  }
  canal.postMessage('abierta')
}
// sin WebAssembly con recolector no arranca: mejor decirlo que quedarse esperando
if (!('WebAssembly' in window) || !WebAssembly.validate(new Uint8Array([0, 97, 115, 109, 1, 0, 0, 0, 1, 5, 1, 95, 1, 120, 0]))) {
  document.getElementById('espera').textContent = 'Tu navegador es demasiado antiguo para Caudal. Actualízalo o prueba con otro.'
}
// si algún trozo ha llegado mal (al entrar justo mientras se publica una versión), se baja otra vez y se reintenta una sola vez
const noAbre = async () => {
  const espera = document.getElementById('espera')
  if (!espera) return
  let otraVez = false
  try { otraVez = !sessionStorage.getItem('caudal-reintento'); sessionStorage.setItem('caudal-reintento', '1') } catch {}
  if (!otraVez) { espera.textContent = 'Caudal no ha podido abrirse. Comprueba tu conexión y recarga la página.'; return }
  const trozos = [...new Set(performance.getEntriesByType('resource').map((x) => x.name).filter((n) => n.endsWith('.wasm') || n.endsWith('caudal.js')))]
  await Promise.allSettled(trozos.map((u) => fetch(u, { cache: 'reload' }).then((r) => r.blob())))
  location.reload()
}
addEventListener('unhandledrejection', noAbre)
addEventListener('error', noAbre)
setTimeout(() => { if (!document.getElementById('espera')) try { sessionStorage.removeItem('caudal-reintento') } catch {} }, 15000)
if ('serviceWorker' in navigator && window.isSecureContext) {
  navigator.serviceWorker.register('sw.js').catch(() => {})
  // cuando ya se ha abierto, se le dice qué .wasm guardar para la próxima vez
  addEventListener('load', () => setTimeout(async () => {
    const r = await navigator.serviceWorker.ready
    r.active?.postMessage([...new Set(performance.getEntriesByType('resource').map((x) => x.name).filter((n) => n.endsWith('.wasm')))])
  }, 15000))
}
