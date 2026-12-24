package com.suscripciones.calendario.calendario

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Tanda
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.diaFila
import com.suscripciones.calendario.cobros.diaYMes
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.tandasDelMes
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.Ficha
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Paleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.ritmo
import com.suscripciones.calendario.ui.salida
import com.suscripciones.calendario.ui.tocable
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private val ALTO = 392.dp
private val ESQUINA = 20.dp
/** Borde transparente de la foto: sin él, el filo de la hoja saldría dentado. */
private val MARGEN = 2.dp
private val FORMA = RoundedCornerShape(bottomStart = ESQUINA, bottomEnd = ESQUINA)

/** El mes, en una hoja que se pasa, y debajo sus cobros. */
@Composable
fun Calendario(cobrosDe: (YearMonth) -> List<Cobro>, hoy: LocalDate, modifier: Modifier = Modifier, alAbrir: (Cobro) -> Unit = {}) {
    val color = LocalPaleta.current
    val capa = rememberGraphicsLayer(); val scope = rememberCoroutineScope()
    val bloc = remember { Bloc(YearMonth.from(hoy), scope, capa) }
    val mes = bloc.mes; val cobros = remember(cobrosDe, mes) { cobrosDe(mes) }; val tramo = bloc.elegidos
    LaunchedEffect(mes, tramo, bloc.moviendo, color, cobros) {
        bloc.olvidarFoto()
        if (!bloc.moviendo) { delay(120); bloc.retratar() }
    }
    val tandas = remember(cobros, tramo, hoy) {
        if (tramo == null) tandasDelMes(cobros, mes, hoy) else cobros.filter { it.dia in tramo }.let { l ->
            val dias = if (tramo.desde == tramo.hasta) diaYMes(tramo.desde) else "${diaCorto(tramo.desde)} al ${diaCorto(tramo.hasta)}"
            listOf(Tanda(if (l.isEmpty()) dias else "$dias: ${dinero(l.sumOf { it.centimos })}", l))
        }
    }

    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(20.dp)) {
        // por encima del resto: la hoja vuela sobre el próximo cobro
        BoxWithConstraints(Modifier.zIndex(1f).padding(horizontal = 4.dp).fillMaxWidth().height(ALTO)) {
            val ancho = maxWidth
            val lugar = Modifier.fillMaxWidth().height(ALTO)
            Box(
                lugar.drawWithContent {
                    val m = MARGEN.roundToPx()
                    capa.record(IntSize(size.width.roundToInt() + 2 * m, size.height.roundToInt() + 2 * m)) { translate(m.toFloat(), m.toFloat()) { this@drawWithContent.drawContent() } }
                    translate(-m.toFloat(), -m.toFloat()) { drawLayer(capa) }
                }.clip(FORMA).background(color.fondo),
            ) {
                Pagina(
                    mes, cobros, hoy, tramo,
                    { d ->
                        val suyos = cobros.filter { it.dia == d }
                        if (bloc.moviendo) Unit
                        else if (suyos.size == 1) alAbrir(suyos[0])
                        else bloc.elegidos = if (bloc.elegidos == Tramito(d, d)) null else Tramito(d, d)
                    },
                    { a, b -> if (!bloc.moviendo) bloc.elegidos = Tramito(minOf(a, b), maxOf(a, b)) }, bloc::pasar,
                )
            }
            bloc.tapa?.let { t -> Canvas(lugar) { val m = MARGEN.roundToPx().toFloat(); drawImage(t, Offset(-m, -m)) } }
            bloc.hoja?.let { HojaDoblada(it, bloc, ancho, color, lugar) }
        }
        Clave(cobros)
        Tandas(tandas, hoy, mes to tramo, tramo != null, { bloc.elegidos = null }, alAbrir)
    }
}

/** Qué quiere decir cada aspecto de un día. Solo los que salen en el mes. */
@Composable
private fun Clave(cobros: List<Cobro>) {
    val color = LocalPaleta.current; val hay = cobros.map { it.estado }.toSet(); val forma = RoundedCornerShape(4.dp)
    if (hay.isEmpty()) return
    // cada día ya dice su estado al lector de pantalla
    FlowRow(Modifier.padding(horizontal = 12.dp).clearAndSetSemantics { }, Arrangement.spacedBy(18.dp), Arrangement.spacedBy(4.dp)) {
        for ((estado, nombre) in listOf(Estado.PENDIENTE to "Por pagar", Estado.PAGADO to "Pagado", Estado.FALLIDO to "Falló", Estado.CADUCA to "Caduca")) if (estado in hay) Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(14.dp).clip(forma).background(rellenoDe(estado, color.texto, color)).then(bordeDe(estado, color)?.let { Modifier.border(2.dp, it, forma) } ?: Modifier))
            Suave(nombre, tamano = 14.sp)
        }
    }
}

private fun Color.tono() = Tono(red, green, blue)

/** La hoja que se está pasando: su foto sobre franjas curvadas, el reverso encima y la sombra que deja en la de abajo. */
@Composable
private fun HojaDoblada(foto: ImageBitmap, bloc: Bloc, ancho: Dp, color: Paleta, modifier: Modifier) {
    val densidad = LocalDensity.current.density
    val margen = with(LocalDensity.current) { MARGEN.roundToPx() } / densidad
    val papel = remember(ancho) { Hoja(ancho.value, ALTO.value) }
    val luces = remember(color) { Luces(color.fondo.tono(), color.reverso.tono(), color.sombra.tono(), color.fuerzaSombra, color.fuerzaBrillo) }
    // de los puntos de la hoja, en dp desde su centro, a los de la foto
    val encaje = remember(foto) { Matrix().apply { setTranslate(-foto.width / 2f, -foto.height / 2f); postScale(1 / densidad, 1 / densidad) } }
    fun pincel(imagen: Bitmap) = Paint(Paint.FILTER_BITMAP_FLAG).apply { shader = BitmapShader(imagen, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(encaje) } }
    val delante = remember(foto) { pincel(foto.asAndroidBitmap()) }
    // blanco: el color del reverso, ya con su luz, lo ponen las franjas
    val detras = remember(foto.width, foto.height) {
        Bitmap.createBitmap(foto.width, foto.height, Bitmap.Config.ARGB_8888).also { b ->
            val m = margen * densidad; val r = ESQUINA.value * densidad
            val forma = android.graphics.Path().apply { addRoundRect(m, m, b.width - m, b.height - m, floatArrayOf(0f, 0f, 0f, 0f, r, r, r, r), android.graphics.Path.Direction.CW) }
            android.graphics.Canvas(b).drawPath(forma, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = android.graphics.Color.WHITE }); b.prepareToDraw()
        }.let(::pincel)
    }
    Canvas(modifier) {
        val p = bloc.p; val inclinacion = bloc.inclinacion; val suelta = bloc.suelta
        val opaca = 1 - ((suelta - .35f) / .6f).coerceIn(0f, 1f)
        val oscuro = .34f * min(1f, p / 70) * (1 - suelta)
        if (oscuro > .002f) {
            val y = center.y + (papel.bajo(inclinacion) - p) * density; val r = radio(p) * density; val desde = y - r; val hasta = y + r * 3.2f
            fun tinte(a: Float) = color.sombra.copy(min(.92f, a * color.fuerzaSombra))
            val r0 = CornerRadius(ESQUINA.toPx())
            clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size), bottomLeft = r0, bottomRight = r0)) }) {
                rotateRad(inclinacion, center) {
                    drawRect(Brush.verticalGradient(0f to tinte(0f), r / (r * 4.2f) to tinte(oscuro), 2 / 4.2f to tinte(oscuro * .35f), 1f to tinte(0f), startY = desde, endY = hasta), Offset(-size.width, desde), Size(size.width * 3, hasta - desde))
                }
            }
        }
        if (opaca <= 0f) return@Canvas
        papel.curvar(p, inclinacion, suelta, luces)
        translate(center.x, center.y) {
            scale(density, Offset.Zero) {
                drawIntoCanvas { lienzo ->
                    val n = lienzo.nativeCanvas
                    val antes = if (opaca < 1) n.saveLayerAlpha(-papel.ancho, -papel.alto * 2, papel.ancho, papel.alto, (opaca * 255).roundToInt()) else n.save()
                    for ((cinta, pincel) in listOf(papel.anverso to delante, papel.reverso to detras))
                        n.drawVertices(android.graphics.Canvas.VertexMode.TRIANGLE_STRIP, cinta.puntos.size, cinta.puntos, 0, cinta.origen, 0, cinta.colores, 0, null, 0, 0, pincel)
                    n.restoreToCount(antes)
                }
            }
        }
    }
}

@Composable
private fun Tandas(tandas: List<Tanda>, hoy: LocalDate, llave: Any, filtrada: Boolean, onMes: () -> Unit, alAbrir: (Cobro) -> Unit) = key(llave) {
    val color = LocalPaleta.current
    val llega = remember { Animatable(0f) }
    LaunchedEffect(Unit) { llega.animateTo(1f, tween(220, easing = ritmo(.23f, 1f, .32f, 1f))) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).graphicsLayer { alpha = llega.value }, Arrangement.spacedBy(24.dp)) {
        if (tandas.isEmpty()) Suave("Este mes no hay cobros.", tamano = 16.sp)
        for (t in tandas) Column {
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Titulo(t.titulo, Modifier.weight(1f)); if (filtrada) Boton("Ver el mes", alTocar = onMes)
            }
            if (t.cobros.isEmpty()) Suave("No hay cobros.", tamano = 16.sp)
            for (c in t.cobros) key(c.clave) { val salida = salida(); Row(Modifier.fillMaxWidth().then(salida.toque).tocable("Ver ${c.sub.nombre}") { alAbrir(c) }.heightIn(min = 64.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Ficha(c.sub, 44.dp, salida)
                Column(Modifier.weight(1f)) {
                    Texto(c.sub.nombre, peso = 600, lineas = 1, alto = 1.3f)
                    val cuando = when (c.dia) { hoy -> "Hoy"; hoy.plusDays(1) -> "Mañana"; else -> diaFila(c.dia).replaceFirstChar(Char::uppercase) }
                    Texto(if (c.estado == Estado.FALLIDO) "$cuando, falló" else cuando, tamano = 14.sp, color = if (c.estado == Estado.FALLIDO) color.mal else color.textoSuave)
                }
                Texto(if (c.estado != Estado.CADUCA) dinero(c.centimos) else if (c.dia > hoy) "Caduca" else if (c.dia == hoy) "Caduca hoy" else "Caducó", peso = 600, cifras = true)
            } }
        }
    }
}
