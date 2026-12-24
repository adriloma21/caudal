package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Cambios
import java.net.HttpURLConnection
import java.net.URL

/** El BCE y, detrás, Frankfurter, que publica lo mismo: los móviles sin actualizar no reconocen el certificado del BCE. */
val FUENTES = listOf("https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml", "https://api.frankfurter.dev/v1/latest")

/** El cambio de la primera que responda bien; null si no lo hace ninguna. No se envía nada de la app. Espera a la red: fuera de la pantalla. */
fun consultarCambios(leer: (String) -> String? = ::leerWeb): Cambios? = FUENTES.firstNotNullOfOrNull { f -> leer(f)?.let { leerRespuesta(it, System.currentTimeMillis()) } }

private fun leerWeb(direccion: String): String? = runCatching {
    val c = URL(direccion).openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 10_000; c.readTimeout = 10_000
        if (c.responseCode == 200) c.inputStream.bufferedReader().use { it.readText() } else null
    } finally { c.disconnect() }
}.getOrNull()
