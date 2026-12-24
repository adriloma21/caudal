package com.suscripciones.calendario.calendario

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.diaLargo
import com.suscripciones.calendario.cobros.diaSemana
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.nombreMes
import com.suscripciones.calendario.cobros.semanasDe
import com.suscripciones.calendario.ui.CIFRAS
import com.suscripciones.calendario.ui.ESQUINA_ICONO
import com.suscripciones.calendario.ui.Geist
import com.suscripciones.calendario.ui.Inter
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Mosaico
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

private val DICHO = mapOf(Estado.PAGADO to "pagado", Estado.PENDIENTE to "pendiente", Estado.FALLIDO to "fallido", Estado.CADUCA to "caduca")

/** Un ángulo fijo, un pelín descuidado, para cada pegatina. */
private fun inclinacion(id: String) = id.fold(7) { n, c -> (n * 31 + c.code) % 997 } % 9 - 4f

@Immutable
data class Tramito(val desde: LocalDate, val hasta: LocalDate) { operator fun contains(d: LocalDate) = d in desde..hasta }

/** Lo que hay escrito en la hoja de un mes. */
@Composable
fun Pagina(mes: YearMonth, cobros: List<Cobro>, hoy: LocalDate, elegidos: Tramito?, onDia: (LocalDate) -> Unit, onTramo: (LocalDate, LocalDate) -> Unit, onPasar: (Int) -> Unit) {
    val color = LocalPaleta.current
    val semanas = remember(mes) { semanasDe(mes) }
    val porDia = remember(cobros) { cobros.groupBy { it.dia } }
    Column(Modifier.fillMaxSize().padding(16.dp, 14.dp, 16.dp, 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
            BasicText(
                buildAnnotatedString { append(nombreMes(mes).replaceFirstChar { it.uppercase() }); append(' '); withStyle(SpanStyle(color.tintaSuave, fontWeight = FontWeight(400))) { append(mes.year.toString()) } },
                Modifier.weight(1f), TextStyle(color.tinta, 22.sp, FontWeight(500), fontFamily = Geist, letterSpacing = (-.44).sp),
            )
            Flecha("Mes anterior", false) { onPasar(-1) }
            Flecha("Mes siguiente", true) { onPasar(1) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            for (d in semanas[0]) BasicText(diaSemana(d), Modifier.weight(1f).padding(vertical = 4.dp).clearAndSetSemantics { }, TextStyle(color.tintaSuave, 12.sp, fontFamily = Inter, textAlign = androidx.compose.ui.text.style.TextAlign.Center))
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
                semana.forEachIndexed { i, dia ->
                    val hueco = Modifier.weight(1f).fillMaxHeight()
                    if (YearMonth.from(dia) != mes) Box(hueco.clearAndSetSemantics { }, Alignment.Center) { BasicText("${dia.dayOfMonth}", style = CIFRAS.copy(color.tintaTenue, 14.sp)) }
                    else Dia(dia, porDia[dia].orEmpty(), dia == hoy, elegidos, i, hueco) { onDia(dia) }
                }
            }
        }
    }
}

@Composable
private fun Flecha(nombre: String, siguiente: Boolean, onClick: () -> Unit) {
    val tinta = LocalPaleta.current.tintaSuave
    Box(Modifier.size(40.dp, 44.dp).clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick).semantics { contentDescription = nombre }.drawBehind {
        val u = 19.dp.toPx() / 24; val s = if (siguiente) 1 else -1
        val p = Path().apply { moveTo(center.x - 3 * u * s, center.y - 6 * u); lineTo(center.x + 3 * u * s, center.y); lineTo(center.x - 3 * u * s, center.y + 6 * u) }
        drawPath(p, tinta, style = Stroke(1.75f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
    })
}

@Composable
private fun Dia(dia: LocalDate, cobros: List<Cobro>, esHoy: Boolean, elegidos: Tramito?, columna: Int, modifier: Modifier, onClick: () -> Unit) {
    val color = LocalPaleta.current
    val elegido = elegidos != null && dia in elegidos
    val dicho = (listOf(diaLargo(dia)) + cobros.map { if (it.estado == Estado.CADUCA) "${it.sub.nombre} caduca" else "${it.sub.nombre} ${dinero(it.centimos)}, ${DICHO[it.estado]}" }).joinToString(". ")
    Box(
        modifier.clearAndSetSemantics { contentDescription = dicho; selected = elegido; onClick { onClick(); true } }.drawBehind {
            if (!elegido) return@drawBehind
            // como pasado con un subrayador: una banda lisa de puntas algo desiguales
            val abre = dia == elegidos!!.desde || columna == 0; val cierra = dia == elegidos.hasta || columna == 6
            val g = CornerRadius(8.dp.toPx()); val f = CornerRadius(4.dp.toPx()); val nada = CornerRadius.Zero
            drawPath(Path().apply { addRoundRect(RoundRect(Rect(if (abre) size.width * .04f else -.5f, size.height * .14f, size.width * if (cierra) .96f else 1f, size.height * .86f), if (abre) g else nada, if (cierra) f else nada, if (cierra) g else nada, if (abre) f else nada)) }, color.marcador)
        }, Alignment.Center,
    ) {
        if (cobros.isEmpty()) Box(Modifier.size(32.dp).then(if (esHoy) Modifier.background(color.tinta, CircleShape) else Modifier), Alignment.Center) {
            BasicText("${dia.dayOfMonth}", style = CIFRAS.copy(if (esHoy) color.papel else color.tinta, 14.sp, if (esHoy) FontWeight(500) else FontWeight(400)))
        } else Box(contentAlignment = Alignment.Center) {
            val varios = cobros.size > 1
            cobros.take(2).forEachIndexed { i, c ->
                Pegatina(c, if (varios) 28.dp else 34.dp, if (!varios) Modifier else if (i == 0) Modifier.offset((-5).dp, (-2).dp) else Modifier.offset(5.dp, 2.dp))
            }
            Etiqueta(dia, cobros, esHoy, Modifier.align(Alignment.BottomEnd).offset(9.dp, 6.dp))
        }
    }
}

@Composable
private fun Pegatina(cobro: Cobro, lado: Dp, modifier: Modifier) {
    val relieve = LocalPaleta.current.relieve
    Mosaico(cobro.sub, lado, modifier.rotate(remember(cobro.sub.id) { inclinacion(cobro.sub.id) })
        .dropShadow(ESQUINA_ICONO, Shadow(6.dp, relieve.copy(.38f), (-1).dp, DpOffset(0.dp, 3.dp)))
        .dropShadow(ESQUINA_ICONO, Shadow(1.dp, relieve.copy(.3f), 0.dp, DpOffset(0.dp, 1.dp))))
}

@Composable
private fun Etiqueta(dia: LocalDate, cobros: List<Cobro>, esHoy: Boolean, modifier: Modifier) {
    val color = LocalPaleta.current
    val mal = cobros.any { it.estado == Estado.FALLIDO }; val bien = cobros.all { it.estado == Estado.PAGADO }
    val fondo = if (esHoy) color.tinta else if (mal) color.mal else color.etiqueta
    val tinta = if (esHoy) color.papel else if (mal) color.sobreMal else color.tinta
    Row(
        modifier.height(17.dp).widthIn(18.dp).dropShadow(CircleShape, Shadow(3.dp, color.relieve.copy(.3f), 0.dp, DpOffset(0.dp, 1.dp))).clip(CircleShape).background(fondo).padding(horizontal = 4.dp),
        Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        if (mal || bien) Box(Modifier.size(10.dp).drawBehind { if (mal) aviso(tinta) else visto(color.bien) })
        BasicText("${dia.dayOfMonth}", style = CIFRAS.copy(tinta, 11.sp, FontWeight(500)))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.trazo(color: Color, trazar: Path.(Float) -> Unit) {
    val u = size.width / 24
    drawPath(Path().apply { trazar(u) }, color, style = Stroke(3 * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
private fun androidx.compose.ui.graphics.drawscope.DrawScope.visto(color: Color) = trazo(color) { u -> moveTo(20 * u, 6 * u); lineTo(9 * u, 17 * u); lineTo(4 * u, 12 * u) }
private fun androidx.compose.ui.graphics.drawscope.DrawScope.aviso(color: Color) = trazo(color) { u ->
    moveTo(12 * u, 3 * u); lineTo(22 * u, 20.5f * u); lineTo(2 * u, 20.5f * u); close(); moveTo(12 * u, 9 * u); lineTo(12 * u, 13 * u); moveTo(12 * u, 17 * u); lineTo(12.01f * u, 17 * u)
}
