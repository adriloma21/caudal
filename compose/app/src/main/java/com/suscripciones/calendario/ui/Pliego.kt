package com.suscripciones.calendario.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp

/** De dónde sale la ficha y, dentro, dónde estaban el logo, el nombre… que ella también enseña. */
class Sitio(val hueco: Rect, val partes: Map<String, Parte> = emptyMap())
class Parte(val sitio: Rect, val letras: Letras?)
/** Lo que miden de verdad las letras de un texto: su caja puede ser más ancha, y su altura depende de cuántas líneas tenga. */
class Letras(val texto: String, val ancho: Float, val base: Float, val entero: Boolean)
class Medida { var letras: Letras? = null; private set
    val alMedir: (TextLayoutResult) -> Unit = { r -> letras = Letras(r.layoutInput.text.text, r.getLineRight(0) - r.getLineLeft(0), r.getLineBaseline(0), r.lineCount == 1 && !r.hasVisualOverflow) }
}
/** Lo último que se ha tocado: de ahí sale la ficha y ahí vuelve. */
class Origen {
    private var sitio: Sitio? = null
    fun poner(s: Sitio) { sitio = s }
    /** Se usa una vez: lo que se abra sin tocar nada, como un aviso, sube desde abajo. */
    fun tomar(): Sitio? = sitio.also { sitio = null }
}
val LocalOrigen = staticCompositionLocalOf { Origen() }

/** Para la pantalla entera: recuerda dónde está el dedo. Lo que sabe su propio tamaño lo afina con `origen`. */
fun Modifier.recordarDedo(o: Origen) = pointerInput(o) { awaitEachGesture { o.poner(Sitio(Rect(awaitFirstDown(false, PointerEventPass.Initial).position, 22.dp.toPx()))) } }

private fun LayoutCoordinates.sitio() = Rect(positionInRoot(), size.toSize())

/** Un hueco del que puede salir la ficha: `toque` va en lo que se pulsa, `hueco` en lo que crece y `parte` en lo que viaja hasta la ficha. */
class Salida(val toque: Modifier, val hueco: Modifier, val parte: (String) -> Modifier, val nombre: Medida, val precio: Medida)
@Composable
fun salida(): Salida {
    val o = LocalOrigen.current
    return remember(o) {
        var donde: LayoutCoordinates? = null; val partes = HashMap<String, LayoutCoordinates>(); val nombre = Medida(); val precio = Medida()
        fun letras(clave: String) = when (clave) { "nombre" -> nombre.letras; "precio" -> precio.letras; else -> null }
        Salida(Modifier.pointerInput(o) { awaitEachGesture { awaitFirstDown(false, PointerEventPass.Initial); donde?.takeIf { it.isAttached }?.let { d -> o.poner(Sitio(d.boundsInRoot(), partes.filterValues { it.isAttached }.mapValues { Parte(it.value.sitio(), letras(it.key)) })) } } }, Modifier.onPlaced { donde = it }, { clave -> Modifier.onPlaced { partes[clave] = it } }, nombre, precio)
    }
}

/** La ficha mientras crece: `avance` va de 0, en el hueco, a 1, la pantalla entera. */
class Vuelo(val avance: () -> Float, val partes: Map<String, Parte>) {
    internal var logo: LayoutCoordinates? = null
    /** Si del hueco solo viene el logo, lo escrito va con él: así no lo pisa al cruzar la pantalla. */
    internal val juntos = "logo" in partes && "nombre" !in partes
    /** Lo que le falta al logo para llegar a su sitio. */
    internal fun falta(): Offset { val l = logo?.takeIf { it.isAttached } ?: return Offset.Zero; return ((partes["logo"] ?: return Offset.Zero).sitio.topLeft - l.positionInRoot()) * (1 - avance()) }
}
val LocalVuelo = staticCompositionLocalOf { Vuelo({ 1f }, emptyMap()) }

/** Lo que solo está en la ficha: sale cuando ya hay sitio. `tarde`: cuando ya ha pasado por delante lo que viaja. */
@Composable
fun Modifier.asomar(tarde: Boolean = false): Modifier { val v = LocalVuelo.current; val desde = if (tarde) .72f else .4f; val dura = if (tarde) .26f else .45f; return graphicsLayer { alpha = ((v.avance() - desde) / dura).coerceIn(0f, 1f) } }

/** Lo que también estaba en el hueco no se borra: va desde allí hasta su sitio, creciendo. Con `medida`, sus letras empiezan y acaban midiendo lo mismo que las de cada lado: si no, al fundirse se verían dobles. */
@Composable
fun Modifier.viajar(clave: String, medida: Medida? = null): Modifier {
    val v = LocalVuelo.current; val parte = v.partes[clave] ?: return if (v.juntos && clave == "nombre") asomar().drawWithContent { translate(v.falta().x) { this@drawWithContent.drawContent() } } else asomar()
    val aqui = remember { arrayOfNulls<LayoutCoordinates>(1) }; val desde = parte.sitio
    return onPlaced { aqui[0] = it; if (clave == "logo") v.logo = it }.drawWithContent {
        val t = v.avance(); val suyo = aqui[0]?.takeIf { t < 1f && it.isAttached }?.sitio() ?: return@drawWithContent drawContent()
        val de = parte.letras; val a = medida?.letras
        val alto = if (de != null && a != null) de.base / a.base else desde.height / suyo.height
        val ancho = if (de != null && a != null && de.entero && a.entero && de.texto == a.texto) de.ancho / a.ancho else alto
        val ido = lerp(desde.topLeft, suyo.topLeft, t) - suyo.topLeft
        withTransform({ translate(ido.x, if (v.juntos) 0f else ido.y); scale(lerp(ancho, 1f, t), lerp(alto, 1f, t), Offset.Zero) }) { this@drawWithContent.drawContent() }
    }
}
/** Lo mismo para un botón: su fondo cambia de medida y sus letras no se deforman. */
@Composable
fun Modifier.viajarBoton(clave: String, fondo: Color, esquina: Dp): Modifier {
    val v = LocalVuelo.current; val desde = v.partes[clave]?.sitio ?: return asomar(tarde = true).background(fondo, RoundedCornerShape(esquina))
    val aqui = remember { arrayOfNulls<LayoutCoordinates>(1) }
    return onPlaced { aqui[0] = it }.drawWithContent {
        val t = v.avance(); val suyo = aqui[0]?.takeIf { it.isAttached }?.sitio() ?: Rect(Offset.Zero, size)
        val ahora = (if (t < 1f) lerp(desde, suyo, t) else suyo).translate(-suyo.topLeft)
        drawRoundRect(fondo, ahora.topLeft, ahora.size, CornerRadius(esquina.toPx()))
        translate(ahora.center.x - size.width / 2, ahora.center.y - size.height / 2) { this@drawWithContent.drawContent() }
    }
}

/** Una vez abierto algo, que las teclas vayan ahí y no a lo que queda detrás. */
@Composable
fun Modifier.tomarFoco(): Modifier {
    val foco = remember { FocusRequester() }
    LaunchedEffect(foco) { foco.requestFocus() }
    return focusRequester(foco).focusTarget()
}

/** La parte del recorrido en que el color se funde con lo que se ha tocado. */
private const val FUNDE = .03f

/** Pantalla entera que crece desde lo que se ha tocado. `cerrando` la encoge, y al terminar llama a `alIrse`. `vivo` es el color con el que nace y el de detrás de la hora. */
@Composable
fun Pliego(titulo: String, vivo: Color, cerrando: Boolean, alCerrar: () -> Unit, alIrse: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    val color = LocalPaleta.current; val origen = LocalOrigen.current; val ido by rememberUpdatedState(alIrse)
    val desde = remember { origen.tomar() }; val abierto = remember { Animatable(0f) }; val foco = LocalFocusManager.current
    LaunchedEffect(cerrando) { if (cerrando) { foco.clearFocus(); abierto.animateTo(0f, tween(460, easing = CRECE)); ido() } else abierto.animateTo(1f, tween(600, easing = CRECE)) }
    BackHandler { if (!cerrando) alCerrar() }
    val silueta = remember { Path() }; 
    // nada se mueve hasta que el color ha tapado lo de debajo: si no, se verían letras dobles
    val vuelo = remember { Vuelo({ ((abierto.value - FUNDE) / (1 - FUNDE)).coerceIn(0f, 1f) }, desde?.partes.orEmpty()) }
    Box(
        // junto a lo que se ha tocado el color se funde con ello, para que no aparezca ni desaparezca de golpe
        Modifier.fillMaxSize().graphicsLayer { alpha = (abierto.value / FUNDE).coerceIn(0f, 1f) }.drawWithContent {
            val t = vuelo.avance()
            if (t >= 1f) return@drawWithContent drawContent()
            val todo = Rect(0f, 0f, size.width, size.height); val ahora = lerp(desde?.hueco ?: Rect(0f, size.height, size.width, size.height), todo, t)
            silueta.rewind(); silueta.addRoundRect(RoundRect(ahora, CornerRadius(12.dp.toPx() * (1 - t))))
            clipPath(silueta) { drawRect(vivo); this@drawWithContent.drawContent() }
        }.pointerInput(Unit) { detectTapGestures { } }.tomarFoco().semantics { paneTitle = titulo },
    ) {
        // primero crece el color y, ya con sitio, asoma el fondo; lo escrito viaja o asoma por su cuenta
        CompositionLocalProvider(LocalVuelo provides vuelo) {
            Box(Modifier.fillMaxSize().asomar().background(color.fondo))
            Column(Modifier.fillMaxSize().drawWithContent {
                val baja = if (vuelo.juntos) vuelo.falta().y else 0f
                if (baja > 0f) drawRect(vivo, size = Size(size.width, baja + 1))
                translate(top = baja) { this@drawWithContent.drawContent() }
            }) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), content = contenido)
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
            }
            Box(Modifier.fillMaxWidth().background(vivo).windowInsetsTopHeight(WindowInsets.safeDrawing))
        }
    }
}
