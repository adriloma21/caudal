package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.cobros.TIPO_EXCEL
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.TIPO_COPIA
import com.suscripciones.calendario.datos.TOPE_COPIA
import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.objeto
import com.suscripciones.calendario.patrimonio.igual
import com.suscripciones.calendario.sitio.Entrada
import com.suscripciones.calendario.sitio.Vista
import com.suscripciones.calendario.web.alIntermediario
import com.suscripciones.calendario.web.compartir
import com.suscripciones.calendario.web.descargar
import com.suscripciones.calendario.web.elegirArchivo
import com.suscripciones.calendario.web.pedirHttp
import com.suscripciones.calendario.web.pedirQueNoBorre
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.web.renderComposable

private class MovilSitio(private val modelo: Modelo, private val aparato: AparatoSitio, private val ambito: CoroutineScope, private val prueba: Boolean) : Movil {
    override fun pedirPermiso() = pedirPermisoDeAvisos { modelo.permitir(permisoDeAvisos()) }
    override fun pintarBarras(arriba: Boolean, abajo: Boolean) {}
    override fun pedirLlave(titulo: String, alResponder: (Respuesta) -> Unit) {
        modelo.alResponder = alResponder
        // el navegador rechaza una segunda petición a la vez: con un doble clic, o al volver a la ventana tocando el botón, vale la que ya está en marcha
        if (pidiendo) { otraVez = true; return }
        pidiendo = true
        ambito.launch {
            val r = try {
                val desde = aparato.reloj(); val primera = llaveDelAparato(aparato.caja)
                // la que sale sola puede rechazarse sin llegar a preguntar; la del botón, no
                if (primera == Respuesta.NO && otraVez && aparato.reloj() - desde < 1000) llaveDelAparato(aparato.caja) else primera
            } finally { pidiendo = false; otraVez = false }
            modelo.alResponder?.let { modelo.alResponder = null; it(r) }
        }
    }
    private var pidiendo = false; private var otraVez = false
    override fun ocultar(si: Boolean) {}
    override fun guardarExcel() = modelo.exportar(Excel.GUARDADO, { b -> descargar(modelo.nombreExcel, TIPO_EXCEL, b) })
    override fun compartirExcel() {
        var bytes: ByteArray? = null
        modelo.exportar(Excel.NADA, { b -> bytes = b }) { bytes?.let { if (!compartir(modelo.nombreExcel, TIPO_EXCEL, it)) descargar(modelo.nombreExcel, TIPO_EXCEL, it) } }
    }
    override fun guardarCopia() = modelo.guardarCopiaEn({ b -> descargar(modelo.nombreCopia, TIPO_COPIA, b) })
    override fun compartirCopia() {
        var bytes: ByteArray? = null
        modelo.guardarCopiaEn({ b -> bytes = b }, { bytes?.let { if (!compartir(modelo.nombreCopia, TIPO_COPIA, it)) descargar(modelo.nombreCopia, TIPO_COPIA, it) } }, aviso = null)
    }
    override fun abrirCopia() = elegirArchivo(TOPE_COPIA) { t -> modelo.elegirCopia { t ?: throw IOException("no se ha podido leer") } }
    /** Recién llegado de Google: ya no se vuelve allí solo. Y por qué no se ha podido, si no se ha podido. */
    var devuelto = false; var negado: Motivo? = null
    override fun pedirGoogle() {
        val no = negado; val irse = !devuelto
        negado = null; devuelto = false
        ambito.launch {
            modelo.alConectar(try { if (no != null) throw FalloNube(no); Result.success(aparato.google.pedir(modelo.nube.enlace?.correo, prueba, irse)) } catch (e: CancellationException) { throw e } catch (e: Throwable) { Result.failure(e) })
        }
    }
    override fun puedeCompartir(nombre: String, tipo: String) = com.suscripciones.calendario.web.puedeCompartir(nombre, tipo)
    override fun irse() {}
}

/** Si el servidor sabe conectar con Google. Sin conexión no se sabe: se supone que sí, y ya fallará por la red. */
private suspend fun hayGoogle(): Boolean = try {
    alIntermediario("GET", "/api/config").takeIf { it.codigo == 200 }?.let { analizar(it.cuerpo).objeto()?.get("google").toString() == "true" } ?: false
} catch (e: CancellationException) { throw e } catch (_: Throwable) { true }

/** Uno de los archivos que acompañan a la web. */
private suspend fun recurso(nombre: String): String {
    val r = pedirHttp(nombre)
    check(r.codigo == 200) { "Falta $nombre" }
    return r.cuerpo
}

/** Solo una pestaña guarda: la última que se abre. Las demás se apartan para no pisar lo suyo. */
private fun vigilarPestanas(canal: String, alRelevar: () -> Unit) {
    js("if (window.BroadcastChannel) { var c = new BroadcastChannel(canal); c.onmessage = function () { window.caudalRelevada = true; alRelevar(); }; c.postMessage('aqui'); window.caudalCanal = c; }")
}

fun main() {
    Instalar.preparar()
    MainScope().launch {
        try {
            val prueba = "prueba" in window.location.search
            // todo a la vez: en fila, cada petición retrasaba lo que tarda en verse la app
            val aparte = MainScope(); val hayGoogle = aparte.async { hayGoogle() }; val version = aparte.async { recurso("version.txt").trim() }; val novedades = aparte.async { recurso("notas.json") }
            // antes de leer nada: así la otra pestaña ya no puede cambiarlo
            var alRelevar = {}
            vigilarPestanas(if (prueba) "caudal-prueba" else "caudal") { alRelevar() }
            val caja = CajaCifrada.abrir(if (prueba) "caudal-prueba:" else "caudal:")
            val aparato = AparatoSitio(caja, prueba, version.await(), novedades.await(), hayGoogle)
            val ambito = MainScope()
            val modelo = Modelo(aparato, ambito)
            val movil = MovilSitio(modelo, aparato, ambito, prueba)
            val vista = Vista(modelo.hoy)
            caja.alFallar = { modelo.noSeHaGuardado() }
            ambito.launch { aparato.google.acabarDeSalir() }
            aparato.alVolverLaRed { ambito.launch { aparato.google.acabarDeSalir() } }
            aparato.alTocar = modelo::atender
            alRelevar = { vista.relevada = true }; vista.relevada = relevada()
            document.getElementById("espera")?.remove()
            renderComposable("raiz") { Entrada(modelo, movil, vista) }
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
