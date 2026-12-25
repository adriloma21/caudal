package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.avisosPorDar
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.patrimonio.Cifrador
import java.time.LocalDateTime
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Los datos los guarda el ayudante en el PC, cifrados con la cuenta de Windows: el navegador no se queda con nada. */
class CajaDelAyudante : Caja {
    override fun leer(clave: String): String? {
        val r = alAyudanteYa("GET", "/api/caja?clave=${enDireccion(clave)}")
        // seguir como si no hubiera nada acabaría pisando lo guardado
        check(r.codigo == 200 || r.codigo == 204) { "El ayudante de Caudal no contesta" }
        return if (r.codigo == 200) r.cuerpo else null
    }
    override fun escribir(clave: String, valor: String?): Boolean =
        !relevada() && alAyudanteYa(if (valor == null) "DELETE" else "POST", "/api/caja?clave=${enDireccion(clave)}", valor).codigo == 200
}

/** Se ha abierto Caudal en otra pestaña: esta ya no guarda nada. */
private fun relevada(): Boolean = js("window.caudalRelevada === true")

/** Lo que llega ya va cifrado por el ayudante al guardarlo. */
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

class AparatoWeb(override val prueba: Boolean, override val version: String, private val novedades: String, private val drive: String?) : Aparato {
    override val caja: Caja = CajaDelAyudante()
    override fun cifrador(nombre: String): Cifrador = SinCifrar

    private val aparte = CoroutineScope(Dispatchers.Default)
    override fun enDisco(hacer: () -> Unit) { aparte.launch { hacer() } }
    override val disco: CoroutineContext = Dispatchers.Default
    override fun enPantalla(hacer: () -> Unit) { aparte.launch { hacer() } }
    override val red: CoroutineContext = Dispatchers.Default
    override fun reloj() = milisegundos().toLong()

    /** Los avisos de la web salen mientras está abierta. */
    var alTocarAviso: (sub: String, dia: java.time.LocalDate) -> Unit = { _, _ -> }
    override fun ponerFuera(): String? { avisosDeAhora(); return null }
    private fun avisosDeAhora() {
        if (relevada()) return
        val datos = Almacen(caja).mirar()
        if (datos == null || permisoDeAvisos() != Permiso.SI) { if (caja.leer(VISTO) != null) caja.escribir(VISTO, null); return }
        val ahora = LocalDateTime.now()
        // si se atrasa el reloj, lo visto no puede quedar en el futuro
        val visto = caja.leer(VISTO)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() }?.let { minOf(it, ahora) } ?: ahora
        for (a in avisosPorDar(datos.subs, visto, ahora, datos.hora)) avisar(a.id.toString(), a.titulo, a.texto) { alTocarAviso(a.sub, a.dia) }
        caja.escribir(VISTO, ahora.toString())
    }
    init { aparte.launch { while (true) { delay(30_000); runCatching { avisosDeAhora() } } } }
    override fun quitarAviso(id: Int) = quitarAvisoDe(id.toString())

    override fun permisoDrive(correo: String): suspend (String?) -> String = { caducado ->
        if (drive != null) "falso" else permisoDe("/api/google/permiso?correo=${enDireccion(correo)}" + (caducado?.let { "&caducado=${enDireccion(it)}" } ?: ""))
    }
    override fun drive(permiso: suspend (String?) -> String) =
        if (drive == null) Drive(permiso, prefijo = if (prueba) "prueba-" else "") else Drive(permiso, base = drive, prefijo = if (prueba) "prueba-" else "")

    /** Deja elegir la cuenta: el ayudante abre la página de Google y espera la respuesta. */
    suspend fun pedirCuenta(): String = if (drive != null) "falso" else permisoDe("/api/google/pedir")

    override fun alVolverLaRed(hacer: () -> Unit) = alConectarse { hacer() }
    override fun notas() = novedades
    override fun cerrar() {}

    private companion object { const val VISTO = "avisos-visto" }
}

/** El ayudante contesta con el permiso, o con el nombre del motivo por el que no lo hay. */
private suspend fun permisoDe(ruta: String): String {
    val r = try { alAyudante("POST", ruta) } catch (e: CancellationException) { throw e } catch (e: Throwable) { throw FalloNube(Motivo.OTRO, causa = e) }
    if (r.codigo == 200) return r.cuerpo
    throw FalloNube(Motivo.entries.firstOrNull { it.name == r.cuerpo } ?: Motivo.OTRO)
}
