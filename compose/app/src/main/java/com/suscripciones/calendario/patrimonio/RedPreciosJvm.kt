package com.suscripciones.calendario.patrimonio

import java.net.HttpURLConnection
import java.net.URL

/* Las peticiones de precios en el móvil y en Windows. Bloquean el hilo mientras esperan. La web pone la suya. */

private val turnos = HashMap<String, Long>()
/** Deja un hueco entre peticiones a la misma fuente; CoinGecko admite muy pocas por minuto. */
private fun esperarTurno(servidor: String) {
    val hueco = if ("coingecko" in servidor) 1_500L else 150L
    val falta = synchronized(turnos) { val t = System.nanoTime() / 1_000_000; val mio = maxOf(t, turnos[servidor] ?: t); turnos[servidor] = mio + hueco; mio - t }
    if (falta > 0) Thread.sleep(falta)
}
internal suspend fun pedirWeb(direccion: String): Consulta {
    val url = URL(direccion); require(url.protocol == "https"); esperarTurno(url.host)
    val c = url.openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 10_000; c.readTimeout = 10_000; c.useCaches = false
        // una redirección llevaría lo buscado a otro sitio
        c.instanceFollowRedirects = false
        // solo el nombre de la app: el que pone Android dice el modelo del móvil, y Yahoo lo rechaza
        c.setRequestProperty("User-Agent", "Caudal/3.0"); c.setRequestProperty("Accept", "application/json")
        val codigo = c.responseCode
        return Consulta(codigo, if (codigo == 200) c.inputStream.bufferedReader().use { it.readText() } else "")
    } finally { c.disconnect() }
}
