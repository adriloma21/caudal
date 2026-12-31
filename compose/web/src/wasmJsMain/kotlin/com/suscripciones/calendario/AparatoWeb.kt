package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.avisosPorDar
import com.suscripciones.calendario.cobros.proximoAvisoDeRepaso
import com.suscripciones.calendario.cobros.tocaRepaso
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.patrimonio.Boveda
import com.suscripciones.calendario.patrimonio.Cifrador
import com.suscripciones.calendario.patrimonio.proximoAvisoDeSaldos
import com.suscripciones.calendario.patrimonio.sobraElAvisoDeSaldos
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** La caja ya lo cifra todo: hacerlo otra vez no añade nada. */
private object SinCifrar : Cifrador {
    override fun cifrar(claro: ByteArray) = claro
    override fun descifrar(cifrado: ByteArray) = cifrado
}

private fun milisegundos(): Double = js("performance.now()")
private fun alConectarse(hacer: () -> Unit): Unit = js("{ window.addEventListener('online', () => hacer()); }")
private fun estadoDeAvisos(): String = js("('Notification' in window) ? Notification.permission : 'denied'")
private fun pedirAvisos(hecho: () -> Unit): Unit = js("{ if ('Notification' in window) Notification.requestPermission().then(() => hecho()); }")
private fun avisar(id: String, titulo: String, texto: String, alTocar: () -> Unit): Unit = js(
    """{ try { const n = new Notification(titulo, { body: texto, tag: 'caudal-' + id, icon: 'icono.svg' });
        (window.caudalAvisos ||= {})[id] = n; n.onclick = () => { window.focus(); n.close(); alTocar(); }; } catch (e) { console.warn(e); } }""",
)
private fun quitarAvisoDe(id: String): Unit = js("{ const n = window.caudalAvisos && window.caudalAvisos[id]; if (n) n.close(); }")

internal fun permisoDeAvisos() = when (estadoDeAvisos()) { "granted" -> Permiso.SI; "denied" -> Permiso.NO; else -> Permiso.PREGUNTAR }
internal fun pedirPermisoDeAvisos(hecho: () -> Unit) = pedirAvisos(hecho)

class AparatoWeb(override val caja: CajaCifrada, override val prueba: Boolean, override val version: String, private val novedades: String) : Aparato {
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
    override fun ponerFuera(): String? { avisosDeAhora(); return null }
    private fun avisosDeAhora() {
        if (relevada()) return
        // quien solo usa Patrimonio puede no haber guardado nada de lo demás
        val datos = Almacen(caja).mirar() ?: Datos()
        if (permisoDeAvisos() != Permiso.SI) { if (caja.leer(VISTO) != null) caja.escribir(VISTO, null); return }
        val ahora = LocalDateTime.now()
        // si se atrasa el reloj, lo visto no puede quedar en el futuro
        val visto = caja.leer(VISTO)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }?.let { minOf(it, ahora) } ?: ahora
        for (a in avisosPorDar(datos.subs, visto, ahora, datos.hora)) avisar(a.id.toString(), a.titulo, a.texto) { alTocarAviso(a.sub, a.dia) }
        caja.escribir(VISTO, ahora.toString())
        saldosYRepaso(datos, ahora)
    }
    private fun fecha(clave: String) = caja.leer(clave)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    /** Como los del móvil: cada uno el día que toca y, si no se hace, más tarde otra vez; nunca los dos juntos. Sin cantidades ni bancos. */
    private fun saldosYRepaso(datos: Datos, ahora: LocalDateTime) {
        val hoy = ahora.toLocalDate()
        val cuentas = if (datos.avisarSaldos) Boveda(caja, SinCifrar).leer().patrimonio.cuentas else emptyList()
        // puestos al día, aplazado o apagado: el que estuviera a la vista sobra
        if (sobraElAvisoDeSaldos(cuentas, datos.saldosAplazados, hoy)) quitarAvisoDe("saldos")
        proximoAvisoDeSaldos(cuentas, datos.hora, hoy, fecha(SALDOS), datos.saldosAplazados)?.takeIf { it <= ahora }?.let {
            avisar("saldos", "Actualiza tus saldos", "Hace un mes o más que no los pones al día.") { alTocarSaldos() }
            caja.escribir(SALDOS, hoy.toString())
        }
        val toca = tocaRepaso(datos.subs, datos.repasoCada, datos.repasoDesde, datos.repasoAplazado)
        if (toca == null || toca > hoy) quitarAvisoDe("repaso")
        if (toca == null) return
        val deSaldos = listOfNotNull(fecha(SALDOS), proximoAvisoDeSaldos(cuentas, datos.hora, hoy, fecha(SALDOS), datos.saldosAplazados)?.toLocalDate())
        if (proximoAvisoDeRepaso(toca, datos.repasoCada, datos.hora, hoy, fecha(REPASO), deSaldos) > ahora) return
        avisar("repaso", "¿Las sigues usando todas?", "Toca repasar tus suscripciones.") { alTocarRepaso() }
        caja.escribir(REPASO, hoy.toString())
    }
    init { aparte.launch { while (true) { delay(30_000); runCatching { avisosDeAhora() } } } }
    override fun quitarAviso(id: Int) = quitarAvisoDe(id.toString())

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

    override fun alVolverLaRed(hacer: () -> Unit) = alConectarse { hacer() }
    override fun notas() = novedades
    override fun cerrar() {}

    private companion object { const val VISTO = "avisos-visto"; const val SALDOS = "saldos-avisado"; const val REPASO = "repaso-avisado" }
}
