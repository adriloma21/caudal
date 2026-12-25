package com.suscripciones.calendario

import com.suscripciones.calendario.datos.TIPO_COPIA
import com.suscripciones.calendario.datos.TOPE_COPIA
import java.io.IOException
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.cobros.TIPO_EXCEL
import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.objeto
import com.suscripciones.calendario.datos.texto
import com.suscripciones.calendario.fuera.Toque
import com.suscripciones.calendario.ui.Recursos
import com.suscripciones.calendario.ui.volver
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.encoding.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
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
    /** Windows Hello: la huella, la cara o el PIN del PC. */
    override fun pedirLlave(titulo: String, alResponder: (Respuesta) -> Unit) {
        modelo.alResponder = alResponder
        ambito.launch {
            val r = llaveDelPC(aparato.caja)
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
    override fun pedirGoogle() {
        ambito.launch {
            val r = try { Result.success(aparato.pedirCuenta()) } catch (e: CancellationException) { throw e } catch (e: Throwable) { Result.failure(e) }
            modelo.alConectar(r)
        }
    }
    override fun irse() {}
}

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    MainScope().launch {
        val inicio = runCatching { alAyudante("GET", "/api/config").takeIf { it.codigo == 200 }?.let { analizar(it.cuerpo).objeto() } }.getOrNull()
        if (inicio == null) { noSePuede("Caudal no encuentra su ayudante. Ábrelo desde el programa de Windows («Abrir en el navegador»)."); return@launch }
        Recursos.letra = recurso("archivo.ttf"); Recursos.synergym = recurso("synergym.png")
        val aparato = AparatoWeb(inicio["prueba"].texto() == "si", recurso("version.txt").decodeToString().trim(), recurso("notas.json").decodeToString(), inicio["drive"].texto())
        val ambito = MainScope()
        val modelo = Modelo(aparato, ambito)
        val movil = MovilWeb(modelo, aparato, ambito)
        aparato.alTocarAviso = { sub, dia -> modelo.atender(Toque(sub, dia, null)) }
        ComposeViewport { App(modelo, movil) }
        quitarEspera()
        modelo.alEntrar(); modelo.alVolver(permisoDeAvisos())
        alCambiarDeVista { visible -> if (visible) { modelo.alEntrar(); modelo.alVolver(permisoDeAvisos()) } else modelo.alSalir() }
        alTomarElFoco { modelo.preguntarSiHaceFalta(movil) }
        alPedirVolver { volver() }
        delay(400); modelo.preguntarSiHaceFalta(movil)
    }
}
