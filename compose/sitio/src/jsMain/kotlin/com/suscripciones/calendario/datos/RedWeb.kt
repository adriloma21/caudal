package com.suscripciones.calendario.datos

import com.suscripciones.calendario.web.alIntermediario
import com.suscripciones.calendario.web.enDireccion
import com.suscripciones.calendario.web.pedirHttp
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/* La red en el navegador. El BCE no deja que le pregunte una web, así que esa pasa por el intermediario. */

internal suspend fun leerWeb(direccion: String): String? = try {
    (if ("ecb.europa.eu/" in direccion) alIntermediario("GET", "/api/precio?url=${enDireccion(direccion)}") else pedirHttp(direccion)).takeIf { it.codigo == 200 }?.cuerpo
} catch (e: CancellationException) { throw e } catch (_: Throwable) { null }

/** Las peticiones a Drive, que sí deja hacerlas desde aquí. Falla con IOException si no se llega. */
internal suspend fun porInternet(p: Peticion): Contestacion = try {
    val c = pedirHttp(p.url, p.metodo, buildMap { put("Authorization", "Bearer ${p.permiso}"); p.tipo?.let { put("Content-Type", it) } }, p.cuerpo)
    Contestacion(c.codigo, c.cuerpo)
} catch (e: CancellationException) { throw e } catch (e: Throwable) { throw IOException("Sin conexión", e) }
