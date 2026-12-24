package com.suscripciones.calendario.calendario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.diaLargo
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.nombreMes
import com.suscripciones.calendario.cobros.semanasDe
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Logo
import com.suscripciones.calendario.ui.Paleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.salida
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.vivo
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

private val DICHO = mapOf(Estado.PAGADO to "pagado", Estado.PENDIENTE to "pendiente", Estado.FALLIDO to "fallido", Estado.CADUCA to "caduca")

@Immutable
data class Tramito(val desde: LocalDate, val hasta: LocalDate) { operator fun contains(d: LocalDate) = d in desde..hasta }

/** Lo que hay escrito en la hoja de un mes. */
@Composable
fun Pagina(mes: YearMonth, cobros: List<Cobro>, hoy: LocalDate, elegidos: Tramito?, onDia: (LocalDate) -> Unit, onTramo: (LocalDate, LocalDate) -> Unit, onPasar: (Int) -> Unit) {
    val semanas = remember(mes) { semanasDe(mes) }
    val porDia = remember(cobros) { cobros.groupBy { it.dia } }
    Column(Modifier.fillMaxSize().padding(bottom = 4.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            val nombre = nombreMes(mes).replaceFirstChar { it.uppercase() }
            Texto(if (mes.year == hoy.year) nombre else "$nombre ${mes.year}", Modifier.weight(1f).semantics { heading() }, 26.sp, peso = 700, familia = Ancha, lineas = 1, alto = 1.2f, juntar = -.02f)
            Flecha("Mes anterior", false) { onPasar(-1) }
            Flecha("Mes siguiente", true) { onPasar(1) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            for (d in listOf("L", "M", "X", "J", "V", "S", "D")) Suave(d, Modifier.weight(1f).padding(vertical = 4.dp).clearAndSetSemantics { }, alinear = TextAlign.Center)
        }
        val alPulsar by rememberUpdatedState(onDia); val alRecorrer by rememberUpdatedState(onTramo)
        Column(Modifier.fillMaxWidth().weight(1f).pointerInput(semanas) {
            fun diaEn(o: Offset): LocalDate? = semanas.getOrNull((o.y / (size.height / semanas.size.toFloat())).toInt())
                ?.getOrNull((o.x / (size.width / 7f)).toInt())?.takeIf { o.x >= 0 && o.y >= 0 && YearMonth.from(it) == mes }
            // un toque elige el día; en horizontal se recorren varios, y en vertical se deja pasar para desplazar la pantalla
            awaitEachGesture {
                val abajo = awaitFirstDown(); val primero = diaEn(abajo.position); var recorre = false; var ultimo = primero
                while (true) {
                    val c = awaitPointerEvent().changes.firstOrNull { it.id == abajo.id } ?: break
                    if (c.isConsumed) break
                    if (!c.pressed) { if (!recorre && primero != null) alPulsar(primero); break }
                    val ido = c.position - abajo.position
                    if (!recorre) { if (abs(ido.y) > viewConfiguration.touchSlop && abs(ido.y) > abs(ido.x)) break; recorre = abs(ido.x) > viewConfiguration.touchSlop }
                    if (recorre && primero != null) {
                        if (c.positionChange() != Offset.Zero) c.consume()
                        val d = diaEn(c.position)
                        if (d != null && d != ultimo) { ultimo = d; alRecorrer(primero, d) }
                    }
                }
            }
        }) {
            for (semana in semanas) Row(Modifier.fillMaxWidth().weight(1f)) {
                for (dia in semana) {
                    val hueco = Modifier.weight(1f).fillMaxHeight()
                    if (YearMonth.from(dia) != mes) Box(hueco)
                    else Dia(dia, porDia[dia].orEmpty(), dia == hoy, elegidos, hueco) { onDia(dia) }
                }
            }
        }
    }
}

@Composable
private fun Flecha(nombre: String, siguiente: Boolean, onClick: () -> Unit) {
    val tinta = LocalPaleta.current.texto
    Box(Modifier.size(48.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick).semantics { contentDescription = nombre }.drawBehind {
        val u = 24.dp.toPx() / 24; val s = if (siguiente) 1 else -1
        val p = Path().apply { moveTo(center.x - 3 * u * s, center.y - 6 * u); lineTo(center.x + 3 * u * s, center.y); lineTo(center.x - 3 * u * s, center.y + 6 * u) }
        drawPath(p, tinta, style = Stroke(2f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    })
}

/** El fondo de un día según cómo esté su cobro: vivo si está por pagar, apagado si ya está pagado. */
internal fun rellenoDe(estado: Estado, vivo: Color, color: Paleta): Color = when (estado) { Estado.PENDIENTE -> vivo; Estado.PAGADO -> lerp(color.fondo, vivo, .17f); Estado.FALLIDO -> color.fondo; Estado.CADUCA -> color.superficie }
internal fun bordeDe(estado: Estado, color: Paleta): Color? = when (estado) { Estado.FALLIDO -> color.mal; Estado.CADUCA -> color.textoSuave; else -> null }
private fun logoDe(estado: Estado, vivo: Color, color: Paleta): Color = when (estado) { Estado.PENDIENTE -> tintaSobre(vivo); Estado.PAGADO -> lerp(vivo, color.texto, .3f); Estado.FALLIDO -> color.mal; Estado.CADUCA -> color.texto }

@Composable
private fun Dia(dia: LocalDate, cobros: List<Cobro>, esHoy: Boolean, elegidos: Tramito?, modifier: Modifier, onClick: () -> Unit) {
    val color = LocalPaleta.current; val forma = RoundedCornerShape(12.dp)
    val elegido = elegidos != null && dia in elegidos; val salida = salida()
    val dicho = (listOf((if (esHoy) "Hoy, " else "") + diaLargo(dia)) + cobros.map { if (it.estado == Estado.CADUCA) "${it.sub.nombre} caduca" else "${it.sub.nombre} ${dinero(it.centimos)}, ${DICHO[it.estado]}" }).joinToString(". ")
    Box(
        // al elegir unos días, los demás se apagan
        modifier.then(salida.toque).padding(2.dp).clearAndSetSemantics { contentDescription = dicho; selected = elegido; onClick { onClick(); true } }.alpha(if (elegidos == null || elegido) 1f else .3f)
            .then(if (esHoy) Modifier.border(2.dp, color.texto, forma) else Modifier).then(if (esHoy && cobros.isNotEmpty()) Modifier.padding(3.5.dp) else Modifier),
        Alignment.Center,
    ) {
        val numero = @Composable { tinta: Color, fuerte: Boolean -> Texto("${dia.dayOfMonth}", tamano = if (fuerte) 13.sp else 16.sp, color = tinta, peso = if (fuerte || esHoy) 700 else 400, cifras = true, alto = 1.15f) }
        if (cobros.isEmpty()) return@Box numero(if (esHoy || elegido) color.texto else color.textoSuave, false)
        Row(salida.hueco.fillMaxSize().clip(if (esHoy) RoundedCornerShape(8.dp) else forma)) {
            // si hay más de dos, el resto se ve al tocar
            for (c in cobros.take(2)) {
                val vivo = color.vivo(c.sub.aspecto)
                Box(Modifier.weight(1f).fillMaxHeight().background(rellenoDe(c.estado, vivo, color)).padding(bottom = 17.dp), Alignment.Center) { Logo(c.sub, if (cobros.size > 1) 15.dp else 23.dp, logoDe(c.estado, vivo, color), if (cobros.size == 1) salida.parte("logo") else Modifier) }
            }
        }
        // con dos mitades, el número va sobre la línea que las separa: lleva su propio fondo
        val solo = cobros.singleOrNull()
        val borde = cobros.take(2).firstNotNullOfOrNull { bordeDe(it.estado, color) }
        if (borde != null) Box(Modifier.fillMaxSize().border(2.dp, borde, if (esHoy) RoundedCornerShape(8.dp) else forma))
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp).then(if (solo == null) Modifier.clip(CircleShape).background(color.fondo).padding(horizontal = 5.dp) else Modifier)) {
            numero(if (solo?.estado == Estado.PENDIENTE) tintaSobre(color.vivo(solo.sub.aspecto)) else color.texto, true)
        }
    }
}
