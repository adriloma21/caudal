package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.avisosPorDar
import com.suscripciones.calendario.cobros.proximoAvisoDeRepaso
import com.suscripciones.calendario.cobros.tocaRepaso
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.patrimonio.Boveda
import com.suscripciones.calendario.patrimonio.proximoAvisoDeSaldos
import com.suscripciones.calendario.patrimonio.sobraElAvisoDeSaldos
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.patrimonio.Cifrador
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.coroutines.CoroutineContext
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** La caja ya lo cifra todo: hacerlo otra vez no añade nada. */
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

class AparatoSitio(override val caja: CajaCifrada, override val prueba: Boolean, override val version: String, private val novedades: String) : Aparato {
    val google = Google(caja, prueba, ::reloj)
    override fun cifrador(nombre: String): Cifrador = SinCifrar

    private val aparte = CoroutineScope(Dispatchers.Default)
    override fun enDisco(hacer: () -> Unit) { aparte.launch { hacer() } }
    override val disco: CoroutineContext = Dispatchers.Default
    override fun enPantalla(hacer: () -> Unit) { aparte.launch { hacer() } }
    override val red: CoroutineContext = Dispatchers.Default
    override fun reloj() = milisegundos().toLong()

    /** Los avisos de la web salen mientras está abierta. */
    var alTocarAviso: (sub: String, dia: LocalDate) -> Unit = { _, _ -> }
    var alTocarSaldos: () -> Unit = {}
    var alTocarRepaso: () -> Unit = {}
    private var avisoDeRepaso: dynamic = null
    private var avisoDeSaldos: dynamic = null
    override fun ponerFuera(): String? { avisosDeAhora(); return null }
    private fun avisosDeAhora() {
        if (relevada()) return
        // quien solo usa Patrimonio puede no haber guardado nada de lo demás
        val datos = Almacen(caja).mirar() ?: Datos()
        if (permisoDeAvisos() != Permiso.SI) { if (caja.leer(VISTO) != null) caja.escribir(VISTO, null); return }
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
        saldos(datos, ahora)
        repaso(datos, ahora)
    }
    /** Como el del móvil: el día que toca y, mientras no se haga, una vez al mes. En el aviso no sale ninguna cantidad ni ningún banco. */
    private fun saldos(datos: Datos, ahora: LocalDateTime) {
        val cuentas = if (datos.avisarSaldos) Boveda(caja, SinCifrar).leer().patrimonio.cuentas else emptyList()
        val hoy = ahora.toLocalDate()
        // puestos al día, aplazado o apagado: el que estuviera a la vista sobra
        if (sobraElAvisoDeSaldos(cuentas, datos.saldosAplazados, hoy)) { avisoDeSaldos?.close(); avisoDeSaldos = null }
        val avisado = caja.leer(SALDOS_AVISADO)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val toca = proximoAvisoDeSaldos(cuentas, datos.hora, hoy, avisado, datos.saldosAplazados) ?: return
        if (toca > ahora) return
        try {
            val n = nuevoAviso("Actualiza tus saldos", "Hace un mes o más que no los pones al día.", "caudal-saldos")
            avisoDeSaldos = n
            n.onclick = { window.focus(); n.close(); alTocarSaldos() }
        } catch (e: Throwable) {
            console.warn(e)
        }
        caja.escribir(SALDOS_AVISADO, hoy.toString())
    }
    /** Como el del móvil: el día que toca, una vez, y sin juntarse con el de los saldos. */
    private fun repaso(datos: Datos, ahora: LocalDateTime) {
        val hoy = ahora.toLocalDate()
        fun fecha(clave: String) = caja.leer(clave)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val toca = tocaRepaso(datos.subs, datos.repasoCada, datos.repasoDesde, datos.repasoAplazado)
        // ya hecho, aplazado o apagado: el que estuviera a la vista sobra
        if (toca == null || toca > hoy) { avisoDeRepaso?.close(); avisoDeRepaso = null }
        if (toca == null) return
        val cuentas = if (datos.avisarSaldos) Boveda(caja, SinCifrar).leer().patrimonio.cuentas else emptyList()
        val saldos = listOfNotNull(fecha(SALDOS_AVISADO), proximoAvisoDeSaldos(cuentas, datos.hora, hoy, fecha(SALDOS_AVISADO), datos.saldosAplazados)?.toLocalDate())
        if (proximoAvisoDeRepaso(toca, datos.repasoCada, datos.hora, hoy, fecha(REPASO_AVISADO), saldos) > ahora) return
        try {
            val n = nuevoAviso("¿Las sigues usando todas?", "Toca repasar tus suscripciones.", "caudal-repaso")
            avisoDeRepaso = n
            n.onclick = { window.focus(); n.close(); alTocarRepaso() }
        } catch (e: Throwable) {
            console.warn(e)
        }
        caja.escribir(REPASO_AVISADO, hoy.toString())
    }
    init { aparte.launch { while (true) { delay(30_000); runCatching { avisosDeAhora() } } } }
    override fun quitarAviso(id: Int) { avisosPuestos.remove(id)?.close() }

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

    private companion object { const val VISTO = "avisos-visto"; const val SALDOS_AVISADO = "saldos-avisado"; const val REPASO_AVISADO = "repaso-avisado" }
}
