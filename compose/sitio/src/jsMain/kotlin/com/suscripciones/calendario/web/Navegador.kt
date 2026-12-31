package com.suscripciones.calendario.web

import kotlin.js.Promise
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.await
import org.w3c.dom.HTMLAnchorElement

/* Lo que se le pide al navegador. */

internal class Contestado(val codigo: Int, val cuerpo: String)

private fun pide(direccion: String, metodo: String, cabeceras: dynamic, cuerpo: String?): Promise<dynamic> = js(
    "fetch(direccion, { method: metodo, headers: cabeceras, body: cuerpo, cache: 'no-store', redirect: 'error', referrerPolicy: 'no-referrer', credentials: direccion.indexOf('/api/') === 0 ? 'same-origin' : 'omit' }).then(function (r) { return r.text().then(function (t) { return { c: r.status, t: t }; }); })",
)

/** Falla si no se llega. */
internal suspend fun pedirHttp(direccion: String, metodo: String = "GET", cabeceras: Map<String, String> = emptyMap(), cuerpo: String? = null): Contestado {
    val c: dynamic = js("({})"); for ((k, v) in cabeceras) c[k] = v
    val r: dynamic = pide(direccion, metodo, c, cuerpo).await()
    return Contestado(r.c as Int, r.t as String)
}

/** Al servidor de Caudal (compose/intermediario): los precios que no contestan a una web y el permiso de Google. */
internal suspend fun alIntermediario(metodo: String, ruta: String) = pedirHttp(ruta, metodo, mapOf("X-Caudal" to "1"))

internal fun enDireccion(t: String): String = js("encodeURIComponent(t)") as String

private fun url(bytes: ByteArray, tipo: String): String = js("URL.createObjectURL(new Blob([bytes], { type: tipo }))") as String

internal fun descargar(nombre: String, tipo: String, contenido: ByteArray) {
    val a = document.createElement("a") as HTMLAnchorElement
    val u = url(contenido, tipo)
    a.href = u; a.asDynamic().download = nombre
    document.body!!.appendChild(a); a.click(); a.remove()
    window.setTimeout({ js("URL.revokeObjectURL(u)") }, 60_000)
}

/** Deja elegir un archivo y entrega su texto; nulo si es mayor que `tope` o no se puede leer. Hay que llamarlo desde una pulsación. */
internal fun elegirArchivo(tope: Int, alLeer: (String?) -> Unit) {
    js(
        """var i = document.createElement('input'); i.type = 'file'; i.hidden = true;
        i.onchange = function () { var f = i.files && i.files[0]; i.remove(); if (!f) return; if (f.size > tope) { alLeer(null); return; } f.text().then(function (t) { alLeer(t); }, function () { alLeer(null); }); };
        i.oncancel = function () { i.remove(); };
        document.body.appendChild(i); i.click();""",
    )
}

/** Si este navegador dice que sabe compartir un archivo así. */
internal fun puedeCompartir(nombre: String, tipo: String): Boolean =
    js("!!(window.File && navigator.canShare && navigator.canShare({ files: [new File(['x'], nombre, { type: tipo })] }))") as Boolean

/** false si este navegador no sabe compartir archivos. Si luego se niega a compartirlo, se descarga. */
internal fun compartir(nombre: String, tipo: String, contenido: ByteArray): Boolean =
    lanzarCompartir(nombre, tipo, contenido) { descargar(nombre, tipo, contenido) }

private fun lanzarCompartir(nombre: String, tipo: String, contenido: ByteArray, alNegarse: () -> Unit): Boolean = js(
    "(function () { var f = new File([contenido], nombre, { type: tipo }); if (!navigator.canShare || !navigator.canShare({ files: [f] })) return false; navigator.share({ files: [f] }).catch(function (e) { if (!e || e.name !== 'AbortError') alNegarse(); }); return true; })()",
) as Boolean

internal fun copiar(texto: String) { window.navigator.asDynamic().clipboard?.writeText(texto) }
internal fun abrirFuera(direccion: String) { if (direccion.startsWith("https://")) window.open(direccion, "_blank", "noopener,noreferrer") }

/** Que el navegador no borre lo guardado si anda justo de sitio. Cada uno decide si hace caso. */
internal fun pedirQueNoBorre() { js("if (navigator.storage && navigator.storage.persist) navigator.storage.persist().catch(function () {})") }
/** El menú de compartir del aparato con ese texto; donde no lo hay, se copia. `alCopiar`: para decirlo. */
internal fun compartirTexto(texto: String, alCopiar: () -> Unit) {
    lanzarTexto(texto) { val nav: dynamic = window.navigator.asDynamic(); if (nav.clipboard != null) { nav.clipboard.writeText(texto); alCopiar() } }
}
private fun lanzarTexto(texto: String, alNegarse: () -> Unit) {
    js("if (!navigator.share) alNegarse(); else navigator.share({ text: texto }).catch(function (e) { if (!e || e.name !== 'AbortError') alNegarse(); });")
}
