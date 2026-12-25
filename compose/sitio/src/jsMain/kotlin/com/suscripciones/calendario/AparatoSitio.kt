package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.avisosPorDar
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.patrimonio.Cifrador
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.coroutines.CoroutineContext
import kotlinx.browser.localStorage
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Los datos se quedan en este navegador. No van cifrados: una web no tiene dónde guardar una llave que no pueda leer
 * quien ya puede leer los datos, así que cifrarlos solo lo aparentaría.
 */
class CajaDelNavegador(private val prefijo: String) : Caja {
    /** Se ha abierto Caudal en otra pestaña: esta ya no guarda nada, para no pisar lo de la otra. */
    var relevada = false
    override fun leer(clave: String): String? = localStorage.getItem(prefijo + clave)
    override fun escribir(clave: String, valor: String?): Boolean {
        if (relevada) return false
        // lleno, o el navegador no deja guardar (ventana privada de algunos)
        return try { if (valor == null) localStorage.removeItem(prefijo + clave) else localStorage.setItem(prefijo + clave, valor); true } catch (_: Throwable) { false }
    }
}

private object SinCifrar : Cifrador {
    override fun cifrar(claro: ByteArray) = claro
    override fun descifrar(cifrado: ByteArray) = cifrado
}

private fun milisegundos(): Double = js("performance.now()") as Double
private fun estadoDeAvisos(): String = js("('Notification' in window) ? Notification.permission : 'denied'") as String
private fun pedirAvisos(hecho: () -> Unit) { js("if ('Notification' in window) Notification.requestPermission().then(function () { hecho(); })") }
private val avisosPuestos = mutableMapOf<Int, dynamic>()
private fun nuevoAviso(titulo: String, texto: String, etiqueta: String): dynamic = js("new Notification(titulo, { body: texto, tag: etiqueta, icon: 'icono.svg' })")

internal fun permisoDeAvisos() = when (estadoDeAvisos()) { "granted" -> Permiso.SI; "denied" -> Permiso.NO; else -> Permiso.PREGUNTAR }
internal fun pedirPermisoDeAvisos(hecho: () -> Unit) = pedirAvisos(hecho)

class AparatoSitio(override val prueba: Boolean, override val version: String, private val novedades: String) : Aparato {
    override val caja = CajaDelNavegador(if (prueba) "caudal-prueba:" else "caudal:")
    override fun cifrador(nombre: String): Cifrador = SinCifrar

    private val aparte = CoroutineScope(Dispatchers.Default)
    override fun enDisco(hacer: () -> Unit) { aparte.launch { hacer() } }
    override val disco: CoroutineContext = Dispatchers.Default
    override fun enPantalla(hacer: () -> Unit) { aparte.launch { hacer() } }
    override val red: CoroutineContext = Dispatchers.Default
    override fun reloj() = milisegundos().toLong()

    /** Los avisos de la web salen mientras está abierta. */
    var alTocarAviso: (sub: String, dia: LocalDate) -> Unit = { _, _ -> }
    override fun ponerFuera(): String? { avisosDeAhora(); return null }
    private fun avisosDeAhora() {
        if (caja.relevada) return
        val datos = Almacen(caja).mirar()
        if (datos == null || permisoDeAvisos() != Permiso.SI) { if (caja.leer(VISTO) != null) caja.escribir(VISTO, null); return }
        val ahora = LocalDateTime.now()
        // si se atrasa el reloj, lo visto no puede quedar en el futuro
        val visto = caja.leer(VISTO)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }?.let { minOf(it, ahora) } ?: ahora
        for (a in avisosPorDar(datos.subs, visto, ahora, datos.hora)) try {
            val n = nuevoAviso(a.titulo, a.texto, "caudal-${a.id}")
            avisosPuestos[a.id] = n
            n.onclick = { window.focus(); n.close(); alTocarAviso(a.sub, a.dia) }
        } catch (e: Throwable) {
            // Safari en iPhone no deja crear avisos desde una página: no se pierde nada más
            console.warn(e)
        }
        caja.escribir(VISTO, ahora.toString())
    }
    init { aparte.launch { while (true) { delay(30_000); runCatching { avisosDeAhora() } } } }
    override fun quitarAviso(id: Int) { avisosPuestos.remove(id)?.close() }

    override fun permisoDrive(correo: String): suspend (String?) -> String = { throw FalloNube(Motivo.SIN_PERMISO) }
    override fun drive(permiso: suspend (String?) -> String) = Drive(permiso, prefijo = if (prueba) "prueba-" else "")

    override fun alVolverLaRed(hacer: () -> Unit) { window.addEventListener("online", { hacer() }) }
    override fun notas() = novedades
    override fun cerrar() {}

    private companion object { const val VISTO = "avisos-visto" }
}
