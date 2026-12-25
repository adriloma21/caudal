package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.web.enDireccion
import com.suscripciones.calendario.web.pedirHttp
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/* Las peticiones de precios en el navegador. Yahoo no deja que le pregunte una web: para eso está el intermediario. */

/** La dirección del intermediario, si lo hay. */
internal var intermediario: String? = null

internal suspend fun pedirWeb(direccion: String): Consulta {
    require(direccion.startsWith("https://"))
    val por = if ("finance.yahoo.com/" in direccion) "${intermediario ?: throw IOException("Sin intermediario de precios")}/precio?url=${enDireccion(direccion)}" else direccion
    val c = try { pedirHttp(por) } catch (e: CancellationException) { throw e } catch (e: Throwable) { throw IOException("Sin conexión", e) }
    if (c.codigo == 502) throw IOException("Sin conexión")
    return Consulta(c.codigo, if (c.codigo == 200) c.texto else "")
}
