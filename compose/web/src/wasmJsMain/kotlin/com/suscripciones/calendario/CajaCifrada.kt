package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.objeto
import com.suscripciones.calendario.datos.texto
import kotlin.js.Promise
import kotlinx.coroutines.await

/*
 * Lo que se guarda en el navegador va cifrado con AES-256-GCM. La llave la crea el propio navegador y la guarda él
 * (IndexedDB) marcada para que nadie pueda sacarla, tampoco esta página: solo se le puede pedir que cifre y descifre.
 * No protege de quien ya puede abrir Caudal en este navegador; para eso está el bloqueo.
 *
 * El navegador cifra sin prisa y la app guarda en el acto, así que todo se descifra al abrir, se trabaja en memoria
 * y cada cambio se cifra y se escribe detrás, en orden.
 */

/** Abre la llave (o la crea la primera vez) y todo lo que haya con ese prefijo. Lo que siga sin cifrar se cifra. */
private fun abrirArca(prefijo: String): Promise<JsAny> = js(
    """(async () => {
        const MARCA = 'c1.', azar = n => crypto.getRandomValues(new Uint8Array(n));
        const a64 = b => { let s = ''; for (let i = 0; i < b.length; i += 32768) s += String.fromCharCode.apply(null, b.subarray(i, i + 32768)); return btoa(s); };
        const de64 = t => Uint8Array.from(atob(t), c => c.charCodeAt(0));
        const nueva = await crypto.subtle.generateKey({ name: 'AES-GCM', length: 256 }, false, ['encrypt', 'decrypt']);
        const base = await new Promise((si, no) => {
            const p = indexedDB.open('caudal', 1);
            p.onupgradeneeded = () => p.result.createObjectStore('llaves');
            p.onsuccess = () => si(p.result); p.onerror = () => no(p.error);
        });
        const llave = await new Promise((si, no) => {
            const t = base.transaction('llaves', 'readwrite', { durability: 'strict' }), s = t.objectStore('llaves'), g = s.get('datos');
            let esta;
            g.onsuccess = () => { esta = g.result; if (!esta) { esta = nueva; s.put(nueva, 'datos'); } };
            t.oncomplete = () => si(esta); t.onabort = t.onerror = () => no(t.error);
        });
        base.close();
        // el nombre va autenticado: un valor no se puede poner en el sitio de otro
        const como = (clave, iv) => ({ name: 'AES-GCM', iv, additionalData: new TextEncoder().encode(clave) });
        const cifrar = async (clave, valor) => {
            const iv = azar(12), c = new Uint8Array(await crypto.subtle.encrypt(como(clave, iv), llave, new TextEncoder().encode(valor)));
            const todo = new Uint8Array(12 + c.length); todo.set(iv); todo.set(c, 12);
            return MARCA + a64(todo);
        };
        const valores = {};
        for (const clave of Object.keys(localStorage).filter(k => k.startsWith(prefijo))) {
            const valor = localStorage.getItem(clave);
            if (valor === null) continue;
            if (!valor.startsWith(MARCA)) { valores[clave.slice(prefijo.length)] = valor; localStorage.setItem(clave, await cifrar(clave, valor)); continue; }
            // si no se puede abrir se deja como está: arriba se verá que no se entiende y se apartará sin perderlo
            try { const b = de64(valor.slice(3)); valores[clave.slice(prefijo.length)] = new TextDecoder().decode(await crypto.subtle.decrypt(como(clave, b.subarray(0, 12)), llave, b.subarray(12))); }
            catch (e) { valores[clave.slice(prefijo.length)] = valor; }
        }
        return { valores: JSON.stringify(valores), cifrar, cola: Promise.resolve() };
    })()""",
)
private fun valoresDe(arca: JsAny): String = js("arca.valores")
private fun meterEn(arca: JsAny, clave: String, valor: String?, alFallar: () -> Unit): Unit = js(
    """{ arca.cola = arca.cola.then(async () => {
        const c = valor === null ? null : await arca.cifrar(clave, valor);
        if (window.caudalRelevada === true) return;
        if (c === null) localStorage.removeItem(clave); else localStorage.setItem(clave, c);
    }).catch(e => { console.error(e); alFallar(); }); }""",
)

/** Se ha abierto Caudal en otra pestaña: esta ya no guarda nada. */
internal fun relevada(): Boolean = js("window.caudalRelevada === true")

class CajaCifrada private constructor(private val prefijo: String, private val arca: JsAny) : Caja {
    private val valores: MutableMap<String, String> = analizar(valoresDe(arca)).objeto()?.mapNotNull { (k, v) -> v.texto()?.let { k to it } }?.toMap().orEmpty().toMutableMap()
    /** El navegador no ha dejado escribir, casi siempre por falta de sitio. */
    var alFallar: () -> Unit = {}

    override fun leer(clave: String): String? = valores[clave]
    /** false si manda otra pestaña. Si luego no cabe, avisa con `alFallar`. */
    override fun escribir(clave: String, valor: String?): Boolean {
        if (relevada()) return false
        if (valores[clave] == valor) return true
        if (valor == null) valores.remove(clave) else valores[clave] = valor
        meterEn(arca, prefijo + clave, valor) { alFallar() }
        return true
    }

    companion object { suspend fun abrir(prefijo: String): CajaCifrada { val arca: JsAny = abrirArca(prefijo).await(); return CajaCifrada(prefijo, arca) } }
}
