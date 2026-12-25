package com.suscripciones.calendario.datos

import com.suscripciones.calendario.alAyudante
import com.suscripciones.calendario.enDireccion
import com.suscripciones.calendario.pedirHttp
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/* La red en el navegador. El BCE no deja que le pregunte una web, así que las consultas pasan por el ayudante. */

internal suspend fun leerWeb(direccion: String): String? = try {
    alAyudante("GET", "/api/pide?url=${enDireccion(direccion)}").takeIf { it.codigo == 200 }?.cuerpo
} catch (e: CancellationException) { throw e } catch (_: Throwable) { null }

/** Las peticiones a Drive, que sí deja hacerlas desde aquí. Falla con IOException si no se llega. */
internal suspend fun porInternet(p: Peticion): Contestacion = try {
    val c = pedirHttp(p.url, p.metodo, buildMap { put("Authorization", "Bearer ${p.permiso}"); p.tipo?.let { put("Content-Type", it) } }, p.cuerpo)
    Contestacion(c.codigo, c.cuerpo)
} catch (e: CancellationException) { throw e } catch (e: Throwable) { throw IOException("Sin conexión", e) }
