package com.suscripciones.calendario.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import java.time.LocalTime

/* Lo que las pantallas le piden al aparato, en el navegador: las mismas firmas que PropioAndroid. */

private class Vuelta(var activa: () -> Boolean, var hacer: () -> Unit)
private val vueltas = mutableListOf<Vuelta>()

/** Esc o el botón de atrás del navegador. Como en el móvil, manda el último que se puso. false si nadie lo quiere. */
internal fun volver(): Boolean = vueltas.lastOrNull { it.activa() }?.let { it.hacer(); true } ?: false

@Composable
fun AlVolver(activo: Boolean = true, hacer: () -> Unit) {
    val si by rememberUpdatedState(activo); val que by rememberUpdatedState(hacer)
    DisposableEffect(Unit) { val v = Vuelta({ si }, { que() }); vueltas += v; onDispose { vueltas -= v } }
}

@Composable
fun anchoDePantalla(): Int = (LocalWindowInfo.current.containerSize.width / LocalDensity.current.density).toInt()

/** Los archivos que vienen con la web, ya bajados antes de enseñar nada. */
internal object Recursos {
    var letra = ByteArray(0)
    lateinit var synergym: ByteArray
}

internal fun familia(ancho: Float) = FontFamily(listOf(400, 500, 600, 700).map {
    Font("archivo-$it-$ancho", Recursos.letra, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it), FontVariation.width(ancho)))
})

private val logo by lazy { BitmapPainter(org.jetbrains.skia.Image.makeFromEncoded(Recursos.synergym).toComposeImageBitmap()) }

@Composable
fun logoSynergym(): Painter = logo

interface Sistema {
    fun abrirWeb(web: String)
    /** false si no se ha podido. */
    fun copiar(texto: String): Boolean
    /** El menú de compartir del aparato; donde no lo hay, se copia. */
    fun compartir(texto: String): String?
    fun ajustesDeAvisos()
}

@Composable
fun sistema(): Sistema = remember { SistemaWeb }

private fun enOtraPestana(web: String): Unit = js("{ window.open(web, '_blank', 'noopener,noreferrer'); }")
private fun alPortapapeles(texto: String): Boolean = js("(() => { if (!navigator.clipboard) return false; navigator.clipboard.writeText(texto).catch(() => {}); return true; })()")
private fun compartirTexto(texto: String): Boolean = js("(() => { if (!navigator.share || !matchMedia('(pointer: coarse)').matches) return false; navigator.share({ text: texto }).catch(() => {}); return true; })()")
/** El navegador no deja abrir sus ajustes desde una página: solo se puede decir dónde están. */
private fun explicarAvisos(): Unit = js(
    """{ const d = document.createElement('dialog'); d.className = 'caudal';
        d.innerHTML = '<p>Para recibir avisos, pulsa el icono que hay a la izquierda de la dirección y permite las notificaciones.</p><form method="dialog"><button>Entendido</button></form>';
        d.onclose = () => d.remove(); document.body.appendChild(d); d.showModal(); }""",
)

private object SistemaWeb : Sistema {
    override fun abrirWeb(web: String) { if (web.startsWith("http://") || web.startsWith("https://")) enOtraPestana(web) }
    override fun copiar(texto: String) = alPortapapeles(texto)
    override fun compartir(texto: String): String? = if (compartirTexto(texto)) null else if (copiar(texto)) "Copiado" else "No se ha podido"
    override fun ajustesDeAvisos() = explicarAvisos()
}

private fun relojDe(hora: String, oscuro: Boolean, alAcabar: (String) -> Unit): JsAny = js(
    """(() => {
        const d = document.createElement('dialog'); d.className = 'caudal' + (oscuro ? ' oscuro' : '');
        d.innerHTML = '<form method="dialog"><input type="time" required><div><button value="no" formnovalidate>Cancelar</button><button value="si">Aceptar</button></div></form>';
        d.querySelector('input').value = hora;
        d.onclose = () => { d.remove(); alAcabar(d.returnValue === 'si' ? d.querySelector('input').value : ''); };
        document.body.appendChild(d); d.showModal(); return d;
    })()""",
)
private fun quitarReloj(d: JsAny): Unit = js("{ d.onclose = null; d.remove(); }")

@Composable
fun RelojDeHora(hora: LocalTime, alElegir: (LocalTime) -> Unit, alCerrar: () -> Unit) {
    val oscura = LocalPaleta.current.oscura
    DisposableEffect(Unit) {
        val reloj = relojDe(hora.toString(), oscura) { elegida -> if (elegida.length >= 5) alElegir(LocalTime.parse(elegida.take(5))); alCerrar() }
        onDispose { quitarReloj(reloj) }
    }
}

/* Cómo llaman los textos a este aparato y a lo que en cada sistema es distinto. */
const val APARATO = "dispositivo"
const val COMO_SE_GUARDA = "Se guarda cifrado en este navegador. Si borras sus datos se pierde: haz una copia desde Ajustes."
const val OTRO_APARATO = "otro aparato"
const val OTROS_APARATOS = "otros aparatos"
const val AVISOS_CUANDO = "Llegan mientras Caudal esté abierto en el navegador."
const val AVISO_DE_SALDOS = "Cuando algún saldo lleve un mes sin tocar, sale un recordatorio arriba de Patrimonio y, con Caudal abierto y los avisos activados, un aviso del navegador."
const val AVISO_DE_REPASO = "Cuando toque, sale un recordatorio arriba de Cuotas y, con Caudal abierto y los avisos activados, un aviso del navegador, para preguntarte si las sigues usando."
const val AVISOS_BLOQUEADOS = "El navegador los tiene bloqueados. Actívalos en el candado que hay junto a la dirección."
const val AVISOS_AJUSTES = "Cómo activarlos"
const val LO_DE_FUERA = "Los avisos"
const val TEXTO_SIN_ALTA = "La copia en Google Drive todavía no está disponible en la web. Mientras tanto, puedes guardarla en un archivo."
