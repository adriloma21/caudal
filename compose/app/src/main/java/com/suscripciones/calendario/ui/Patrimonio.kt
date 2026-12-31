package com.suscripciones.calendario.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.altoDelMapa
import com.suscripciones.calendario.cobros.conLetras
import com.suscripciones.calendario.cobros.precio
import com.suscripciones.calendario.cobros.repartir
import com.suscripciones.calendario.comun.*
import com.suscripciones.calendario.comun.AltoGrafica
import com.suscripciones.calendario.comun.Cuanto
import com.suscripciones.calendario.comun.Curva
import com.suscripciones.calendario.cobros.Parcela
import com.suscripciones.calendario.comun.Emblema
import com.suscripciones.calendario.comun.Pulsador
import com.suscripciones.calendario.comun.cuantoDe
import com.suscripciones.calendario.comun.detallesDe
import com.suscripciones.calendario.comun.emblemaDe
import com.suscripciones.calendario.fuera.ir
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.pantallas.patrimonio.peso
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Posicion
import com.suscripciones.calendario.patrimonio.clave
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Las piezas de la pestaña de Patrimonio y sus gráficas. La web tiene este mismo archivo, con las mismas firmas y su propio aspecto.
 */

/** Cosas seguidas de lo mismo, con aire entre ellas. */
@Composable
fun Separados(contenido: @Composable () -> Unit) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) { contenido() }
/** El nombre de una pantalla vacía. */
@Composable
fun Portadilla(texto: String) = Texto(texto, Modifier.semantics { heading() }, 30.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
/** El título de una parte de la pantalla. */
@Composable
fun Rotulo(texto: String) = Titulo(texto)
@Composable
fun ConIcono(icono: String, texto: String) = Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
    Icono(icono, LocalPaleta.current.textoSuave, Modifier.padding(top = 1.dp), 18.dp); Suave(texto, Modifier.weight(1f), 14.sp)
}
/** Un botón con su dibujo. */
@Composable
fun ConDibujo(p: Pulsador) = LocalPaleta.current.let { color ->
    Row(
        Modifier.alpha(if (p.puede) 1f else .5f).tocable(puede = p.puede, alTocar = p.alTocar).clip(CONTROL).background(color.superficie).heightIn(min = 48.dp).padding(horizontal = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) { if (p.icono != null) Icono(p.icono, color.texto, lado = 18.dp); Texto(p.texto, tamano = 14.sp, peso = 600, lineas = 1) }
}
/** Opciones en una barra; con la letra grande no caben y van sueltas. */
@Composable
fun <T> Segmentos(opciones: List<Pair<T, String>>, elegida: T, etiqueta: String, alElegir: (T) -> Unit) {
    if (letraGrande()) return Opciones(opciones, elegida, alElegir)
    val color = LocalPaleta.current
    Row(Modifier.fillMaxWidth().semantics { contentDescription = etiqueta }.clip(CONTROL).background(color.superficie).padding(4.dp), Arrangement.spacedBy(4.dp)) {
        for ((valor, nombre) in opciones) { val si = valor == elegida
            Box(Modifier.weight(1f).tocable(rol = Role.Tab) { alElegir(valor) }.semantics { selected = si }.clip(CONTROL).background(if (si) color.marcador else color.superficie).heightIn(min = 46.dp).padding(horizontal = 2.dp), Alignment.Center) {
                Texto(nombre, tamano = 14.sp, color = if (si) color.sobreMarcador else color.texto, peso = 600, lineas = 1)
            }
        }
    }
}
/** Una lista con su nombre y, al lado o debajo si no caben, lo que se puede hacer con ella. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Lista(titulo: String, clave: String, enlaces: List<Pulsador> = emptyList(), arriba: @Composable () -> Unit = {}, filas: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().hito(clave)) {
    FlowRow(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.SpaceBetween) {
        Titulo(titulo, Modifier.align(Alignment.CenterVertically).padding(end = 12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { for (e in enlaces) Enlace(e.texto, alTocar = e.alTocar) }
    }
    arriba(); filas()
}

private const val HUECO = 4f
/** En qué está el dinero: cada inversión ocupa según lo que vale. */
@Composable
fun Mapa(posiciones: List<Posicion>, total: Long, m: Mesa) {
    val alto = altoDelMapa(posiciones.size); val letra = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().height(alto.dp)) {
        val ancho = maxWidth.value
        val parcelas = remember(posiciones, ancho, letra) { repartir(posiciones.map { (it.valor ?: 0).toDouble() }, ancho + HUECO, alto + HUECO, letra) }; val escritas = conLetras(parcelas, letra)
        // el importe en grande, solo mientras quepa en todas las que valen más
        val grandes = parcelas.takeWhile { it.alto - HUECO >= 110 * letra }.size
        // en una parcela sin letras, dos de la misma gestora no se distinguirían por el logo: allí va la sigla
        val trazos = posiciones.mapNotNull { emblemaDe(it.activo).trazo }.groupingBy { it }.eachCount()
        for (p in parcelas) key(posiciones[p.i].activo.id) {
            val pos = posiciones[p.i]; val logo = emblemaDe(pos.activo); val escrito = p.i < escritas
            Casilla(pos, p, if (escrito || (trazos[logo.trazo] ?: 0) < 2) logo else logo.copy(trazo = null), escrito, if (p.i < grandes) 28.sp else 20.sp, total, m)
        }
    }
}

@Composable
private fun Casilla(pos: Posicion, p: Parcela, logo: Emblema.Logo, escrito: Boolean, mayor: TextUnit, total: Long, m: Mesa) {
    val color = LocalPaleta.current; val a = pos.activo; val tinta = color.tintaDe(logo); val letra = LocalDensity.current.fontScale; val salida = salida()
    val valor = pos.valor ?: 0; val suPeso = peso(valor.toDouble() / total); val w = p.ancho - HUECO; val h = p.alto - HUECO
    val abrir = { m.abrir(HojaPatrimonio.Inversion(a.id)) }
    Box(
        Modifier.offset(p.x.dp, p.y.dp).size(w.dp, h.dp).then(salida.hueco).then(salida.toque).tocable(alTocar = abrir).clip(RoundedCornerShape(12.dp)).background(color.fondoDe(logo))
            .clearAndSetSemantics { contentDescription = if (m.tapado) "${a.nombre}, $suPeso" else "${a.nombre}, ${euros(valor)}, $suPeso"; role = Role.Button; onClick { abrir(); true } }.padding(if (escrito) 10.dp else 0.dp),
        if (escrito) Alignment.TopStart else Alignment.Center,
    ) {
        // el logo, si cabe encima de las letras
        val lado = if (escrito) minOf(42f, h - 28 - 46 * letra) else minOf(34f, w * .8f, h * .8f)
        if (lado >= 15) Sello(logo, lado.dp, salida.parte("logo"), tinta)
        if (escrito) Column(Modifier.align(Alignment.BottomStart)) {
            Texto(a.nombre, salida.parte("nombre"), 14.sp, tinta, peso = 600, lineas = 1 + ((h - 70 - 46 * letra) / (17 * letra)).toInt().coerceIn(0, 2), alto = 1.15f, alMedir = salida.nombre.alMedir)
            BasicText(if (m.tapado) suPeso else euros(valor), salida.parte("precio"), style = estiloDe(28.sp, tinta, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.03f), onTextLayout = salida.precio.alMedir, maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased((12 / letra.coerceAtLeast(1f)).sp, mayor, 1.sp))
        }
    }
}

/** Una inversión en una lista. `parte`: lo que pesa en el total, de 0 a 1. */
@Composable
fun FilaInversion(p: Posicion, parte: Double?, m: Mesa) {
    val salida = salida(); val a = p.activo; val grande = letraGrande()
    val cuanto = @Composable { alinear: Alignment.Horizontal ->
        Column(horizontalAlignment = alinear) {
            when (val c = cuantoDe(p)) {
                Cuanto.SinPrecio -> Boton("Poner precio", Modifier.semantics { contentDescription = "Poner precio a ${a.nombre}" }) { m.abrir(HojaPatrimonio.Precio(a.id)) }
                Cuanto.Traspasada -> Suave("Traspasado", tamano = 14.sp)
                is Cuanto.Vendida -> Variacion(c.ganado, null, m.tapado)
                is Cuanto.Vale -> { if (c.importe != null) Texto(euros(c.importe, m.tapado), peso = 600, cifras = true, alto = 1.3f); if (c.rentabilidad != null) Variacion(null, c.rentabilidad, m.tapado) }
            }
        }
    }
    Row(Modifier.fillMaxWidth().then(salida.toque).tocable { m.abrir(HojaPatrimonio.Inversion(a.id)) }.heightIn(min = 68.dp).padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Insignia(remember(a) { emblemaDe(a) }, salida)
        Column(Modifier.weight(1f)) {
            Texto(a.nombre, peso = 600, lineas = 4, alto = 1.3f); for (d in detallesDe(p, parte, m)) Suave(d, tamano = 14.sp, cifras = true)
            if (grande) cuanto(Alignment.Start)
        }
        if (!grande) cuanto(Alignment.End)
    }
}

/* ── gráficas ── */

/** Lo que se lee mientras se señala. Ocupa siempre lo mismo, para que la gráfica no se mueva bajo el dedo; al lector se lo dice ella. */
@Composable
fun Lectura(contenido: @Composable () -> Unit) = Column(Modifier.fillMaxWidth().heightIn(min = with(LocalDensity.current) { 62.sp.toDp() }).clearAndSetSemantics { }) { contenido() }
@Composable
fun BajoGrafica(contenido: @Composable () -> Unit) = Separados(contenido)
@Composable
fun Extremos(izquierda: String, derecha: String) = Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.SpaceBetween) { Suave(izquierda); Suave(derecha) }

/** El color de la línea: el de la inversión, si se ve sobre el fondo. */
@Composable
private fun lineaDe(tinte: Emblema?): Color = LocalPaleta.current.let { color -> tinte?.let(color::fondoDe)?.takeIf { contraste(it, color.fondo) >= 3f } ?: color.texto }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Leyenda(entera: String, trazos: String, tinte: Emblema? = null) = FlowRow(Modifier.fillMaxWidth().clearAndSetSemantics { }, Arrangement.spacedBy(16.dp)) {
    for ((texto, tono, corte) in listOf(Triple(entera, lineaDe(tinte), null), Triple(trazos, LocalPaleta.current.textoSuave, floatArrayOf(4f, 3f)))) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(18.dp, 10.dp).drawBehind { drawLine(tono, Offset(0f, center.y), Offset(size.width, center.y), 2.dp.toPx(), pathEffect = corte?.let { c -> PathEffect.dashPathEffect(FloatArray(2) { c[it].dp.toPx() }) }) })
        Suave(texto)
    }
}

/** La gráfica. Se recorre con el dedo; `etiqueta` y `leido` son para quien no la ve. Al cambiar `llave` se dibuja de izquierda a derecha. */
@Composable
fun Lienzo(curva: Curva, alto: AltoGrafica, elegido: Int?, etiqueta: String, leido: String, tinte: Emblema? = null, llave: Any = Unit, alElegir: (Int?) -> Unit) {
    val color = LocalPaleta.current; val linea = lineaDe(tinte); val ultimo = curva.xs.lastIndex
    val sale = remember(llave) { Animatable(0f) }; LaunchedEffect(sale) { sale.animateTo(1f, tween(600, easing = CRECE)) }
    val cual by rememberUpdatedState(elegido); val elegir by rememberUpdatedState(alElegir)
    fun PointerInputScope.ir(x: Float) = elegir(curva.cerca((x - LADO.toPx()) / (size.width - 2 * LADO.toPx())))
    Box(
        Modifier.fillMaxWidth().height(when (alto) { AltoGrafica.PESTANA -> 130.dp; AltoGrafica.HOJA -> 180.dp }).semantics {
            // para quien no ve la gráfica es un control que se sube y se baja, y lo va diciendo
            contentDescription = etiqueta; stateDescription = leido
            progressBarRangeInfo = ProgressBarRangeInfo((elegido ?: ultimo).toFloat(), 0f..ultimo.toFloat())
            setProgress { a ->
                // con pocos datos, el paso del lector es menor que uno: que avance al menos uno
                val ahora = cual ?: ultimo; val i = a.roundToInt()
                elegir((if (i != ahora) i else ahora + a.compareTo(ahora.toFloat())).coerceIn(0, ultimo)); true
            }
        }.pointerInput(curva) {
            detectHorizontalDragGestures({ ir(it.x) }, { elegir(null) }, { elegir(null) }) { toque, _ -> toque.consume(); ir(toque.position.x) }
        }.pointerInput(curva) {
            // dejando el dedo quieto; a partir de ahí la pantalla no se desplaza hasta soltar
            detectDragGesturesAfterLongPress({ ir(it.x) }, { elegir(null) }, { elegir(null) }) { toque, _ -> toque.consume(); ir(toque.position.x) }
        }.drawWithCache {
            val lado = LADO.toPx(); val trazos = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
            fun donde(x: Float, y: Float) = Offset(lado + x * (size.width - 2 * lado), y * size.height)
            fun camino(puntos: List<Pair<Float, Float>>) = Path().apply { puntos.forEachIndexed { i, (x, y) -> donde(x, y).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
            val vale = camino(curva.linea); val puesto = camino(curva.trazos)
            val area = Path().apply { addPath(vale); lineTo(donde(curva.xs.last(), 1f).x, size.height); lineTo(donde(curva.xs.first(), 1f).x, size.height); close() }
            val relleno = Brush.verticalGradient(listOf(linea.copy(alpha = .2f), linea.copy(alpha = 0f)))
            onDrawBehind {
                clipRect(right = size.width * sale.value, top = -lado, bottom = size.height + lado) {
                    drawPath(area, relleno)
                    drawPath(puesto, color.textoSuave, style = Stroke(1.5.dp.toPx(), pathEffect = trazos))
                    drawPath(vale, linea, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                val i = cual?.takeIf { it in curva.xs.indices } ?: return@onDrawBehind; val x = donde(curva.xs[i], 0f).x
                drawLine(color.borde, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx())
                curva.marcas(i).forEachIndexed { cada, y -> donde(curva.xs[i], y).let { drawCircle(color.fondo, 7.dp.toPx(), it); drawCircle(if (cada == 0) linea else color.textoSuave, 5.dp.toPx(), it) } }
            }
        },
    )
}
/** Lo que se deja a cada lado, para que el punto del extremo no se corte. */
private val LADO = 6.dp
