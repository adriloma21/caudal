package com.suscripciones.calendario.calendario

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import com.suscripciones.calendario.ui.ritmo
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotateRad
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.suscripciones.calendario.R
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.diaFila
import com.suscripciones.calendario.cobros.diaYMes
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.nombreMes
import com.suscripciones.calendario.ui.CIFRAS
import com.suscripciones.calendario.ui.ESQUINA_ICONO
import com.suscripciones.calendario.ui.Geist
import com.suscripciones.calendario.ui.Inter
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Mosaico
import com.suscripciones.calendario.ui.Paleta
import com.suscripciones.calendario.ui.tocable
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val ALTO = 392.dp
private val LOMO = 18.dp
private val ESQUINA = 20.dp
/** Borde transparente de la foto: sin él, el filo de la hoja saldría dentado. */
private val MARGEN = 2.dp
private val FORMA = RoundedCornerShape(bottomStart = ESQUINA, bottomEnd = ESQUINA)

/** El calendario de cobros de Curve UI: el total del mes, el bloc y la lista. */
@Composable
fun Calendario(cobrosDe: (YearMonth) -> List<Cobro>, hoy: LocalDate, modifier: Modifier = Modifier, alAbrir: (Cobro) -> Unit = {}) {
    val color = LocalPaleta.current
    val capa = rememberGraphicsLayer(); val scope = rememberCoroutineScope()
    val bloc = remember { Bloc(YearMonth.from(hoy), scope, capa) }
    val enHoja = remember(cobrosDe, bloc.visible) { cobrosDe(bloc.visible) }
    LaunchedEffect(bloc.visible, bloc.elegidos, bloc.moviendo, color, enHoja) {
        bloc.olvidarFoto()
        if (!bloc.moviendo) { delay(120); bloc.retratar() }
    }

    val mes = bloc.mes; val cobros = remember(cobrosDe, mes) { cobrosDe(mes) }; val tramo = bloc.elegidos
    val este = YearMonth.from(hoy)
    val abiertos = cobros.any { it.estado == Estado.PENDIENTE || it.estado == Estado.FALLIDO }; val pagados = cobros.any { it.estado == Estado.PAGADO }
    val lista = when {
        tramo != null -> cobros.filter { it.dia in tramo }
        abiertos -> cobros.filter { it.estado != Estado.PAGADO && (it.estado != Estado.CADUCA || it.dia >= hoy) }
        else -> cobros
    }
    val total = lista.sumOf { it.centimos }
    val pie = when {
        tramo != null -> if (tramo.desde == tramo.hasta) diaYMes(tramo.desde) else "${diaCorto(tramo.desde)} al ${diaCorto(tramo.hasta)}"
        !abiertos && pagados -> "Pagado en ${nombreMes(mes)}"
        mes == este -> "Queda por pagar este mes"
        mes < este -> "Sin pagar en ${nombreMes(mes)}"
        else -> "Por pagar en ${nombreMes(mes)}"
    }

    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(24.dp)) {
        Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$pie: ${dinero(total)}"; liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
            Rodillos(total, ::dinero, TextStyle(color.texto, 52.sp, FontWeight(500), fontFamily = Geist, fontFeatureSettings = "tnum", letterSpacing = (-1.56).sp, lineHeight = 1.15.em, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)))
            BasicText(pie, style = TextStyle(color.textoSuave, 14.sp, fontFamily = Inter))
        }

        // por encima del resto: la hoja vuela sobre el total
        BoxWithConstraints(Modifier.zIndex(1f).padding(horizontal = 12.dp).padding(bottom = 16.dp).fillMaxWidth().height(ALTO + LOMO)) {
            val ancho = maxWidth
            Lomo(color)
            val lugar = Modifier.padding(top = LOMO).fillMaxWidth().height(ALTO)
            Box(
                lugar.sombraDelBloc(color.relieve).drawBehind { cantos(color) }
                    .drawWithContent {
                        val m = MARGEN.roundToPx()
                        capa.record(IntSize(size.width.roundToInt() + 2 * m, size.height.roundToInt() + 2 * m)) { translate(m.toFloat(), m.toFloat()) { this@drawWithContent.drawContent() } }
                        translate(-m.toFloat(), -m.toFloat()) { drawLayer(capa) }
                    }
                    .papel(FORMA, color),
            ) {
                Pagina(
                    bloc.visible, enHoja, hoy, bloc.elegidos,
                    { d -> if (!bloc.moviendo) bloc.elegidos = if (bloc.elegidos == Tramito(d, d)) null else Tramito(d, d) },
                    { a, b -> if (!bloc.moviendo) bloc.elegidos = Tramito(minOf(a, b), maxOf(a, b)) }, bloc::pasar,
                )
            }
            bloc.tapa?.let { t -> Canvas(lugar) { val m = MARGEN.roundToPx().toFloat(); drawImage(t, Offset(-m, -m)) } }
            Esquina(bloc, color, Modifier.align(Alignment.BottomEnd))
            bloc.hoja?.let { HojaDoblada(it, bloc, ancho, color, lugar) }
        }

        Lista(lista, hoy, if (tramo != null) { if (tramo.desde == tramo.hasta) "Ese día" else "Esos días" } else if (abiertos) "Por pagar" else if (pagados) "Pagado" else "Este mes", mes to tramo, tramo != null, { bloc.elegidos = null }, alAbrir)
    }
}

@Composable
private fun Modifier.papel(forma: RoundedCornerShape, color: Paleta): Modifier {
    val fibra = ImageBitmap.imageResource(R.drawable.fibre)
    val lado = with(LocalDensity.current) { 220.dp.toPx() }
    val trama = remember(fibra, lado) { ShaderBrush(ImageShader(fibra, TileMode.Repeated, TileMode.Repeated).apply { setLocalMatrix(android.graphics.Matrix().apply { setScale(lado / fibra.width, lado / fibra.height) }) }) }
    return clip(forma).background(color.papel).background(trama)
}

/** La tira pegada de arriba y los agujeros por los que se arranca la hoja. */
@Composable
private fun Lomo(color: Paleta) = Box(
    Modifier.zIndex(.5f).fillMaxWidth().height(LOMO)
        .drawBehind { val r = CornerRadius(LOMO.toPx()); drawPath(Path().apply { addRoundRect(RoundRect(Rect(Offset(0f, -1.dp.toPx()), size), topLeft = r, topRight = r)) }, color.canto) }
        .drawWithContent {
            drawContent()
            val paso = 7.dp.toPx(); val centro = size.width / 2; val n = ((centro - 16.dp.toPx()) / paso).toInt()
            for (i in -n..n) drawCircle(color.agujero, 1.3.dp.toPx(), Offset(centro + i * paso, size.height))
        }
        .papel(RoundedCornerShape(topStart = LOMO, topEnd = LOMO), color),
)

/** La sombra sobre la mesa. Es una imagen pequeña hecha una vez: la de Compose se corta en recto cuando es tan difusa. */
private fun Modifier.sombraDelBloc(tinta: Color) = drawWithCache {
    val e = density / 4; val aire = 70f // cuatro veces más pequeña: es tan suave que no se nota
    val w = size.width / density; val h = size.height / density
    val imagen = Bitmap.createBitmap(((w + 2 * aire) * e).roundToInt(), ((h + 2 * aire) * e).roundToInt(), Bitmap.Config.ARGB_8888)
    android.graphics.Canvas(imagen).apply {
        scale(e, e); translate(aire, aire)
        for ((baja, difusa, mengua, a) in listOf(listOf(34f, 44f, 26f, .3f), listOf(14f, 18f, 8f, .18f))) {
            // en CSS la desviación es la mitad del desenfoque; aquí, 0,577 por el radio
            val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tinta.copy(a).toArgb(); maskFilter = BlurMaskFilter(difusa / 2 / .577f * e, BlurMaskFilter.Blur.NORMAL) }
            drawRoundRect(mengua, mengua + baja, w - mengua, h - mengua + baja, 8f, 8f, pincel)
        }
    }
    val foto = imagen.asImageBitmap()
    onDrawBehind { drawImage(foto, dstOffset = IntOffset((-aire * density).roundToInt(), (-aire * density).roundToInt()), dstSize = IntSize((size.width + 2 * aire * density).roundToInt(), (size.height + 2 * aire * density).roundToInt())) }
}

/** Los bordes de las hojas que quedan debajo. */
private fun DrawScope.cantos(color: Paleta) {
    fun capa(baja: Float, crece: Float, tinta: Color) {
        val e = crece.dp.toPx(); val b = baja.dp.toPx(); val r = CornerRadius(ESQUINA.toPx() + e)
        drawPath(Path().apply { addRoundRect(RoundRect(Rect(-e, -e + b, size.width + e, size.height + e + b), bottomLeft = r, bottomRight = r)) }, tinta)
    }
    capa(7f, -2f, color.canto); capa(6f, -2f, color.papel); capa(4f, -1f, color.canto); capa(3f, -1f, color.papel); capa(1f, 0f, color.canto); capa(0f, 1f, color.canto)
}

private val DOBLEZ = GenericShape { t, _ -> moveTo(0f, 0f); lineTo(t.width, 0f); lineTo(0f, t.height); close() }

/** La esquina ya está un poco levantada, para que apetezca tirar de ella. */
@Composable
private fun Esquina(bloc: Bloc, color: Paleta, modifier: Modifier) {
    Box(modifier.size(48.dp).clearAndSetSemantics { }.pointerInput(bloc) {
        awaitEachGesture {
            val abajo = awaitFirstDown(); abajo.consume(); bloc.agarrar()
            var movida = false
            while (true) {
                val c = awaitPointerEvent().changes.firstOrNull { it.id == abajo.id }
                if (c == null) { if (movida) bloc.soltar(); break }
                val d = c.position - abajo.position
                if (!c.pressed) { if (movida) bloc.soltar() else bloc.pasar(1); break }
                c.consume()
                if (!movida && d.getDistance() >= 4.dp.toPx()) { movida = true; bloc.empezar() }
                if (movida) bloc.arrastrar(d.x / density, d.y / density)
            }
        }
    }, Alignment.BottomEnd) {
        if (bloc.moviendo) return@Box
        val oscurecido = { a: Float -> color.relieve.copy(a).compositeSobre(color.reverso) }
        Box(Modifier.size(20.dp).clip(RoundedCornerShape(bottomEnd = ESQUINA)).background(diagonal(.5f to Color.Transparent, .51f to color.relieve.copy(.16f).compositeSobre(color.canto), .82f to color.canto)))
        Box(Modifier.size(20.dp).dropShadow(DOBLEZ, Shadow(1.5.dp, color.relieve.copy(.28f), 0.dp, DpOffset((-1).dp, (-1).dp))).clip(RoundedCornerShape(topStart = 5.dp)).clip(DOBLEZ)
            .background(diagonal(.12f to color.reverso, .42f to oscurecido(.14f), .5f to oscurecido(.26f))))
    }
}
private fun Color.compositeSobre(fondo: Color) = androidx.compose.ui.graphics.lerp(fondo, copy(1f), alpha)
private fun diagonal(vararg paradas: Pair<Float, Color>) = Brush.linearGradient(*paradas, start = Offset.Zero, end = Offset.Infinite)

private fun Color.tono() = Tono(red, green, blue)

/** La hoja que se está pasando: su foto sobre franjas curvadas, el reverso encima y la sombra que deja en la de abajo. */
@Composable
private fun HojaDoblada(foto: ImageBitmap, bloc: Bloc, ancho: Dp, color: Paleta, modifier: Modifier) {
    val densidad = LocalDensity.current.density
    val margen = with(LocalDensity.current) { MARGEN.roundToPx() } / densidad
    val papel = remember(ancho) { Hoja(ancho.value, ALTO.value) }
    val luces = remember(color) { Luces(color.papel.tono(), color.reverso.tono(), color.sombra.tono(), color.fuerzaSombra, color.fuerzaBrillo) }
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
private fun Lista(cobros: List<Cobro>, hoy: LocalDate, titulo: String, llave: Any, filtrada: Boolean, onMes: () -> Unit, alAbrir: (Cobro) -> Unit) {
    val color = LocalPaleta.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp).padding(bottom = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            BasicText(titulo, style = TextStyle(color.texto, 16.sp, FontWeight(500), fontFamily = Inter))
            if (filtrada) Box(Modifier.heightIn(min = 32.dp).tocable(alTocar = onMes).clip(CircleShape).background(color.superficie).padding(horizontal = 12.dp), Alignment.Center) { BasicText("Ver el mes", style = TextStyle(color.textoSuave, 13.sp, fontFamily = Inter)) }
        }
        key(llave) {
            val llega = remember { Animatable(0f) }
            LaunchedEffect(Unit) { llega.animateTo(1f, tween(480, easing = ritmo(.16f, 1f, .3f, 1f))) }
            Column(Modifier.graphicsLayer { alpha = llega.value; translationY = (1 - llega.value) * 6.dp.toPx() }) {
                if (cobros.isEmpty()) BasicText("No hay cobros.", style = TextStyle(color.textoSuave, 14.sp, fontFamily = Inter))
                for (c in cobros) Row(Modifier.fillMaxWidth().tocable("Ver ${c.sub.nombre}") { alAbrir(c) }.heightIn(min = 56.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Mosaico(c.sub, 36.dp, Modifier.border(.5.dp, color.borde, ESQUINA_ICONO))
                    Column(Modifier.weight(1f), Arrangement.spacedBy(1.dp)) {
                        BasicText(c.sub.nombre, style = TextStyle(color.texto, 14.sp, FontWeight(500), fontFamily = Inter), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val cuando = when (c.dia) { hoy -> "Hoy"; hoy.plusDays(1) -> "Mañana"; else -> diaFila(c.dia) }
                        BasicText((if (c.estado == Estado.FALLIDO) "Falló, " else "") + cuando, style = TextStyle(if (c.estado == Estado.FALLIDO) color.mal else color.textoSuave, 13.sp, fontFamily = Inter))
                    }
                    BasicText(if (c.estado != Estado.CADUCA) dinero(c.centimos) else if (c.dia > hoy) "Caduca" else if (c.dia == hoy) "Caduca hoy" else "Caducó", style = CIFRAS.copy(color.texto, 14.sp, FontWeight(500)))
                }
            }
        }
    }
}
