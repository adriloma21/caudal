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
