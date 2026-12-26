package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.ui.hito
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputScope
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
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.patrimonio.AlMes
import com.suscripciones.calendario.patrimonio.DeDonde
import com.suscripciones.calendario.patrimonio.Futuro
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.RENTABILIDAD_MAXIMA
import com.suscripciones.calendario.patrimonio.Resumen
import com.suscripciones.calendario.patrimonio.aporteDe
import com.suscripciones.calendario.patrimonio.leerRentabilidad
import com.suscripciones.calendario.patrimonio.proyectar
import com.suscripciones.calendario.patrimonio.resumenDe
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.CampoTexto
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.estiloDe
import java.math.BigDecimal
import java.time.LocalDate
import kotlin.math.roundToInt

private const val OTRA = -1
private val PLAZOS = listOf(5, 10, 20, 30)
private val RENTABILIDADES = listOf(0, 3, 5, 7)

private fun dentroDe(anos: Int) = "dentro de $anos ${if (anos == 1) "año" else "años"}"
/** El año de la gráfica que queda bajo el dedo: `parte`, de 0 a 1 a lo ancho. */
internal fun anoBajo(parte: Float, ultimo: Int): Int = (parte.coerceIn(0f, 1f) * ultimo).roundToInt()
internal fun momentoDe(ano: Int, hoy: LocalDate): String = if (ano == 0) "Hoy" else "D${dentroDe(ano).drop(1)}, en ${hoy.year + ano}"
private fun alMesEscrito(centimos: Long) = if (centimos == 0L) "" else if (centimos % 100 == 0L) "${centimos / 100}" else "${BigDecimal.valueOf(centimos, 2)}".replace('.', ',')

/** De dónde ha salido la cantidad que viene puesta. */
private fun origenDe(a: AlMes) = when (a.de) {
    DeDonde.PLAN -> "Viene de tus aportaciones de cada mes."
    DeDonde.MEDIA -> "Es lo que has invertido de media en ${if (a.meses == 12) "el último año" else "los últimos ${a.meses} meses"}."
    DeDonde.NADA -> "Escribe cuánto piensas meter cada mes."
}

@Composable internal fun AccesoProyeccion(r: Resumen, m: Mesa) {
    if (r.valor + m.patrimonio.enBancos > 0) Ir("sube", "Cómo puede crecer", "Cuánto podrías tener dentro de unos años") { m.abrir(HojaPatrimonio.Proyeccion) }
}

@Composable internal fun HojaProyeccion(m: Mesa) {
    val r = remember(m.patrimonio, m.mercado, m.cambios, m.hoy) { resumenDe(m.patrimonio, m.mercado, m.cambios, m.hoy) }
    val aporte = remember(m.patrimonio, m.hoy) { aporteDe(m.patrimonio, m.hoy) }
    var plazo by rememberSaveable { mutableIntStateOf(10) }
    var elegida by rememberSaveable { mutableIntStateOf(5) }
    var otra by rememberSaveable { mutableStateOf("") }
    // con los importes tapados no se enseña lo que se propone: si no se escribe nada, se cuenta con ello
    var escrito by rememberSaveable { mutableStateOf(if (m.tapado) "" else alMesEscrito(aporte.alMes)) }

    val alAno = if (elegida == OTRA) leerRentabilidad(otra) else elegida.toDouble()
    val leido = leerImporte(escrito)
    val alMes = leido ?: if (escrito.isBlank() && m.tapado) aporte.alMes else 0L
    val anos = remember(m.patrimonio, r, alMes, alAno, plazo) { alAno?.let { proyectar(r.valor, m.patrimonio.cuentas, alMes, it, plazo) } }
    val fin = anos?.last()

    Column(Modifier.fillMaxWidth().hito("proyeccion").semantics(mergeDescendants = true) { }, Arrangement.spacedBy(6.dp)) {
        Suave(if (alAno == null) "Escribe cuánto crees que ganarán al año para verlo." else "Si tus inversiones ganaran un ${porCiento(alAno)} cada año, ${dentroDe(plazo)} podrías tener", tamano = 15.sp)
        BasicText(
            fin?.let { euros(it.total, m.tapado) } ?: "—", Modifier.fillMaxWidth(), estiloDe(48.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.1f, juntar = -.03f),
            maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased((16 / LocalDensity.current.fontScale.coerceAtLeast(1f)).sp, 48.sp, 1.sp),
        )
        Suave("Es un supuesto, no una promesa: pueden ganar menos, o perder.", tamano = 14.sp)
    }

    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        Titulo("Dentro de")
        Opciones(PLAZOS.map { it to "$it años" }, plazo) { plazo = it }
    }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        Titulo("Ganando al año")
        Opciones(RENTABILIDADES.map { it to "$it\u00a0%" } + (OTRA to "Otro"), elegida) { elegida = it }
        if (elegida == OTRA) {
            CampoTexto("Al año, en %", otra, ejemplo = "4,5", teclado = DECIMAL, maximo = 6) { otra = it }
            if (otra.isNotBlank() && alAno == null) Fallo("Pon un número de 0 a $RENTABILIDAD_MAXIMA, por ejemplo 4,5")
        }
    }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        CampoTexto("Metes cada mes, en €", escrito, ejemplo = if (m.tapado && aporte.alMes > 0) euros(aporte.alMes, true) else "0", teclado = DECIMAL, maximo = 12) { escrito = it }
        if (escrito.isNotBlank() && leido == null && escrito.any { it != '0' && it != ',' && it != '.' }) Fallo("Escribe la cantidad, por ejemplo 150")
        // si se cambia la cantidad, ya no viene de donde decía
        if (aporte.de == DeDonde.NADA || alMes == aporte.alMes) Suave(origenDe(aporte), tamano = 14.sp)
    }

    if (anos != null && fin != null) {
        Curva(anos, m.hoy, m.tapado)
        val hoy = anos.first()
        Column(Modifier.fillMaxWidth()) {
            Dato("Tienes hoy", euros(hoy.total, m.tapado))
            Dato("Meterías tú", euros(fin.puesto - hoy.puesto, m.tapado), "${euros(alMes, m.tapado)} al mes durante $plazo años")
            Dato("Crecería solo", euros(fin.crecido, m.tapado))
            Dato("En total", euros(fin.total, m.tapado))
        }
    }
    Suave(
        "Se supone que ganan lo mismo todos los años, y eso no pasa: unos serán mejores y otros peores. Lo que tienes en bancos no se invierte; solo suma su interés, si lo tiene. " +
            "No cuenta impuestos ni la subida de los precios, así que con ese dinero se comprará menos que hoy." +
            (if (m.patrimonio.deudas.isEmpty()) "" else " Tampoco resta lo que debes: no se sabe a qué ritmo lo pagarás.") +
            if (r.sinPrecio.isNotEmpty()) " No cuenta ${inversiones(r.sinPrecio.size)} sin precio." else "",
    )
}

private fun porCiento(n: Double) = "${escrita(BigDecimal.valueOf(n))}\u00a0%"

/** Año a año: lo que habría y, a trazos, lo que se habría puesto. Empieza en cero, para que se vea cuánto es cada cosa. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Curva(anos: List<Futuro>, hoy: LocalDate, tapado: Boolean) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
    val color = LocalPaleta.current; val fin = anos.last()
    // el año que se está mirando con el dedo; sin él, se dice el último
    var elegido by remember(anos) { mutableStateOf<Int?>(null) }; val visto = elegido?.let(anos::getOrNull) ?: fin
    val leida = "Gráfica de cómo crecería ${dentroDe(fin.anos)}" + if (tapado) "" else ": de ${euros(anos.first().total)} hoy a ${euros(fin.total)}, de los que habrías puesto ${euros(fin.puesto)}"
    // va encima de la gráfica, para que el dedo no lo tape
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
        Suave(momentoDe(visto.anos, hoy), tamano = 14.sp)
        Texto("Tendrías ${euros(visto.total, tapado)}", tamano = 18.sp, peso = 700, cifras = true, alto = 1.3f)
        Texto("Habrías puesto ${euros(visto.puesto, tapado)}", tamano = 15.sp, peso = 600, cifras = true)
    }
    Box(Modifier.fillMaxWidth().height(180.dp).semantics {
        // para quien no ve la gráfica es un control que se sube y se baja, y dice cada año
        contentDescription = leida
        stateDescription = momentoDe(visto.anos, hoy) + if (tapado) "" else ": tendrías ${euros(visto.total)}, habrías puesto ${euros(visto.puesto)}"
        progressBarRangeInfo = ProgressBarRangeInfo(visto.anos.toFloat(), 0f..fin.anos.toFloat())
        setProgress { a ->
            val i = a.roundToInt(); val ahora = elegido ?: fin.anos
            // con pocos años, el paso del lector es menor que uno: que avance al menos uno
            elegido = (if (i != ahora) i else if (a > ahora) i + 1 else if (a < ahora) i - 1 else i).coerceIn(0, anos.lastIndex); true
        }
    }.pointerInput(anos) {
        // deslizando, como en las otras gráficas
        detectHorizontalDragGestures({ elegido = anoEn(it.x, anos.lastIndex) }, { elegido = null }, { elegido = null }) { toque, _ -> toque.consume(); elegido = anoEn(toque.position.x, anos.lastIndex) }
    }.pointerInput(anos) {
        // dejando el dedo (o el botón del ratón) quieto; a partir de ahí la pantalla no se desplaza hasta soltar
        detectDragGesturesAfterLongPress({ elegido = anoEn(it.x, anos.lastIndex) }, { elegido = null }, { elegido = null }) { toque, _ -> toque.consume(); elegido = anoEn(toque.position.x, anos.lastIndex) }
    }.drawBehind {
        val tope = maxOf(fin.total, fin.puesto, 1L).toDouble(); val lado = LADO.toPx()
        fun punto(i: Int, centimos: Long) = Offset(lado + (size.width - 2 * lado) * i / anos.lastIndex, (size.height - lado) - (size.height - 2 * lado) * (centimos / tope).toFloat())
        fun linea(que: (Futuro) -> Long) = Path().apply { anos.forEachIndexed { i, a -> punto(i, que(a)).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        val total = linea { it.total }
        drawPath(Path().apply { addPath(total); lineTo(size.width - lado, size.height); lineTo(lado, size.height); close() }, color.texto.copy(alpha = .08f))
        drawPath(linea { it.puesto }, color.textoSuave, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))))
        drawPath(total, color.texto, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(color.linea, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        val i = elegido?.takeIf { it in anos.indices } ?: return@drawBehind
        val arriba = punto(i, anos[i].total); val abajo = punto(i, anos[i].puesto)
        drawLine(color.borde, Offset(arriba.x, 0f), Offset(arriba.x, size.height), 1.5.dp.toPx())
        drawCircle(color.fondo, 6.dp.toPx(), abajo); drawCircle(color.textoSuave, 4.dp.toPx(), abajo)
        drawCircle(color.fondo, 7.dp.toPx(), arriba); drawCircle(color.texto, 5.dp.toPx(), arriba)
    })
    Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.SpaceBetween) { Suave("Hoy"); Suave("En ${fin.anos} años") }
    FlowRow(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.spacedBy(16.dp)) { Leyenda("Lo que tendrías", color.texto, false); Leyenda("Lo que habrías puesto", color.textoSuave, true) }
    Suave("Mantén pulsada la gráfica y muévete por ella para ver cada año.", tamano = 14.sp)
}

/** Lo que se deja a cada lado, para que el punto del extremo no se corte. */
private val LADO = 6.dp
private fun PointerInputScope.anoEn(x: Float, ultimo: Int): Int = LADO.toPx().let { lado -> anoBajo((x - lado) / (size.width - 2 * lado), ultimo) }

@Composable
private fun Leyenda(texto: String, tono: Color, trazos: Boolean) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(18.dp, 10.dp).drawBehind { drawLine(tono, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(), pathEffect = if (trazos) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null) })
    Suave(texto)
}
