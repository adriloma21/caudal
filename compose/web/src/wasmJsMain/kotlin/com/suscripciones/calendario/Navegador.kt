package com.suscripciones.calendario

import kotlin.js.Promise
import kotlinx.coroutines.await

/* Lo que se le pide al navegador y al ayudante, el servidor que guarda los datos y pregunta los precios. Todavía no hay ninguno: ver LEEME.md. */

private fun ahoraMismo(metodo: String, ruta: String, cuerpo: String?): JsAny = js(
    """(() => {
        try {
            const x = new XMLHttpRequest(); x.open(metodo, ruta, false); x.setRequestHeader('X-Caudal', '1'); x.send(cuerpo);
            return { c: x.status, t: x.responseText };
        } catch (e) { return { c: 0, t: '' }; }
    })()""",
)
private fun pide(metodo: String, ruta: String, cabeceras: JsAny, cuerpo: String?): Promise<JsAny> = js(
    "fetch(ruta, { method: metodo, headers: cabeceras, body: cuerpo, cache: 'no-store', redirect: 'error', referrerPolicy: 'no-referrer' }).then(async r => ({ c: r.status, t: await r.text() }))",
)
private fun cabecerasVacias(): JsAny = js("({})")
private fun pon(o: JsAny, clave: String, valor: String): Unit = js("{ o[clave] = valor; }")
private fun codigoDe(r: JsAny): Int = js("r.c")
private fun textoDe(r: JsAny): String = js("r.t")
internal fun enDireccion(t: String): String = js("encodeURIComponent(t)")

internal class Contestado(val codigo: Int, val cuerpo: String)

/** Al ayudante, esperando a que conteste: guardar tiene que saber si de verdad se ha guardado. `codigo` es 0 si no está. */
internal fun alAyudanteYa(metodo: String, ruta: String, cuerpo: String? = null) = ahoraMismo(metodo, ruta, cuerpo).let { Contestado(codigoDe(it), textoDe(it)) }

/** Falla si no se llega. */
internal suspend fun pedirHttp(ruta: String, metodo: String = "GET", cabeceras: Map<String, String> = emptyMap(), cuerpo: String? = null): Contestado {
    val c = cabecerasVacias(); for ((k, v) in cabeceras) pon(c, k, v)
    val r: JsAny = pide(metodo, ruta, c, cuerpo).await()
    return Contestado(codigoDe(r), textoDe(r))
}
internal suspend fun alAyudante(metodo: String, ruta: String) = pedirHttp(ruta, metodo, mapOf("X-Caudal" to "1"))

private fun bajaBytes(ruta: String): Promise<JsAny> = js(
    "fetch(ruta).then(async r => { if (!r.ok) throw new Error(ruta); const b = new Uint8Array(await r.arrayBuffer()); let s = ''; for (let i = 0; i < b.length; i += 32768) s += String.fromCharCode.apply(null, b.subarray(i, i + 32768)); return btoa(s); })",
)

/** Un archivo de los que acompañan a la web. */
internal suspend fun recurso(nombre: String): ByteArray {
    val r: JsAny = bajaBytes(nombre).await()
    return kotlin.io.encoding.Base64.Default.decode(r.toString())
}
