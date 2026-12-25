package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.alAyudante
import com.suscripciones.calendario.enDireccion
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/* Las peticiones de precios en el navegador. Yahoo no deja que le pregunte una web: las hace el ayudante, que también las espacia. */

internal suspend fun pedirWeb(direccion: String): Consulta {
    require(direccion.startsWith("https://"))
    val c = try { alAyudante("GET", "/api/pide?url=${enDireccion(direccion)}") } catch (e: CancellationException) { throw e } catch (e: Throwable) { throw IOException("Sin conexión", e) }
    // 0 y 502: el ayudante no está o no ha llegado a la fuente
    if (c.codigo == 0 || c.codigo == 502) throw IOException("Sin conexión")
    return Consulta(c.codigo, if (c.codigo == 200) c.cuerpo else "")
}
