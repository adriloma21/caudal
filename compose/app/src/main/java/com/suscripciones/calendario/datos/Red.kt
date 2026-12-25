package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Cambios

/** El BCE y, detrás, Frankfurter, que publica lo mismo: los móviles sin actualizar no reconocen el certificado del BCE. */
val FUENTES = listOf("https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml", "https://api.frankfurter.dev/v1/latest")

/** El cambio de la primera que responda bien; null si no lo hace ninguna. No se envía nada de la app. */
suspend fun consultarCambios(leer: suspend (String) -> String? = ::leerWeb): Cambios? {
    for (f in FUENTES) leer(f)?.let { leerRespuesta(it, System.currentTimeMillis()) }?.let { return it }
    return null
}
