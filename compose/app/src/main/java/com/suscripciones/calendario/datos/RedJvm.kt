package com.suscripciones.calendario.datos

import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.cancellation.CancellationException

/*
 * La red en el móvil y en Windows. Bloquea el hilo mientras espera: se llama siempre fuera de la pantalla.
 * La web pone la suya, con las mismas firmas.
 */

internal suspend fun leerWeb(direccion: String): String? = try {
    val c = URL(direccion).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 10_000; c.readTimeout = 10_000
        if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null
    } finally { c.disconnect() }
} catch (e: CancellationException) { throw e } catch (_: Exception) { null }

/** Las peticiones a Drive. Falla con IOException si no se llega. */
internal suspend fun porInternet(p: Peticion): Contestacion {
    val c = URL(p.url).openConnection() as HttpURLConnection
    try {
        c.requestMethod = p.metodo; c.connectTimeout = 20_000; c.readTimeout = 20_000
        c.setRequestProperty("Authorization", "Bearer ${p.permiso}"); p.tipo?.let { c.setRequestProperty("Content-Type", it) }
        p.cuerpo?.toByteArray()?.let { b -> c.doOutput = true; c.setFixedLengthStreamingMode(b.size); c.outputStream.use { it.write(b) } }
        val codigo = c.responseCode
        return Contestacion(codigo, (if (codigo < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty())
    } finally { c.disconnect() }
}
