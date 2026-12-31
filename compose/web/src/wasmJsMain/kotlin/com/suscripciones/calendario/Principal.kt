package com.suscripciones.calendario

import com.suscripciones.calendario.datos.TIPO_COPIA
import com.suscripciones.calendario.datos.TOPE_COPIA
import java.io.IOException
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.cobros.TIPO_EXCEL
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.objeto
import com.suscripciones.calendario.fuera.Toque
import com.suscripciones.calendario.ui.Recursos
import com.suscripciones.calendario.ui.volver
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.encoding.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun alCambiarDeVista(hacer: (Boolean) -> Unit): Unit = js("{ document.addEventListener('visibilitychange', () => hacer(document.visibilityState === 'visible')); }")
private fun alTomarElFoco(hacer: () -> Unit): Unit = js("{ window.addEventListener('focus', () => hacer()); }")
/** Esc, y el botón de atrás: mientras haya algo que cerrar, se queda en la página. */
private fun alPedirVolver(hacer: () -> Boolean): Unit = js(
    """{
        window.addEventListener('keydown', e => { if (e.key === 'Escape' && !document.querySelector('dialog[open]')) hacer(); }, true);
        history.pushState({ caudal: true }, '');
        window.addEventListener('popstate', () => { if (hacer()) history.pushState({ caudal: true }, ''); else history.back(); });
    }""",
)
private fun descargar(nombre: String, tipo: String, contenido: String): Unit = js(
    """{ const b = Uint8Array.from(atob(contenido), c => c.charCodeAt(0)); const u = URL.createObjectURL(new Blob([b], { type: tipo }));
        const a = document.createElement('a'); a.href = u; a.download = nombre; document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(u), 60000); }""",
)
private fun compartir(nombre: String, tipo: String, contenido: String): Boolean = js(
    """(() => { const b = Uint8Array.from(atob(contenido), c => c.charCodeAt(0)); const f = new File([b], nombre, { type: tipo });
        if (!navigator.canShare || !navigator.canShare({ files: [f] })) return false; navigator.share({ files: [f] }).catch(() => {}); return true; })()""",
)
/** El navegador deja elegir un archivo y entrega su texto; nulo si es demasiado grande para ser una copia. */
private fun elegirArchivo(tope: Int, alLeer: (String?) -> Unit): Unit = js(
    """{ const i = document.createElement('input'); i.type = 'file';
        i.onchange = () => { const f = i.files && i.files[0]; if (!f) return; if (f.size > tope) { alLeer(null); return; } f.text().then(alLeer, () => alLeer(null)); };
        i.click(); }""",
)
private fun colorDeFondo(oscuro: Boolean): Unit = js("{ document.documentElement.classList.toggle('oscuro', oscuro); }")
private fun quitarEspera(): Unit = js("{ const e = document.getElementById('espera'); if (e) e.remove(); }")
private fun noSePuede(texto: String): Unit = js("{ const e = document.getElementById('espera'); if (e) e.textContent = texto; }")

private class MovilWeb(private val modelo: Modelo, private val aparato: AparatoWeb, private val ambito: CoroutineScope) : Movil {
    override fun pedirPermiso() = pedirPermisoDeAvisos { modelo.permitir(permisoDeAvisos()) }
    override fun pintarBarras(arriba: Boolean, abajo: Boolean) = colorDeFondo(abajo)
    /** La huella, la cara o el PIN del aparato. */
    override fun pedirLlave(titulo: String, alResponder: (Respuesta) -> Unit) {
        modelo.alResponder = alResponder
        ambito.launch {
            val r = llaveDelAparato(aparato.caja)
            modelo.alResponder?.takeIf { it === alResponder }?.let { modelo.alResponder = null; it(r) }
        }
    }
    override fun ocultar(si: Boolean) {}
    override fun guardarExcel() = modelo.exportar(Excel.GUARDADO, { b -> descargar(modelo.nombreExcel, TIPO_EXCEL, Base64.Default.encode(b)) })
    override fun compartirExcel() {
        var bytes: ByteArray? = null
        modelo.exportar(Excel.NADA, { b -> bytes = b }) { bytes?.let { val c = Base64.Default.encode(it); if (!compartir(modelo.nombreExcel, TIPO_EXCEL, c)) descargar(modelo.nombreExcel, TIPO_EXCEL, c) } }
    }
    override fun guardarCopia() = modelo.guardarCopiaEn({ b -> descargar(modelo.nombreCopia, TIPO_COPIA, Base64.Default.encode(b)) })
    override fun compartirCopia() {
        var bytes: ByteArray? = null
        modelo.guardarCopiaEn({ b -> bytes = b }, { bytes?.let { val c = Base64.Default.encode(it); if (!compartir(modelo.nombreCopia, TIPO_COPIA, c)) descargar(modelo.nombreCopia, TIPO_COPIA, c) } }, aviso = null)
    }
    override fun abrirCopia() = elegirArchivo(TOPE_COPIA) { t -> modelo.elegirCopia { t ?: throw IOException("no se ha podido leer") } }
    /** Recién llegado de Google: ya no se vuelve allí solo. Y por qué no se ha podido, si no se ha podido. */
    var devuelto = false; var negado: Motivo? = null
    override fun pedirGoogle() {
        val no = negado; val irse = !devuelto
        negado = null; devuelto = false
        ambito.launch {
            val r = try { if (no != null) throw FalloNube(no); Result.success(aparato.google.pedir(modelo.nube.enlace?.correo, aparato.prueba, irse)) } catch (e: CancellationException) { throw e } catch (e: Throwable) { Result.failure(e) }
            modelo.alConectar(r)
        }
    }
    override fun irse() {}
}

private fun vueltaDeGoogle(): String = js("new URLSearchParams(location.search).get('google') || ''")
private fun esPrueba(): Boolean = js("new URLSearchParams(location.search).has('prueba')")
/** Para no repetirlo al recargar. */
private fun limpiarDireccion(): Unit = js("{ history.replaceState(null, '', location.pathname + (new URLSearchParams(location.search).has('prueba') ? '?prueba' : '')); }")
/** Que el navegador no borre lo guardado si anda justo de sitio. Cada uno decide si hace caso. */
private fun pedirQueNoBorre(): Unit = js("{ if (navigator.storage && navigator.storage.persist) navigator.storage.persist().catch(() => {}); }")
private fun contar(e: String): Unit = js("{ console.error(e); }")

/** Si el intermediario sabe conectar con Google. Sin conexión no se sabe: se supone que sí, y ya fallará por la red. */
private suspend fun hayGoogle(): Boolean = try { alIntermediario("GET", "/api/config").takeIf { it.codigo == 200 }?.let { analizar(it.cuerpo).objeto()?.get("google").toString() == "true" } ?: false } catch (e: CancellationException) { throw e } catch (_: Throwable) { true }

fun main() {
    MainScope().launch {
        try { abrir() } catch (e: CancellationException) { throw e } catch (e: Throwable) {
            contar(e.stackTraceToString())
            noSePuede("Caudal no ha podido abrirse. Recarga la página; si sigue igual, prueba con otro navegador.")
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private suspend fun abrir() {
    val como = vueltaDeGoogle(); if (como.isNotEmpty()) limpiarDireccion()
    val (letra, synergym, version, notas) = coroutineScope { listOf("archivo.ttf", "synergym.png", "version.txt", "notas.json").map { async { recurso(it) } }.awaitAll() }
    Recursos.letra = letra; Recursos.synergym = synergym
    val caja = CajaCifrada.abrir(if (esPrueba()) "caudal-prueba:" else "caudal:")
    val aparato = AparatoWeb(caja, esPrueba(), version.decodeToString().trim(), notas.decodeToString())
    aparato.google.disponible = hayGoogle()
    val ambito = MainScope()
    val modelo = Modelo(aparato, ambito)
    val movil = MovilWeb(modelo, aparato, ambito)
    caja.alFallar = { modelo.noSeHaGuardado() }
    ambito.launch { aparato.google.acabarDeSalir() }
    aparato.alVolverLaRed { ambito.launch { aparato.google.acabarDeSalir() } }
    aparato.alTocarAviso = { sub, dia -> modelo.atender(Toque(sub, dia, null)) }
    aparato.alTocarSaldos = { modelo.verSaldos() }
    aparato.alTocarRepaso = { modelo.verRepaso() }
    ComposeViewport { App(modelo, movil) }
    quitarEspera()
    modelo.alEntrar(); modelo.alVolver(permisoDeAvisos())
    alCambiarDeVista { visible -> if (visible) { modelo.alEntrar(); modelo.alVolver(permisoDeAvisos()) } else modelo.alSalir() }
    alTomarElFoco { modelo.preguntarSiHaceFalta(movil) }
    alPedirVolver { volver() }
    pedirQueNoBorre()
    // la vuelta de Google: se termina de conectar, con su hoja a la vista
    if (como.isNotEmpty()) {
        movil.devuelto = true; movil.negado = when (como) { "si" -> null; "no" -> Motivo.CANCELADO; else -> Motivo.OTRO }
        modelo.verCopiaDeDrive()
        ambito.launch { while (modelo.nube.ocupada) delay(100); modelo.conectar(movil) }
    }
    delay(400); modelo.preguntarSiHaceFalta(movil)
}
