package com.suscripciones.calendario

import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.web.enDireccion
import com.suscripciones.calendario.web.pedirHttp
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.browser.window
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/*
 * El permiso de Drive en la web. Lo da el intermediario, que guarda la llave duradera en una galleta que esta
 * página no puede leer. Aquí solo vive el permiso de una hora. Solo llega a la carpeta propia de Caudal en Drive.
 */

private val CABECERAS = mapOf("X-Caudal" to "1")

/** `disponible`: hay intermediario y tiene puesta la cuenta de Google. */
class Google(private val ahora: () -> Long) {
    var disponible = false
    private var testigo: String? = null
    private var caduca = 0L

    /** El que hay, o uno nuevo. `caducado`: el que Google acaba de rechazar. */
    suspend fun permiso(caducado: String?): String {
        if (caducado != null && caducado == testigo) testigo = null
        testigo?.takeIf { ahora() < caduca }?.let { return it }
        if (!disponible) throw FalloNube(Motivo.SIN_ALTA)
        val r = try { pedirHttp("api/google/permiso", "POST", CABECERAS) } catch (e: CancellationException) { throw e } catch (e: Throwable) { throw FalloNube(Motivo.SIN_RED) }
        if (r.codigo == 401) throw FalloNube(Motivo.SIN_PERMISO)
        if (r.codigo != 200) throw FalloNube(Motivo.OTRO, "intermediario ${r.codigo}")
        val o = Json.parseToJsonElement(r.texto).jsonObject
        val nuevo = o.getValue("permiso").jsonPrimitive.content
        testigo = nuevo; caduca = ahora() + (o.getValue("segundos").jsonPrimitive.content.toLong() - 60) * 1000
        return nuevo
    }

    /**
     * Si el navegador ya está conectado, lo da sin más; si no, se va a Google y la página vuelve con `?google=`.
     * `irse` en falso al volver de allí: si aun así no hay permiso, se dice en vez de ir otra vez y no parar.
     */
    fun pedir(cuenta: String?, prueba: Boolean, irse: Boolean, alAcabar: (Result<String>) -> Unit) {
        MainScope().launch {
            try { alAcabar(Result.success(permiso(testigo))) } catch (e: FalloNube) {
                if (e.motivo != Motivo.SIN_PERMISO || !irse) return@launch alAcabar(Result.failure(e))
                val extras = listOfNotNull(if (prueba) "prueba" else null, cuenta?.let { "cuenta=${enDireccion(it)}" })
                window.location.assign("api/google/entrar" + if (extras.isEmpty()) "" else "?" + extras.joinToString("&"))
            }
        }
    }

    fun salir() {
        testigo = null
        if (disponible) MainScope().launch { try { pedirHttp("api/google/salir", "POST", CABECERAS) } catch (_: Throwable) {} }
    }
}
