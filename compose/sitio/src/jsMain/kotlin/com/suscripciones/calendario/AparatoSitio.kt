package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.texto
import com.suscripciones.calendario.fuera.Bandeja
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.fuera.Toque
import com.suscripciones.calendario.fuera.darAvisos
import com.suscripciones.calendario.patrimonio.Cifrador
import com.suscripciones.calendario.patrimonio.SinCifrar
import java.time.LocalDateTime
import kotlin.coroutines.CoroutineContext
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun milisegundos(): Double = js("performance.now()") as Double
private fun estadoDeAvisos(): String = js("('Notification' in window) ? Notification.permission : 'denied'") as String
private fun pedirAvisos(hecho: () -> Unit) { js("if ('Notification' in window) Notification.requestPermission().then(function () { hecho(); })") }
private fun nuevoAviso(titulo: String, texto: String, etiqueta: String): dynamic = js("new Notification(titulo, { body: texto, tag: etiqueta, icon: 'icono.svg' })")

internal fun permisoDeAvisos() = when (estadoDeAvisos()) { "granted" -> Permiso.SI; "denied" -> Permiso.NO; else -> Permiso.PREGUNTAR }
internal fun pedirPermisoDeAvisos(hecho: () -> Unit) = pedirAvisos(hecho)

class AparatoSitio(override val caja: CajaCifrada, override val prueba: Boolean, override val version: String, private val novedades: String, hayGoogle: Deferred<Boolean>) : Aparato {
    val google = Google(caja, prueba, hayGoogle, ::reloj)
    override fun cifrador(nombre: String): Cifrador = SinCifrar

    private val aparte = CoroutineScope(Dispatchers.Default)
    override fun enDisco(hacer: () -> Unit) { aparte.launch { hacer() } }
    override val disco: CoroutineContext = Dispatchers.Default
    override fun enPantalla(hacer: () -> Unit) { aparte.launch { hacer() } }
    override val red: CoroutineContext = Dispatchers.Default
    override fun reloj() = milisegundos().toLong()

    /** Los avisos de la web salen mientras está abierta. */
    var alTocar: (Toque) -> Unit = {}
    private val bandeja = object : Bandeja {
        private val puestos = mutableMapOf<Int, dynamic>()
        override fun quitar(id: Int) { puestos.remove(id)?.close() }
        override fun dar(id: Int, titulo: String, texto: String, lleva: Toque, sePaga: Boolean) = try {
            val n = nuevoAviso(titulo, texto, "caudal-$id")
            puestos[id] = n
            n.onclick = { window.focus(); n.close(); alTocar(lleva) }
        } catch (e: Throwable) {
            // Safari en iPhone no deja crear avisos desde una página: no se pierde nada más
            console.warn(e)
        }
    }
    override fun quitarAviso(id: Int) = bandeja.quitar(id)
    override fun ponerFuera(): String? { avisosDeAhora(); return null }
    private fun avisosDeAhora() { if (!relevada()) darAvisos(caja, SinCifrar, caja, bandeja.takeIf { permisoDeAvisos() == Permiso.SI }, LocalDateTime.now()) }
    init { aparte.launch { while (true) { delay(30_000); runCatching { avisosDeAhora() } } } }

    /** El permiso que ya se sabe que es de la cuenta elegida. */
    private var comprobado: String? = null
    override fun permisoDrive(correo: String): suspend (String?) -> String = { caducado ->
        val permiso = google.permiso(caducado)
        if (permiso != comprobado) {
            // si en este navegador se ha entrado con otra cuenta, no se toca su Drive: hay que volver a elegir
            if (Drive({ viejo -> if (viejo != null) throw FalloNube(Motivo.SIN_PERMISO) else permiso }).correo() != correo) { google.salir(); throw FalloNube(Motivo.SIN_PERMISO) }
            comprobado = permiso
        }
        permiso
    }
    override fun drive(permiso: suspend (String?) -> String) = Drive(permiso, prefijo = if (prueba) "prueba-" else "")
    override fun olvidarCuenta() = google.salir()

    override fun alVolverLaRed(hacer: () -> Unit) { window.addEventListener("online", { hacer() }) }
    override fun notas() = novedades
    override fun cerrar() {}

}
