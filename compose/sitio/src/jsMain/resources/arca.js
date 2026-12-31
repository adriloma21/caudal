// El cifrado de lo que se guarda en el navegador; lo usa CajaCifrada.kt.
// AES-256-GCM con una llave que crea el navegador y guarda él (IndexedDB) marcada para que nadie pueda sacarla, tampoco esta página.
window.caudalArca = {
  /** Abre la llave (o la crea la primera vez) y todo lo que haya con ese prefijo. Lo que siga sin cifrar se cifra. */
  async abrir(prefijo) {
    const MARCA = 'c1.', azar = (n) => crypto.getRandomValues(new Uint8Array(n))
    const a64 = (b) => { let s = ''; for (let i = 0; i < b.length; i += 32768) s += String.fromCharCode.apply(null, b.subarray(i, i + 32768)); return btoa(s) }
    const de64 = (t) => Uint8Array.from(atob(t), (c) => c.charCodeAt(0))
    const nueva = await crypto.subtle.generateKey({ name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt'])
    const base = await new Promise((si, no) => {
      const p = indexedDB.open('caudal', 1)
      p.onupgradeneeded = () => p.result.createObjectStore('llaves')
      p.onsuccess = () => si(p.result); p.onerror = () => no(p.error)
    })
    const llave = await new Promise((si, no) => {
      const t = base.transaction('llaves', 'readwrite', { durability: 'strict' }), s = t.objectStore('llaves'), g = s.get('datos')
      let esta
      g.onsuccess = () => { esta = g.result; if (!esta) { esta = nueva; s.put(nueva, 'datos') } }
      t.oncomplete = () => si(esta); t.onabort = t.onerror = () => no(t.error)
    })
    base.close()
    // el nombre va autenticado: un valor no se puede poner en el sitio de otro
    const como = (clave, iv) => ({ name: 'AES-GCM', iv, additionalData: new TextEncoder().encode(clave) })
    const cifrar = async (clave, valor) => {
      const iv = azar(12), c = new Uint8Array(await crypto.subtle.encrypt(como(clave, iv), llave, new TextEncoder().encode(valor)))
      const todo = new Uint8Array(12 + c.length); todo.set(iv); todo.set(c, 12)
      return MARCA + a64(todo)
    }
    const valores = {}
    for (const clave of Object.keys(localStorage).filter((k) => k.startsWith(prefijo))) {
      const valor = localStorage.getItem(clave), nombre = clave.slice(prefijo.length)
      if (valor === null) continue
      if (!valor.startsWith(MARCA)) { valores[nombre] = valor; localStorage.setItem(clave, await cifrar(clave, valor)); continue }
      // si no se puede abrir se deja como está: la app verá que no se entiende y lo apartará sin perderlo
      try { const b = de64(valor.slice(3)); valores[nombre] = new TextDecoder().decode(await crypto.subtle.decrypt(como(clave, b.subarray(0, 12)), llave, b.subarray(12))) }
      catch { valores[nombre] = valor }
    }
    return { valores: JSON.stringify(valores), cifrar, cola: Promise.resolve() }
  },
  /** Cifra y escribe detrás de lo que ya esté en la cola. `valor` nulo: se borra. */
  meter(arca, clave, valor, alFallar) {
    arca.cola = arca.cola.then(async () => {
      const c = valor === null ? null : await arca.cifrar(clave, valor)
      if (window.caudalRelevada === true) return
      if (c === null) localStorage.removeItem(clave); else localStorage.setItem(clave, c)
    }).catch((e) => { console.error(e); alFallar() })
  },
}
