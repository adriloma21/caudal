package com.suscripciones.calendario.calendario

import androidx.compose.animation.core.Animatable
import com.suscripciones.calendario.ui.ritmo
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

private val POSARSE = ritmo(.12f, .8f, .16f, 1f)

/** Un importe cuyas cifras giran como rodillos hasta el valor nuevo. Los huecos se cuentan desde el final, para que crezca por la izquierda. */
@Composable
fun Rodillos(valor: Long, formato: (Long) -> String, estilo: TextStyle, modifier: Modifier = Modifier) {
    var visto by remember { mutableStateOf(valor) }
    var sube by remember { mutableStateOf(true) }
    if (visto != valor) { sube = valor >= visto; visto = valor }
    val texto = formato(valor)
    var huecos by remember { mutableIntStateOf(texto.length) }
    if (texto.length > huecos) huecos = texto.length
    val medidor = rememberTextMeasurer(24)
    val em = with(LocalDensity.current) { estilo.fontSize.toPx() }
    val extra = (em * .22f).roundToInt()
    Row(
        // la ventana sobresale un poco del renglón para que las cifras se desvanezcan en vez de cortarse
        modifier.layout { m, c -> val r = m.measure(c); layout(r.width, r.height - 2 * extra) { r.place(0, -extra) } }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val f = em * .24f / size.height
                drawRect(Brush.verticalGradient(0f to Color.Transparent, f to Color.Black, 1 - f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            },
    ) {
        for (i in huecos - 1 downTo 0) key(i) { Rodillo(texto.getOrNull(texto.length - 1 - i), (texto.length - 1 - i).coerceAtLeast(0), sube, estilo, medidor, em, extra) }
    }
}

private fun tira(de: Char?, a: Char, sube: Boolean): List<Char?> {
    if (de == a) return listOf(a)
    if (!a.isDigit()) return listOf(de, a)
    if (de == null || !de.isDigit()) return listOf(de) + List(7) { '0' + (a - '0' + (it + 1) * 3) % 10 } + a
    val x = de - '0'; val y = a - '0'; val pasos = 10 + if (sube) (y - x + 10) % 10 else (x - y + 10) % 10
    return List(pasos + 1) { '0' + (x + (if (sube) it else -it) + 100) % 10 }
}

@Composable
private fun Rodillo(letra: Char?, orden: Int, sube: Boolean, estilo: TextStyle, medidor: TextMeasurer, em: Float, extra: Int) {
    var celdas by remember { mutableStateOf(listOf(letra)) }
    val pos = remember { Animatable(0f) }
    LaunchedEffect(letra) {
        if (letra == null || celdas.last() == letra) return@LaunchedEffect
        val i = pos.value.roundToInt().coerceIn(celdas.indices)
        val resto = pos.value - i
        val nueva = tira(celdas[i], letra, sube)
        pos.snapTo(resto); celdas = nueva
        pos.animateTo(nueva.lastIndex.toFloat(), tween(900 + orden * 70, easing = POSARSE))
    }
    fun medir(c: Char) = medidor.measure(c.toString(), estilo, softWrap = false, maxLines = 1)
    val muestra = remember(letra, estilo) { medir(letra ?: '0') }
    val ancho by animateFloatAsState(if (letra == null) 0f else muestra.size.width.toFloat(), spring(1f, 76f), label = "ancho")
    val alto = (em * 1.15f).roundToInt()
    Box(Modifier.layout { m, c -> val w = ancho.roundToInt(); val r = m.measure(androidx.compose.ui.unit.Constraints.fixed(w, alto + 2 * extra)); layout(w, alto + 2 * extra) { r.place(0, 0) } }.drawBehind {
        // una cifra que sobra se borra a la vez que se cierra su hueco
        val presencia = if (letra != null) 1f else (size.width / medir(celdas.last() ?: return@drawBehind).size.width).coerceIn(0f, 1f)
        if (presencia == 0f) return@drawBehind
        val p = pos.value; val centro = floor(p).toInt()
        for (i in centro - 1..centro + 2) {
            val c = celdas.getOrNull(i) ?: continue
            val y = (i - p) * em * 1.6f
            if (abs(y) > alto + extra) continue
            val t = medir(c)
            drawText(t, topLeft = Offset((size.width - t.size.width) / 2, extra + y + (alto - t.size.height) / 2f), alpha = presencia)
        }
    })
}
