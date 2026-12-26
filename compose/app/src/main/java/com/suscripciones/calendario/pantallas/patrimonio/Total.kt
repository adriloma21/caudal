package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.patrimonio.Cuenta
import com.suscripciones.calendario.patrimonio.Dia
import com.suscripciones.calendario.patrimonio.DiaTotal
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Plazo
import com.suscripciones.calendario.patrimonio.completoDesde
import com.suscripciones.calendario.patrimonio.primerSaldo
import com.suscripciones.calendario.patrimonio.primerDia
import com.suscripciones.calendario.patrimonio.totalEnElTiempo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import kotlin.math.roundToInt

/**
 * Cómo ha ido todo el patrimonio, con los bancos y restando lo que se debe. Sin unos ni otras no sale: la gráfica de las inversiones ya es el total.
 * `conSoloInversiones`: al lado está el botón para ver solo las inversiones.
 */
@Composable
internal fun TotalEnElTiempo(m: Mesa, plazo: Plazo, conSoloInversiones: Boolean, alPlazo: (Plazo) -> Unit) {
    val cuentas = m.patrimonio.cuentas; val deudas = m.patrimonio.deudas
    if (cuentas.isEmpty() && deudas.isEmpty()) return
    val dias = remember(m.patrimonio, m.mercado, m.cambios, m.hoy, plazo) { totalEnElTiempo(m.patrimonio, m.mercado, m.cambios, m.hoy, plazo) }
    // si de un banco o una deuda se sabe desde más tarde que de otro, la gráfica empieza con él y se dice por qué
    val completo = completoDesde(cuentas, deudas)!!
    val empiezan = cuentas.map { Triple(it.primerSaldo, bancoDe(it.banco)?.nombre ?: it.nombre ?: "tu último banco", false) } + deudas.map { Triple(it.primerDia, "«${nombreDe(it)}»", true) }
    val ultimo = empiezan.maxBy { it.first }
    val tarde = ultimo.second.takeIf { empiezan.any { it.first < completo } }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        if (dias.size < 2) Suave(
            (if (tarde != null) "Hoy has apuntado $tarde. Tu total se dibuja desde que se sabe ${if (deudas.isEmpty()) "el saldo de todos tus bancos" else "lo de todos tus bancos y deudas"}, así que vuelve a empezar: mañana verás cómo cambia."
            else if (deudas.isEmpty()) "Tu total, con los bancos, empieza hoy: de antes no se sabe cuánto tenías en ellos. Mañana verás aquí cómo cambia."
            else "Tu total, restando lo que debes, empieza hoy: de antes no se sabe cuánto debías${if (cuentas.isEmpty()) "" else " ni cuánto tenías en los bancos"}. Mañana verás aquí cómo cambia.") +
                if (conSoloInversiones) " Cómo han ido tus inversiones está en «Solo inversiones»." else "",
            tamano = 14.sp,
        )
        else {
            Total(dias, m.tapado, deudas.isNotEmpty())
            // solo cuando el plazo elegido llegaría más atrás
            if (tarde != null && dias.first().dia == completo) Suave("Empieza cuando apuntaste $tarde: antes no se sabía ${if (ultimo.third) "cuánto debías" else "cuánto había en todos tus bancos"}.", tamano = 13.sp)
            Plazos(plazo, alPlazo)
        }
    }
}

@Composable
private fun Total(dias: List<DiaTotal>, tapado: Boolean, conDeudas: Boolean) {
    var elegido by remember(dias) { mutableStateOf<Int?>(null) }
    val d = elegido?.let(dias::getOrNull)
    val rango = "Entre ${euros(dias.minOf { it.total })} y ${euros(dias.maxOf { it.total })}"
    // las cifras, las fechas y la línea son de los mismos días
    Column {
        Variacion(dias.last().total - dias.first().total, null, tapado, cuando = "desde el ${diaCorto(dias.first().dia)} ${dias.first().dia.year}", tamano = 18.sp, peso = 700)
        Suave("Cuenta lo ahorrado y lo que suben o bajan tus inversiones" + if (conDeudas) ", menos lo que debes" else "", tamano = 13.sp)
    }
    // ocupa siempre lo mismo, para que la gráfica no se mueva bajo el dedo
    Column(Modifier.fillMaxWidth().heightIn(min = with(LocalDensity.current) { 62.sp.toDp() }).clearAndSetSemantics { }) {
        if (d == null) {
            Suave("Del ${diaCorto(dias.first().dia)} ${dias.first().dia.year} al ${diaCorto(dias.last().dia)} ${dias.last().dia.year}", tamano = 14.sp)
            Texto(if (tapado) "Desliza el dedo para ver cada día" else rango, tamano = 15.sp, peso = 600, cifras = true)
        } else {
            Suave(fechaCompleta(d.dia), tamano = 14.sp)
            Texto(euros(d.total, tapado), tamano = 17.sp, peso = 700, cifras = true, alto = 1.3f)
            Suave(parteDe(d, tapado), cifras = true)
        }
    }
    Lienzo(dias, elegido, "Tu total en el tiempo" + if (tapado) "" else ". $rango", { x -> fechaCompleta(x.dia) + ": " + (if (tapado) "" else "${euros(x.total)}. ") + parteDe(x, tapado) }) { elegido = it }
}

private fun parteDe(d: DiaTotal, tapado: Boolean): String =
    if (d.deudas == 0L) "${euros(d.invertido, tapado)} invertidos y ${euros(d.bancos, tapado)} en bancos"
    else "${euros(d.invertido, tapado)} invertidos, ${euros(d.bancos, tapado)} en bancos y ${euros(d.deudas, tapado)} de deuda"

@Composable
private fun Lienzo(dias: List<DiaTotal>, elegido: Int?, nombre: String, leer: (DiaTotal) -> String, alElegir: (Int?) -> Unit) {
    val color = LocalPaleta.current
    val puntos = remember(dias) { dias.map { Dia(it.dia, it.total, it.total) } }; val escala = remember(puntos) { escalaDe(puntos) }
    val cual by rememberUpdatedState(elegido); val elegir by rememberUpdatedState(alElegir)
    Box(
        Modifier.fillMaxWidth().height(130.dp).semantics {
            contentDescription = nombre; stateDescription = leer(dias[elegido ?: dias.lastIndex])
            progressBarRangeInfo = ProgressBarRangeInfo((elegido ?: dias.lastIndex).toFloat(), 0f..dias.lastIndex.toFloat())
            setProgress { a ->
                val ahora = cual ?: dias.lastIndex; val i = a.roundToInt()
                elegir((if (i != ahora) i else if (a > ahora) i + 1 else if (a < ahora) i - 1 else i).coerceIn(0, dias.lastIndex)); true
            }
        }.pointerInput(puntos) {
            val lado = 6.dp.toPx(); fun ir(x: Float) = elegir(masCerca(puntos, ((x - lado) / (size.width - 2 * lado)).coerceIn(0f, 1f)))
            detectHorizontalDragGestures({ ir(it.x) }, { elegir(null) }, { elegir(null) }) { toque, _ -> toque.consume(); ir(toque.position.x) }
        }.drawWithCache {
            val lado = 6.dp.toPx(); val ancho = size.width - 2 * lado
            fun x(i: Int) = lado + lugarDe(puntos[i].dia, puntos) * ancho
            fun y(i: Int) = escala.y(puntos[i].valor) * size.height
            val linea = Path().apply { moveTo(x(0), y(0)); for (i in 1..dias.lastIndex) lineTo(x(i), y(i)) }
            val area = Path().apply { addPath(linea); lineTo(x(dias.lastIndex), size.height); lineTo(x(0), size.height); close() }
            val relleno = Brush.verticalGradient(listOf(color.texto.copy(alpha = .2f), color.texto.copy(alpha = 0f)))
            onDrawBehind {
                drawPath(area, relleno)
                drawPath(linea, color.texto, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawCircle(color.texto, 3.dp.toPx(), Offset(x(dias.lastIndex), y(dias.lastIndex)))
                val i = cual?.takeIf { it in dias.indices } ?: return@onDrawBehind; val donde = Offset(x(i), y(i))
                drawLine(color.borde, Offset(donde.x, 0f), Offset(donde.x, size.height), 1.5.dp.toPx())
                drawCircle(color.fondo, 7.dp.toPx(), donde); drawCircle(color.texto, 5.dp.toPx(), donde)
            }
        },
    )
}
