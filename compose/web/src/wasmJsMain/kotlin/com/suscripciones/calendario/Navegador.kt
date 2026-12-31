package com.suscripciones.calendario

import kotlin.js.Promise
import kotlinx.coroutines.await

/* Lo que se le pide al navegador y al intermediario (compose/intermediario), que pregunta los precios y mantiene Google conectado. */

private fun pide(metodo: String, ruta: String, cabeceras: JsAny, cuerpo: String?): Promise<JsAny> = js(
    "fetch(ruta, { method: metodo, headers: cabeceras, body: cuerpo, cache: 'no-store', redirect: 'error', referrerPolicy: 'no-referrer', credentials: ruta.startsWith('/api/') ? 'same-origin' : 'omit' }).then(async r => ({ c: r.status, t: await r.text() }))",
)
private fun cabecerasVacias(): JsAny = js("({})")
private fun pon(o: JsAny, clave: String, valor: String): Unit = js("{ o[clave] = valor; }")
private fun codigoDe(r: JsAny): Int = js("r.c")
private fun textoDe(r: JsAny): String = js("r.t")
internal fun enDireccion(t: String): String = js("encodeURIComponent(t)")

internal class Contestado(val codigo: Int, val cuerpo: String)

/** Falla si no se llega. */
internal suspend fun pedirHttp(ruta: String, metodo: String = "GET", cabeceras: Map<String, String> = emptyMap(), cuerpo: String? = null): Contestado {
    val c = cabecerasVacias(); for ((k, v) in cabeceras) pon(c, k, v)
    val r: JsAny = pide(metodo, ruta, c, cuerpo).await()
    return Contestado(codigoDe(r), textoDe(r))
}
internal suspend fun alIntermediario(metodo: String, ruta: String) = pedirHttp(ruta, metodo, mapOf("X-Caudal" to "1"))
