package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.cobros.TIPO_EXCEL
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.patrimonio.intermediario
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

private class MovilSitio(private val modelo: Modelo, private val aparato: AparatoSitio, private val ambito: CoroutineScope, private val prueba: Boolean) : Movil {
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
    /** Recién llegado de Google: ya no se vuelve allí solo. Y por qué no se ha podido, si no se ha podido. */
    var devuelto = false; var negado: Motivo? = null
    override fun pedirGoogle() {
        val no = negado; val irse = !devuelto
        negado = null; devuelto = false
        if (no != null) modelo.alConectar(Result.failure(FalloNube(no)))
        else aparato.google.pedir(modelo.nube.enlace?.correo, prueba, irse) { modelo.alConectar(it) }
    }
    override fun irse() {}
}

/** Qué puede hacer el intermediario; null si la web está puesta sin él. */
private suspend fun conGoogle(): Boolean? = try {
    pedirHttp("api/config").takeIf { it.codigo == 200 }?.let { Json.parseToJsonElement(it.texto).jsonObject["google"]?.jsonPrimitive?.content == "true" }
} catch (e: CancellationException) { throw e } catch (_: Throwable) { null }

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
            conGoogle()?.let { intermediario = "api"; aparato.google.disponible = it }
            val ambito = MainScope()
            val modelo = Modelo(aparato, ambito)
            val movil = MovilSitio(modelo, aparato, ambito, prueba)
            val vista = Vista(modelo.hoy)
            aparato.alTocarAviso = { sub, dia -> modelo.atender(Toque(sub, dia, null)) }
            vigilarPestanas(if (prueba) "caudal-prueba" else "caudal") { aparato.caja.relevada = true; vista.relevada = true }
            document.getElementById("espera")?.remove()
            renderComposable("raiz") { Sitio(modelo, movil, vista, aparato.google) }
            modelo.alEntrar(); modelo.alVolver(permisoDeAvisos())
            document.addEventListener("visibilitychange", {
                if (document.asDynamic().visibilityState == "visible") { modelo.alEntrar(); modelo.alVolver(permisoDeAvisos()) } else modelo.alSalir()
            })
            // la vuelta de Google: se quita de la dirección, para no repetirlo al recargar, y se termina de conectar
            Regex("[?&]google=(\\w+)").find(window.location.search)?.groupValues?.get(1)?.let { como ->
                window.history.replaceState(null, "", window.location.pathname + if (prueba) "?prueba" else "")
                movil.devuelto = true; movil.negado = when (como) { "si" -> null; "no" -> Motivo.CANCELADO; else -> Motivo.OTRO }
                modelo.pestana = Pestana.AJUSTES
                ambito.launch { while (modelo.nube.ocupada) delay(100); modelo.conectar(movil) }
            }
            window.addEventListener("focus", { modelo.preguntarSiHaceFalta(movil) })
            pedirQueNoBorre()
            delay(400); modelo.preguntarSiHaceFalta(movil)
        } catch (e: CancellationException) { throw e } catch (e: Throwable) {
            console.error(e)
            document.getElementById("espera")?.textContent = "Caudal no ha podido abrirse. Recarga la página; si sigue igual, prueba con otro navegador."
        }
    }
}
