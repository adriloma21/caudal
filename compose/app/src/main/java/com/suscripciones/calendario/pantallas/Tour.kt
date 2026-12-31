package com.suscripciones.calendario.pantallas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateValueAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.comun.Capitulo
import com.suscripciones.calendario.comun.PARADAS
import com.suscripciones.calendario.comun.Parada
import com.suscripciones.calendario.comun.porDondeVa
import com.suscripciones.calendario.comun.siguienteCapitulo
import com.suscripciones.calendario.ui.AlVolver
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.Hitos
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.tocable
import kotlinx.coroutines.delay

private val VELO = Color(0xC7000000)
/** Con una pantalla abierta, se oscurece menos: se viene a verla entera. */
private val VELO_TENUE = Color(0x8C000000)

/** El velo con lo señalado a la vista y un globo que sale de ello. Lo de detrás no se puede tocar.
 `detras`: lo que se está enseñando; al cambiar, «atrás» tiene que volver a ser del tour. `tenue`: hay algo abierto encima. */
@Composable
fun Tour(paso: Int, detras: Any, tenue: Boolean, hitos: Hitos, alIr: (Int) -> Unit, alAcabar: () -> Unit, alRestaurar: () -> Unit) {
    val parada = PARADAS[paso]; val densidad = LocalDensity.current; val foco = LocalFocusManager.current
    LaunchedEffect(paso) { foco.clearFocus(); hitos.buscado = parada.senala }
    // lo que llega tarde (al abrir el patrimonio) también se trae a la vista
    LaunchedEffect(paso, detras) { delay(400); hitos.buscado = parada.senala }
    // las hojas suben y las fichas crecen sin volver a colocarse: mientras tanto se va midiendo
    LaunchedEffect(paso, detras) {
        val inicio = withFrameNanos { it }
        while (withFrameNanos { it } - inicio < 1_500_000_000L) hitos.medir(parada.senala)
    }
    // tras lo que haya compuesto la app al cambiar de pestaña, para que «atrás» sea del tour
    key(paso, detras) { AlVolver { if (paso > 0) alIr(paso - 1) else alAcabar() } }

    val margen = with(densidad) { 6.dp.toPx() }
    val donde = parada.senala.mapNotNull { hitos.sitios[it]?.takeIf { s -> s.width > 0f && s.height > 0f } }.takeIf { it.isNotEmpty() }?.reduce { a, b -> Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom)) }?.inflate(margen)
    // la pestaña en la que se está, también iluminada: así se aprende dónde queda
    val pestana = hitos.sitios["pestana-${parada.pestana.name}"]?.takeIf { paso > 0 && !tenue && "mas" !in parada.senala }
    // si algo no llegara a aparecer, el globo sale igual
    var rendido by remember(paso) { mutableStateOf(false) }
    LaunchedEffect(paso) { delay(700); rendido = true }
    val listo = parada.senala.isEmpty() || donde != null || rendido

    val ultimo = remember { arrayOf(Rect.Zero) }
    val hueco = donde ?: ultimo[0].center.let { Rect(it.x, it.y, it.x, it.y) }
    SideEffect { if (donde != null) ultimo[0] = donde }
    val movido by animateValueAsState(hueco, Rect.VectorConverter, tween(280), label = "hueco")
    val salida = remember { Animatable(0f) }
    LaunchedEffect(paso, listo) { salida.snapTo(0f); if (listo) salida.animateTo(1f, tween(260)) }

    // acabado el tour, ya no hay globo al que dejar sitio
    DisposableEffect(hitos) { onDispose { hitos.globo = 0 } }

    Box(Modifier.fillMaxSize()) {
        Velo(movido.takeIf { parada.senala.isNotEmpty() && it.width > 0f }, pestana, tenue)
        Colocado(donde, salida.value, { hitos.globo = it }) { Globo(paso, parada, alIr, alAcabar, alRestaurar) }
    }
}

/** Todo oscuro menos lo señalado y la pestaña. */
@Composable
private fun Velo(senalado: Rect?, pestana: Rect?, tenue: Boolean) = Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) {
    val redondo = CornerRadius(16.dp.toPx())
    val velo = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(0f, 0f, size.width, size.height))
        for (hueco in listOfNotNull(senalado, pestana)) addRoundRect(RoundRect(hueco, redondo))
    }
    drawPath(velo, if (tenue) VELO_TENUE else VELO)
    if (senalado != null) drawRoundRect(Color.White, senalado.topLeft, senalado.size, redondo, Stroke(2.dp.toPx()))
}

/** El pico del globo: en qué lado sale y en qué punto de su ancho. */
private enum class Lado(val origen: Float) { ARRIBA(0f), ABAJO(1f) }
private data class Pico(val lado: Lado, val x: Float)

/** El globo, debajo de `donde`; si no cabe, encima; y si tampoco, al fondo. `llega`: de 0 a 1, lo que lleva de aparecer. `alMedir`: el sitio que ocupa. */
@Composable
private fun Colocado(donde: Rect?, llega: Float, alMedir: (Int) -> Unit, globo: @Composable () -> Unit) {
    val densidad = LocalDensity.current; val fondo = LocalPaleta.current.tarjeta; var pico by remember { mutableStateOf<Pico?>(null) }
    val arriba = WindowInsets.safeDrawing.getTop(densidad); val abajo = WindowInsets.safeDrawing.getBottom(densidad)
    Layout({
        Box(
            Modifier.graphicsLayer {
                alpha = llega; scaleX = .85f + .15f * llega; scaleY = .85f + .15f * llega
                transformOrigin = pico?.takeIf { size.width > 0 }?.let { TransformOrigin(it.x / size.width, it.lado.origen) } ?: TransformOrigin.Center
            }.drawBehind {
                val (lado, x) = pico ?: return@drawBehind; val medio = 11.dp.toPx(); val largo = 9.dp.toPx()
                val (base, punta) = when (lado) { Lado.ARRIBA -> 1f to -largo; Lado.ABAJO -> size.height - 1f to size.height + largo }
                drawPath(Path().apply { moveTo(x - medio, base); lineTo(x, punta); lineTo(x + medio, base); close() }, fondo)
            },
        ) { globo() }
    }, Modifier.fillMaxSize()) { medibles, limites ->
        val margen = 16.dp.roundToPx(); val junto = 14.dp.roundToPx(); val techo = arriba + margen; val suelo = limites.maxHeight - abajo - margen
        val ancho = minOf(limites.maxWidth - 2 * margen, 420.dp.roundToPx())
        val caja = medibles.first().measure(Constraints(minWidth = ancho, maxWidth = ancho, maxHeight = (suelo - techo).coerceAtLeast(0)))
        alMedir(caja.height + junto + margen + 6.dp.roundToPx())
        val x = (limites.maxWidth - caja.width) / 2; val esquina = 34.dp.toPx()
        val (y, lado) = when {
            donde == null -> (techo + suelo - caja.height) / 2 to null
            donde.bottom + junto + caja.height <= suelo -> donde.bottom.toInt() + junto to Lado.ARRIBA
            donde.top - junto - caja.height >= techo -> donde.top.toInt() - junto - caja.height to Lado.ABAJO
            // no cabe ni encima ni debajo: al fondo, pisando lo señalado
            else -> suelo - caja.height to null
        }
        pico = if (donde == null || lado == null) null else Pico(lado, (donde.center.x - x).coerceIn(esquina, (caja.width - esquina).coerceAtLeast(esquina)))
        layout(limites.maxWidth, limites.maxHeight) { caja.place(x, y) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Globo(paso: Int, parada: Parada, alIr: (Int) -> Unit, alAcabar: () -> Unit, alRestaurar: () -> Unit) {
    val color = LocalPaleta.current; val forma = RoundedCornerShape(20.dp); val ultimo = paso == PARADAS.lastIndex
    Column(
        Modifier.fillMaxWidth().clip(forma).background(color.tarjeta).border(1.dp, color.borde, forma).pointerInput(Unit) { detectTapGestures { } }
            .semantics { paneTitle = "Tour por la app" }.verticalScroll(rememberScrollState()).padding(20.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        porDondeVa(paso)?.let { va ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Suave(va, tamano = 14.sp, cifras = true) }
                if (!ultimo) Salir("Salir", Modifier, alAcabar)
            }
        }
        Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(8.dp)) {
            Texto(parada.titulo, Modifier.semantics { heading() }, 22.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
            Texto(parada.texto, tamano = 16.sp)
        }
        if (paso == 0) {
            Principal("Empezar", Modifier.fillMaxWidth().padding(top = 8.dp)) { alIr(1) }
            Suave("O ve directo a:", Modifier.padding(top = 4.dp), 14.sp)
            FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                for (c in Capitulo.entries) Boton(c.nombre) { alIr(PARADAS.indexOfFirst { it.capitulo == c }) }
            }
            Boton("Ya tengo una copia de seguridad", Modifier.fillMaxWidth().padding(top = 4.dp), alTocar = alRestaurar)
            Salir("Ahora no", Modifier.align(Alignment.CenterHorizontally), alAcabar)
        } else Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { siguienteCapitulo(paso)?.let { s -> Salir("Saltar apartado", Modifier) { alIr(s) } } }
            Principal(if (ultimo) "Terminar" else "Siguiente", Modifier) { if (ultimo) alAcabar() else alIr(paso + 1) }
        }
    }
}

@Composable
private fun Salir(texto: String, modifier: Modifier, alTocar: () -> Unit) =
    Box(modifier.tocable(alTocar = alTocar).heightIn(min = 48.dp).widthIn(min = 48.dp).padding(horizontal = 8.dp), Alignment.Center) { Suave(texto, tamano = 16.sp) }
