package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.web.alIntermediario
import com.suscripciones.calendario.web.enDireccion
import com.suscripciones.calendario.web.pedirHttp
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/* Las peticiones de precios en el navegador. Yahoo no deja que le pregunte una web, y el INE no promete contestarle: van por el intermediario. */

private val PASAN = listOf("https://query1.finance.yahoo.com/", "https://servicios.ine.es/")

internal suspend fun pedirWeb(direccion: String): Consulta {
    require(direccion.startsWith("https://"))
    val c = try { if (PASAN.any(direccion::startsWith)) alIntermediario("GET", "/api/precio?url=${enDireccion(direccion)}") else pedirHttp(direccion) } catch (e: CancellationException) { throw e } catch (e: Throwable) { throw IOException("Sin conexión", e) }
    // 502: el intermediario no ha llegado a la fuente
    if (c.codigo == 502) throw IOException("Sin conexión")
    return Consulta(c.codigo, if (c.codigo == 200) c.cuerpo else "")
}
