package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.entero
import com.suscripciones.calendario.datos.objeto
import com.suscripciones.calendario.datos.texto
import com.suscripciones.calendario.web.alIntermediario
import com.suscripciones.calendario.web.enDireccion
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.browser.window
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch

/*
 * El permiso de Drive en la web. Lo da el intermediario, que guarda la llave duradera en una galleta que esta
 * página no puede leer. Aquí solo vive el permiso de una hora. Solo llega a la carpeta propia de Caudal en Drive.
 */

private fun irA(ruta: String) = window.location.assign(ruta)

/** `disponible`: el intermediario tiene puesta la cuenta de Google. Se pregunta al abrir, pero nadie lo espera hasta que hace falta. */
class Google(private val caja: Caja, prueba: Boolean, private val disponible: Deferred<Boolean>, private val ahora: () -> Long) {
    /** La versión de prueba tiene su propia galleta. */
    private val cual = if (prueba) "?prueba" else ""
    private var testigo: String? = null
    private var caduca = 0L

    /** El que hay, o uno nuevo. `caducado`: el que Google acaba de rechazar. */
    suspend fun permiso(caducado: String?): String {
        if (caducado != null && caducado == testigo) testigo = null
        testigo?.takeIf { ahora() < caduca }?.let { return it }
        if (!disponible.await()) throw FalloNube(Motivo.SIN_ALTA)
        // si quedó a medias una desconexión, la galleta sigue siendo de quien se fue
        if (!acabarDeSalir()) throw FalloNube(Motivo.SIN_RED)
        val r = try { alIntermediario("POST", "/api/google/permiso$cual") } catch (e: CancellationException) { throw e } catch (e: Throwable) { throw FalloNube(Motivo.SIN_RED, causa = e) }
        if (r.codigo == 401) throw FalloNube(Motivo.SIN_PERMISO)
        val o = (if (r.codigo == 200) analizar(r.cuerpo).objeto() else null) ?: throw FalloNube(Motivo.OTRO, "intermediario ${r.codigo}")
        val nuevo = o["permiso"].texto() ?: throw FalloNube(Motivo.OTRO, "sin permiso")
        testigo = nuevo; caduca = ahora() + ((o["segundos"].entero() ?: 3600L) - 60) * 1000
        return nuevo
    }

    /**
     * Si el navegador ya está conectado, lo da sin más; si no, se va a Google y la página vuelve con `?google=`.
     * `irse` en falso al volver de allí: si aun así no hay permiso, se dice en vez de ir otra vez y no parar.
     */
    suspend fun pedir(cuenta: String?, prueba: Boolean, irse: Boolean): String = try { permiso(testigo) } catch (e: FalloNube) {
        if (e.motivo != Motivo.SIN_PERMISO || !irse) throw e
        irA("/api/google/entrar?" + listOfNotNull(if (prueba) "prueba" else null, cuenta?.let { "cuenta=${enDireccion(it)}" }).joinToString("&"))
        // la página se está yendo
        awaitCancellation()
    }

    /** Se apunta antes de pedirlo: sin red o cerrando la pestaña, se termina la próxima vez. */
    fun salir() {
        testigo = null; caja.escribir(SALIDA, "1")
        MainScope().launch { acabarDeSalir() }
    }
    /** true si no queda ninguna desconexión pendiente. */
    suspend fun acabarDeSalir(): Boolean {
        if (caja.leer(SALIDA) == null) return true
        val hecho = try { alIntermediario("POST", "/api/google/salir$cual").codigo == 204 } catch (e: CancellationException) { throw e } catch (_: Throwable) { false }
        if (hecho) caja.escribir(SALIDA, null)
        return hecho
    }

    private companion object { const val SALIDA = "google-salida" }
}
