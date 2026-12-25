package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.cobros.TIPO_EXCEL
import com.suscripciones.calendario.fuera.Toque
import com.suscripciones.calendario.sitio.Sitio
import com.suscripciones.calendario.sitio.Vista
import com.suscripciones.calendario.web.compartir
import com.suscripciones.calendario.web.descargar
import com.suscripciones.calendario.web.pedirHttp
import com.suscripciones.calendario.web.pedirQueNoBorre
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.web.renderComposable

private class MovilSitio(private val modelo: Modelo, private val aparato: AparatoSitio, private val ambito: CoroutineScope) : Movil {
    override fun pedirPermiso() = pedirPermisoDeAvisos { modelo.permitir(permisoDeAvisos()) }
    override fun pintarBarras(arriba: Boolean, abajo: Boolean) {}
    override fun pedirLlave(titulo: String, alResponder: (Respuesta) -> Unit) {
        modelo.alResponder = alResponder
        ambito.launch {
            val r = llaveDelAparato(aparato.caja)
            modelo.alResponder?.takeIf { it === alResponder }?.let { modelo.alResponder = null; it(r) }
        }
    }
    override fun ocultar(si: Boolean) {}
    override fun guardarExcel() = modelo.exportar(Excel.GUARDADO, { b -> descargar(modelo.nombreExcel, TIPO_EXCEL, b) })
    override fun compartirExcel() {
        var bytes: ByteArray? = null
        modelo.exportar(Excel.NADA, { b -> bytes = b }) { bytes?.let { if (!compartir(modelo.nombreExcel, TIPO_EXCEL, it)) descargar(modelo.nombreExcel, TIPO_EXCEL, it) } }
    }
    override fun pedirGoogle() = aparato.google.pedir(modelo.nube.enlace?.correo) { modelo.alConectar(it) }
    override fun irse() {}
}

/** Uno de los archivos que acompañan a la web. */
private suspend fun recurso(nombre: String): String {
    val r = pedirHttp(nombre)
    check(r.codigo == 200) { "Falta $nombre" }
    return r.texto
}

/** Solo una pestaña guarda: la última que se abre. Las demás se apartan para no pisar lo suyo. */
private fun vigilarPestanas(canal: String, alRelevar: () -> Unit) {
    js("if (window.BroadcastChannel) { var c = new BroadcastChannel(canal); c.onmessage = function () { alRelevar(); }; c.postMessage('aqui'); window.caudalCanal = c; }")
}

fun main() {
    Instalar.preparar()
    MainScope().launch {
        try {
            val prueba = "prueba" in window.location.search
            val aparato = AparatoSitio(prueba, recurso("version.txt").trim(), recurso("notas.json"))
            val ambito = MainScope()
            val modelo = Modelo(aparato, ambito)
            val movil = MovilSitio(modelo, aparato, ambito)
            val vista = Vista(modelo.hoy)
            aparato.alTocarAviso = { sub, dia -> modelo.atender(Toque(sub, dia, null)) }
            vigilarPestanas(if (prueba) "caudal-prueba" else "caudal") { aparato.caja.relevada = true; vista.relevada = true }
            document.getElementById("espera")?.remove()
            renderComposable("raiz") { Sitio(modelo, movil, vista, aparato.google) }
            modelo.alEntrar(); modelo.alVolver(permisoDeAvisos())
            document.addEventListener("visibilitychange", {
                if (document.asDynamic().visibilityState == "visible") { modelo.alEntrar(); modelo.alVolver(permisoDeAvisos()) } else modelo.alSalir()
            })
            window.addEventListener("focus", { modelo.preguntarSiHaceFalta(movil) })
            pedirQueNoBorre()
            delay(400); modelo.preguntarSiHaceFalta(movil)
        } catch (e: CancellationException) { throw e } catch (e: Throwable) {
            console.error(e)
            document.getElementById("espera")?.textContent = "Caudal no ha podido abrirse. Recarga la página; si sigue igual, prueba con otro navegador."
        }
    }
}
