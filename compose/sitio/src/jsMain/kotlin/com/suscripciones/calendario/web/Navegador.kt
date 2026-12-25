package com.suscripciones.calendario.web

import kotlin.js.Promise
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.await
import org.w3c.dom.HTMLAnchorElement

/* Lo que se le pide al navegador. */

internal class Contestado(val codigo: Int, val texto: String)

private fun pide(direccion: String, metodo: String, cabeceras: dynamic, cuerpo: String?): Promise<dynamic> = js(
    "fetch(direccion, { method: metodo, headers: cabeceras, body: cuerpo, cache: 'no-store', referrerPolicy: 'no-referrer', credentials: direccion.indexOf('api/') === 0 ? 'same-origin' : 'omit' }).then(function (r) { return r.text().then(function (t) { return { c: r.status, t: t }; }); })",
)

/** Falla si no se llega. */
internal suspend fun pedirHttp(direccion: String, metodo: String = "GET", cabeceras: Map<String, String> = emptyMap(), cuerpo: String? = null): Contestado {
    val c: dynamic = js("({})"); for ((k, v) in cabeceras) c[k] = v
    val r: dynamic = pide(direccion, metodo, c, cuerpo).await()
    return Contestado(r.c as Int, r.t as String)
}

internal fun enDireccion(t: String): String = js("encodeURIComponent(t)") as String

private fun url(bytes: ByteArray, tipo: String): String = js("URL.createObjectURL(new Blob([bytes], { type: tipo }))") as String

internal fun descargar(nombre: String, tipo: String, contenido: ByteArray) {
    val a = document.createElement("a") as HTMLAnchorElement
    val u = url(contenido, tipo)
    a.href = u; a.asDynamic().download = nombre
    document.body!!.appendChild(a); a.click(); a.remove()
    window.setTimeout({ js("URL.revokeObjectURL(u)") }, 60_000)
}

/** false si este navegador no sabe compartir archivos. */
internal fun compartir(nombre: String, tipo: String, contenido: ByteArray): Boolean = js(
    "(function () { var f = new File([contenido], nombre, { type: tipo }); if (!navigator.canShare || !navigator.canShare({ files: [f] })) return false; navigator.share({ files: [f] }).catch(function () {}); return true; })()",
) as Boolean

internal fun copiar(texto: String) { window.navigator.asDynamic().clipboard?.writeText(texto) }
internal fun abrirFuera(direccion: String) { if (direccion.startsWith("https://")) window.open(direccion, "_blank", "noopener,noreferrer") }

/** Que el navegador no borre lo guardado si anda justo de sitio. Cada uno decide si hace caso. */
internal fun pedirQueNoBorre() { js("if (navigator.storage && navigator.storage.persist) navigator.storage.persist().catch(function () {})") }
