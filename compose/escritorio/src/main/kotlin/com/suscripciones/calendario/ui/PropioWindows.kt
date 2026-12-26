package com.suscripciones.calendario.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.net.URI
import java.time.LocalTime

/*
 * La pareja de ui/PropioAndroid.kt: lo que las pantallas le piden directamente al sistema, con las mismas firmas.
 */

/* Cómo llaman los textos a este aparato y a lo que en cada sistema es distinto. */
const val APARATO = "ordenador"
const val OTRO_APARATO = "otro aparato"
const val OTROS_APARATOS = "otros aparatos"
const val AVISOS_CUANDO = "Llegan mientras Caudal siga junto al reloj, aunque cierres la ventana."
const val AVISO_DE_SALDOS = "Cuando algún saldo lleve un mes sin tocar, sale un recordatorio arriba de Patrimonio."
const val AVISO_DE_REPASO = "Cuando toque, sale un recordatorio arriba de Cuotas para preguntarte si las sigues usando."
const val AVISOS_BLOQUEADOS = "Windows los tiene bloqueados. Actívalos en los ajustes del ordenador."
const val AVISOS_AJUSTES = "Abrir ajustes del ordenador"
const val LO_DE_FUERA = "Los avisos y el icono junto al reloj"
const val TEXTO_SIN_ALTA = "Google todavía no reconoce esta app. Revisa el cliente «App de escritorio» y que la API de Drive esté activada en Google Cloud."

/** Lo que responde a «atrás», que en el ordenador es la tecla Escape: manda lo último que se ha puesto. */
object Atras {
    private val quienes = mutableListOf<() -> (() -> Unit)?>()
    fun apuntar(quien: () -> (() -> Unit)?): () -> Unit { quienes += quien; return { quienes -= quien } }
    /** false si no había a quién. */
    fun volver(): Boolean = quienes.asReversed().firstNotNullOfOrNull { it() }?.let { it(); true } ?: false
}

@Composable
fun AlVolver(activo: Boolean = true, hacer: () -> Unit) {
    val ahora by rememberUpdatedState(if (activo) hacer else null)
    DisposableEffect(Unit) { val quitar = Atras.apuntar { ahora }; onDispose { quitar() } }
}

@Composable
fun anchoDePantalla(): Int = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }.value.toInt()

internal fun recurso(nombre: String): ByteArray =
    Atras::class.java.getResourceAsStream("/$nombre")?.use { it.readBytes() } ?: error("falta $nombre")

private val letra by lazy { recurso("archivo.ttf") }

internal fun familia(ancho: Float) = FontFamily(
    listOf(400, 500, 600, 700).map { peso ->
        Font("archivo-$ancho-$peso", letra, FontWeight(peso), FontStyle.Normal, FontVariation.Settings(FontVariation.weight(peso), FontVariation.width(ancho)))
    },
)

private val synergym by lazy { org.jetbrains.skia.Image.makeFromEncoded(recurso("synergym.png")).toComposeImageBitmap() }

@Composable
fun logoSynergym(): Painter = remember { BitmapPainter(synergym) }

interface Sistema {
    fun abrirWeb(web: String)
    /** false si no se ha podido. */
    fun copiar(texto: String): Boolean
    /** En el ordenador no hay menú de compartir: se copia, para pegarlo donde se quiera. */
    fun compartir(texto: String): String?
    fun ajustesDeAvisos()
}

@Composable
fun sistema(): Sistema = SistemaWindows

object SistemaWindows : Sistema {
    fun abrir(web: URI) = Desktop.getDesktop().browse(web)
    override fun abrirWeb(web: String) { runCatching { abrir(URI(web)) } }
    override fun copiar(texto: String) = runCatching { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(texto), null) }.isSuccess
    override fun compartir(texto: String): String? = if (copiar(texto)) "Copiado" else "No se ha podido"
    override fun ajustesDeAvisos() { runCatching { ProcessBuilder("explorer.exe", "ms-settings:notifications").start() } }
}

/** El reloj del móvil es de Android: aquí, la hora y los minutos con flechas. */
@Composable
fun RelojDeHora(hora: LocalTime, alElegir: (LocalTime) -> Unit, alCerrar: () -> Unit) {
    Dialog(onDismissRequest = alCerrar) { Ruedas(hora, alElegir, alCerrar) }
}

@Composable
private fun Ruedas(hora: LocalTime, alElegir: (LocalTime) -> Unit, alCerrar: () -> Unit) {
    var h by remember { mutableIntStateOf(hora.hour) }; var m by remember { mutableIntStateOf(hora.minute) }
    val color = LocalPaleta.current
    Column(Modifier.widthIn(max = 320.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(color.tarjeta).padding(24.dp), Arrangement.spacedBy(20.dp), Alignment.CenterHorizontally) {
        @Composable fun rueda(nombre: String, valor: Int, tope: Int, paso: Int, poner: (Int) -> Unit) = Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.tocable { poner((valor + paso) % tope) }.size(56.dp, 40.dp).semantics { contentDescription = "Más $nombre" }, Alignment.Center) { Texto("▲", tamano = 16.sp) }
            Texto("%02d".format(valor), tamano = 40.sp, peso = 700, familia = Ancha, cifras = true, alinear = TextAlign.Center)
            Box(Modifier.tocable { poner((valor - paso + tope) % tope) }.size(56.dp, 40.dp).semantics { contentDescription = "Menos $nombre" }, Alignment.Center) { Texto("▼", tamano = 16.sp) }
        }
        Row(Modifier, Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            rueda("horas", h, 24, 1) { h = it }
            Texto(":", tamano = 40.sp, peso = 700)
            rueda("minutos", m, 60, 5) { m = it }
        }
        Principal("Aceptar") { alElegir(LocalTime.of(h, m)); alCerrar() }
        Enlace("Cancelar", alTocar = alCerrar)
    }
}
