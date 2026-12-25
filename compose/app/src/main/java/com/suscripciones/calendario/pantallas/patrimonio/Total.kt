package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.suscripciones.calendario.patrimonio.primerSaldo
import com.suscripciones.calendario.patrimonio.totalEnElTiempo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import kotlin.math.roundToInt

/** Cómo ha ido todo el patrimonio, bancos incluidos. Sin bancos no sale: la gráfica de las inversiones ya es el total. */
@Composable
internal fun TarjetaTotalEnElTiempo(m: Mesa) {
    val cuentas = m.patrimonio.cuentas
    if (cuentas.isEmpty()) return
    var plazo by rememberSaveable { mutableStateOf(Plazo.ANO) }
    val dias = remember(m.patrimonio, m.mercado, m.cambios, m.hoy, plazo) { totalEnElTiempo(m.patrimonio, m.mercado, m.cambios, m.hoy, plazo) }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        Titulo("Tu total en el tiempo")
        if (dias.size < 2) Suave("Empieza hoy. Cada vez que apuntes el saldo de un banco se guarda, y aquí verás cómo cambia tu total.", tamano = 14.sp)
        else {
            Total(dias, cuentas, m.tapado)
            Opciones(Plazo.entries.map { it to it.nombre }, plazo, { plazo = it })
        }
    }
}

@Composable
private fun Total(dias: List<DiaTotal>, cuentas: List<Cuenta>, tapado: Boolean) {
    var elegido by remember(dias) { mutableStateOf<Int?>(null) }
    val d = elegido?.let(dias::getOrNull); val color = LocalPaleta.current
    // lo que ha cambiado solo se cuenta entre días de los que se sabe todo: si no, apuntar un banco parecería ganarlo
    val completo = dias.firstOrNull { it.faltan == 0 }?.takeIf { it.dia < dias.last().dia }
    val sabidos = dias.filter { it.faltan == 0 }
    // con un banco apuntado hoy solo hay un día del que se sabe todo: de un día no hay «entre»
    val rango = if (sabidos.size < 2) "Hoy, con todos tus bancos: ${euros(dias.last().total)}" else "Entre ${euros(sabidos.minOf { it.total })} y ${euros(sabidos.maxOf { it.total })}"
    if (completo != null) Column {
        Suave("Desde el ${diaCorto(completo.dia)} ${completo.dia.year}", tamano = 14.sp)
        Variacion(dias.last().total - completo.total, null, tapado, tamano = 22.sp, peso = 700)
        Suave("Cuenta lo que has ahorrado o gastado y lo que han subido o bajado tus inversiones", tamano = 13.sp)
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
    val empiezan = cuentas.filter { it.primerSaldo > dias.first().dia }.sortedBy { it.primerSaldo }
    Lienzo(dias, empiezan, elegido, "Tu total en el tiempo" + if (tapado) "" else ". $rango", { x -> fechaCompleta(x.dia) + ": " + (if (tapado) "" else "${euros(x.total)}. ") + parteDe(x, tapado) }) { elegido = it }
    if (empiezan.isNotEmpty()) {
        if (dias.first().faltan > 0) Leyenda(color.texto, color.textoSuave)
        Suave("De ${if (empiezan.size == 1) "este banco" else "estos bancos"} no se sabe nada de antes, así que no se cuenta: " +
            empiezan.joinToString("; ") { "${nombreDe(it)}, desde el ${diaCorto(it.primerSaldo)} ${it.primerSaldo.year}" } +
            if (empiezan.map { it.primerSaldo }.distinct().size == 1) ". La raya vertical marca ese día." else ". Las rayas verticales marcan esos días.")
    }
}

private fun parteDe(d: DiaTotal, tapado: Boolean): String =
    "${euros(d.invertido, tapado)} invertidos y ${euros(d.bancos, tapado)} en bancos" +
        when (d.faltan) { 0 -> ""; 1 -> ". Falta un banco del que aún no se sabía el saldo"; else -> ". Faltan ${d.faltan} bancos de los que aún no se sabía el saldo" }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Leyenda(tono: Color, suave: Color) = FlowRow(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.spacedBy(16.dp)) {
    for ((texto, trazos) in listOf("Con todos tus bancos" to false, "Falta algún banco" to true)) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(18.dp, 10.dp).drawBehind { drawLine(if (trazos) suave else tono, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(), pathEffect = if (trazos) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null) })
        Suave(texto)
    }
}

/** Entera donde se sabe todo y a trazos donde falta algún banco. Donde empieza uno la línea se corta: ese salto no es dinero ganado. */
@Composable
private fun Lienzo(dias: List<DiaTotal>, empiezan: List<Cuenta>, elegido: Int?, nombre: String, leer: (DiaTotal) -> String, alElegir: (Int?) -> Unit) {
    val color = LocalPaleta.current
    val puntos = remember(dias) { dias.map { Dia(it.dia, it.total, it.total) } }; val escala = remember(puntos) { escalaDe(puntos) }
    val cual by rememberUpdatedState(elegido); val elegir by rememberUpdatedState(alElegir)
    Box(
        Modifier.fillMaxWidth().height(160.dp).semantics {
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
            val lado = 6.dp.toPx(); val ancho = size.width - 2 * lado; val trazos = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
            fun x(i: Int) = lado + lugarDe(puntos[i].dia, puntos) * ancho
            fun y(i: Int) = escala.y(puntos[i].valor) * size.height
            val entera = Path(); val aTrazos = Path(); val area = Path()
            var desde = 0
            while (desde < dias.size) {
                var hasta = desde
                while (hasta < dias.lastIndex && dias[hasta + 1].faltan == dias[desde].faltan) hasta++
                val tramo = if (dias[desde].faltan == 0) entera else aTrazos
                tramo.moveTo(x(desde), y(desde)); for (i in desde + 1..hasta) tramo.lineTo(x(i), y(i))
                if (dias[desde].faltan == 0) {
                    area.moveTo(x(desde), size.height); for (i in desde..hasta) area.lineTo(x(i), y(i)); area.lineTo(x(hasta), size.height); area.close()
                }
                desde = hasta + 1
            }
            val relleno = Brush.verticalGradient(listOf(color.texto.copy(alpha = .2f), color.texto.copy(alpha = 0f)))
            val rayas = empiezan.map { lado + lugarDe(it.primerSaldo, puntos) * ancho }
            onDrawBehind {
                drawPath(area, relleno)
                for (r in rayas) drawLine(color.borde, Offset(r, 0f), Offset(r, size.height), 1.dp.toPx(), pathEffect = trazos)
                drawPath(aTrazos, color.textoSuave, style = Stroke(1.5.dp.toPx(), pathEffect = trazos))
                drawPath(entera, color.texto, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                // hoy siempre se ve, aunque sea el único día completo
                drawCircle(color.texto, 3.dp.toPx(), Offset(x(dias.lastIndex), y(dias.lastIndex)))
                val i = cual?.takeIf { it in dias.indices } ?: return@onDrawBehind; val donde = Offset(x(i), y(i))
                drawLine(color.borde, Offset(donde.x, 0f), Offset(donde.x, size.height), 1.5.dp.toPx())
                drawCircle(color.fondo, 7.dp.toPx(), donde); drawCircle(color.texto, 5.dp.toPx(), donde)
            }
        },
    )
}
