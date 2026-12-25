package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.web.enDireccion
import com.suscripciones.calendario.web.pedirHttp
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/* Las peticiones de precios en el navegador. Yahoo no deja que le pregunte una web: para eso está el intermediario. */

/** La dirección del intermediario, si lo hay. */
internal var intermediario: String? = null
/** El INE no dice que no, pero tampoco promete contestar a una web: si hay intermediario, por él. */
private val PASAN = listOf("https://query1.finance.yahoo.com/", "https://servicios.ine.es/")

internal suspend fun pedirWeb(direccion: String): Consulta {
    require(direccion.startsWith("https://"))
    val rodeo = intermediario?.takeIf { _ -> PASAN.any(direccion::startsWith) }
    if (rodeo == null && "finance.yahoo.com/" in direccion) throw IOException("Sin intermediario de precios")
    val por = if (rodeo != null) "$rodeo/precio?url=${enDireccion(direccion)}" else direccion
    val c = try { pedirHttp(por, cabeceras = if (rodeo != null) mapOf("X-Caudal" to "1") else emptyMap()) } catch (e: CancellationException) { throw e } catch (e: Throwable) { throw IOException("Sin conexión", e) }
    if (c.codigo == 502) throw IOException("Sin conexión")
    return Consulta(c.codigo, if (c.codigo == 200) c.texto else "")
}
