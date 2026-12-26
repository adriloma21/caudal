package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.patrimonio.CambioPlazo
import com.suscripciones.calendario.patrimonio.Dia
import com.suscripciones.calendario.patrimonio.Plazo
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.CRECE
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.contraste
import com.suscripciones.calendario.ui.tocable
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/** Entre qué valores va la gráfica. No empieza en cero, para que los cambios se vean; por eso debajo se dice entre qué valores se mueve. */
class Escala(val abajo: Long, val arriba: Long) {
    /** 0 arriba del todo y 1 abajo, como se dibuja. */
    fun y(valor: Long): Float = ((arriba - valor).toDouble() / (arriba - abajo)).toFloat()
}
fun escalaDe(dias: List<Dia>): Escala {
    val menor = dias.minOf { minOf(it.valor, it.puesto) }; val mayor = dias.maxOf { maxOf(it.valor, it.puesto) }
    // con todo igual, la línea va por el medio y no se divide entre cero
    val aire = maxOf((mayor - menor) / 12, maxOf(mayor, -mayor) / 200, 1L)
    // solo el total con deudas puede quedar por debajo de cero
    return Escala(if (menor >= 0) maxOf(0L, menor - aire) else menor - aire, mayor + aire)
}
/** Dónde cae un día, de 0 a 1. Por fecha y no por orden: puede faltar alguno. */
fun lugarDe(dia: LocalDate, dias: List<Dia>): Float {
    val desde = dias.first().dia.toEpochDay(); val total = dias.last().dia.toEpochDay() - desde
    return if (total <= 0) 0f else ((dia.toEpochDay() - desde).toDouble() / total).toFloat()
}
/** El día más cercano a un punto de la gráfica, de 0 a 1. */
fun masCerca(dias: List<Dia>, x: Float): Int = dias.indices.minBy { abs(lugarDe(dias[it].dia, dias) - x) }
fun gananciaDe(d: Dia): Double? = if (d.puesto > 0) (d.valor - d.puesto).toDouble() / d.puesto else null
/** El color de la línea: el de la inversión, si se ve sobre el fondo. */
internal fun lineaDe(vivo: Color, fondo: Color, texto: Color) = if (contraste(vivo, fondo) >= 3f) vivo else texto

private val LADO = 6.dp

/** La evolución: lo que vale y, a trazos, lo que se ha puesto. Al arrastrar el dedo enseña cada día. */
@Composable
internal fun Grafica(dias: List<Dia>, plazo: Plazo, tapado: Boolean, linea: Color, cambio: CambioPlazo?, alto: Dp = 180.dp, alPlazo: (Plazo) -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
    if (dias.size < 2) Suave("Aún no hay precios de bastantes días para dibujar este plazo.", tamano = 14.sp)
    else {
        var elegido by remember(dias) { mutableStateOf<Int?>(null) }; val d = elegido?.let(dias::getOrNull); val color = LocalPaleta.current
        val rango = remember(dias) { "Entre ${euros(dias.minOf { it.valor })} y ${euros(dias.maxOf { it.valor })}" }
        if (cambio != null) Cambio(cambio, plazo, tapado)
        // ocupa siempre lo mismo: la gráfica no se mueve bajo el dedo. Lo lee la propia gráfica
        Column(Modifier.fillMaxWidth().heightIn(min = with(LocalDensity.current) { 46.sp.toDp() }).clearAndSetSemantics { }) {
            Suave(if (d != null) fechaCompleta(d.dia) else "Del ${diaCorto(dias.first().dia)} ${dias.first().dia.year} al ${diaCorto(dias.last().dia)} ${dias.last().dia.year}", tamano = 14.sp)
            if (d == null) Texto(if (tapado) "Desliza el dedo para ver cada día" else rango, tamano = 15.sp, peso = 600, cifras = true)
            else Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) { Texto(euros(d.valor, tapado), tamano = 17.sp, peso = 700, cifras = true, alto = 1.3f); Variacion(null, gananciaDe(d), tapado, Modifier.weight(1f, false)) }
        }
        Lienzo(dias, plazo, linea, elegido, "Evolución" + if (tapado) "" else ". $rango", { x -> fechaCompleta(x.dia) + ": " + (if (tapado) "" else "${euros(x.valor)}, ") + variacionLeida(null, gananciaDe(x), tapado) }, alto) { elegido = it }
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.spacedBy(16.dp)) { Clave("Lo que vale", linea, false); Clave("Lo que has puesto", color.textoSuave, true) }
    }
    Plazos(plazo, alPlazo)
}

/** Lo que han cambiado las inversiones en el plazo, sin contar el dinero que se ha metido o sacado. */
@Composable
private fun Cambio(c: CambioPlazo, plazo: Plazo, tapado: Boolean) = Column(Modifier.fillMaxWidth()) {
    Suave(if (c.entero) "Desde el principio" else when (plazo) { Plazo.MES -> "En el último mes"; Plazo.MEDIO -> "En los últimos 6 meses"; else -> "En el último año" }, tamano = 14.sp)
    Variacion(c.centimos, c.parte, tapado, tamano = 22.sp, peso = 700)
    Suave(if (c.movido) "Sin contar lo que has metido o sacado" else "No has metido ni sacado dinero", tamano = 13.sp)
}

@Composable
private fun Lienzo(dias: List<Dia>, plazo: Plazo, linea: Color, elegido: Int?, nombre: String, leer: (Dia) -> String, alto: Dp, alElegir: (Int?) -> Unit) {
    val color = LocalPaleta.current; val escala = remember(dias) { escalaDe(dias) }
    // al cambiar de plazo se dibuja de izquierda a derecha
    val sale = remember(plazo) { Animatable(0f) }; LaunchedEffect(sale) { sale.animateTo(1f, tween(600, easing = CRECE)) }
    val cual by rememberUpdatedState(elegido); val elegir by rememberUpdatedState(alElegir)
    Box(
        Modifier.fillMaxWidth().height(alto).semantics {
            // para quien no ve la gráfica es un control que se sube y se baja, y dice cada día
            contentDescription = nombre; stateDescription = leer(dias[elegido ?: dias.lastIndex])
            progressBarRangeInfo = ProgressBarRangeInfo((elegido ?: dias.lastIndex).toFloat(), 0f..dias.lastIndex.toFloat())
            setProgress { a ->
                // con pocos días, el paso del lector es menor que uno: que avance al menos uno
                val ahora = cual ?: dias.lastIndex; val i = a.roundToInt()
                elegir((if (i != ahora) i else if (a > ahora) i + 1 else if (a < ahora) i - 1 else i).coerceIn(0, dias.lastIndex)); true
            }
        }.pointerInput(dias) {
            val lado = LADO.toPx(); fun ir(x: Float) = elegir(masCerca(dias, ((x - lado) / (size.width - 2 * lado)).coerceIn(0f, 1f)))
            detectHorizontalDragGestures({ ir(it.x) }, { elegir(null) }, { elegir(null) }) { toque, _ -> toque.consume(); ir(toque.position.x) }
        }.drawWithCache {
            val lado = LADO.toPx(); val ancho = size.width - 2 * lado; val trazos = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
            fun x(d: Dia) = lado + lugarDe(d.dia, dias) * ancho
            fun y(valor: Long) = escala.y(valor) * size.height
            val vale = Path(); val puesto = Path()
            dias.forEachIndexed { i, d ->
                if (i == 0) { vale.moveTo(x(d), y(d.valor)); puesto.moveTo(x(d), y(d.puesto)) }
                // lo puesto no sube poco a poco: salta el día en que se compra
                else { vale.lineTo(x(d), y(d.valor)); puesto.lineTo(x(d), y(dias[i - 1].puesto)); puesto.lineTo(x(d), y(d.puesto)) }
            }
            val area = Path().apply { addPath(vale); lineTo(x(dias.last()), size.height); lineTo(x(dias.first()), size.height); close() }
            val relleno = Brush.verticalGradient(listOf(linea.copy(alpha = .2f), linea.copy(alpha = 0f)))
            onDrawBehind {
                clipRect(right = size.width * sale.value) {
                    drawPath(area, relleno)
                    drawPath(puesto, color.textoSuave, style = Stroke(1.5.dp.toPx(), pathEffect = trazos))
                    drawPath(vale, linea, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                val d = dias.getOrNull(cual ?: -1) ?: return@onDrawBehind; val donde = Offset(x(d), y(d.valor))
                drawLine(color.borde, Offset(donde.x, 0f), Offset(donde.x, size.height), 1.5.dp.toPx())
                drawCircle(color.fondo, 7.dp.toPx(), donde); drawCircle(linea, 5.dp.toPx(), donde)
            }
        },
    )
}

@Composable
private fun RowScope.Clave(texto: String, tono: Color, trazos: Boolean) = Row(Modifier.weight(1f, false), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    Box(Modifier.size(18.dp, 10.dp).drawBehind { drawLine(tono, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(), pathEffect = if (trazos) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null) }); Suave(texto)
}

/** Los cuatro en una línea; con la letra grande no caben y se reparten en varias. */
@Composable
internal fun Plazos(elegido: Plazo, alElegir: (Plazo) -> Unit) {
    val color = LocalPaleta.current
    if (letraGrande()) return Opciones(Plazo.entries.map { it to it.nombre }, elegido, alElegir)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        for (p in Plazo.entries) { val si = p == elegido
            Box(Modifier.weight(1f).tocable(rol = Role.RadioButton) { alElegir(p) }.semantics { selected = si }.clip(CONTROL).background(if (si) color.marcador else color.superficie).heightIn(min = 48.dp).padding(horizontal = 2.dp), Alignment.Center) {
                Texto(p.nombre, tamano = 14.sp, color = if (si) color.sobreMarcador else color.texto, peso = 600, lineas = 1)
            }
        }
    }
}
