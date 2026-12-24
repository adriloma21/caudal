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
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Lo último que se ha tocado: de ahí sale la ficha y ahí vuelve. */
class Origen {
    private var sitio: Rect? = null
    fun poner(r: Rect) { sitio = r }
    /** Se usa una vez: lo que se abra sin tocar nada, como un aviso, sube desde abajo. */
    fun tomar(): Rect? = sitio.also { sitio = null }
}
val LocalOrigen = staticCompositionLocalOf { Origen() }

/** Para la pantalla entera: recuerda dónde está el dedo. Lo que sabe su propio tamaño lo afina con `origen`. */
fun Modifier.recordarDedo(o: Origen) = pointerInput(o) { awaitEachGesture { o.poner(Rect(awaitFirstDown(false, PointerEventPass.Initial).position, 22.dp.toPx())) } }

/** Un hueco del que puede salir la ficha: `toque` va en lo que se pulsa y `hueco` en lo que crece. */
class Salida(val toque: Modifier, val hueco: Modifier)
@Composable
fun salida(): Salida {
    val o = LocalOrigen.current
    return remember(o) {
        var donde: LayoutCoordinates? = null
        Salida(Modifier.pointerInput(o) { awaitEachGesture { awaitFirstDown(false, PointerEventPass.Initial); donde?.takeIf { it.isAttached }?.let { o.poner(it.boundsInRoot()) } } }, Modifier.onPlaced { donde = it })
    }
}

/** Una vez abierto algo, que las teclas vayan ahí y no a lo que queda detrás. */
@Composable
fun Modifier.tomarFoco(): Modifier {
    val foco = remember { FocusRequester() }
    LaunchedEffect(foco) { foco.requestFocus() }
    return focusRequester(foco).focusTarget()
}

/** Pantalla entera que crece desde lo que se ha tocado. `cerrando` la encoge, y al terminar llama a `alIrse`. `vivo` es el color con el que nace y el de detrás de la hora. */
@Composable
fun Pliego(titulo: String, vivo: Color, cerrando: Boolean, alCerrar: () -> Unit, alIrse: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    val color = LocalPaleta.current; val origen = LocalOrigen.current; val ido by rememberUpdatedState(alIrse)
    val desde = remember { origen.tomar() }; val abierto = remember { Animatable(0f) }; val foco = LocalFocusManager.current
    LaunchedEffect(cerrando) { if (cerrando) { foco.clearFocus(); abierto.animateTo(0f, tween(460, easing = CRECE)); ido() } else abierto.animateTo(1f, tween(600, easing = CRECE)) }
    BackHandler { if (!cerrando) alCerrar() }
    val silueta = remember { Path() }
    Box(
        // junto a lo que se ha tocado el color se funde con ello, para que no aparezca ni desaparezca de golpe
        Modifier.fillMaxSize().graphicsLayer { alpha = (abierto.value / .08f).coerceIn(0f, 1f) }.drawWithContent {
            val t = abierto.value
            if (t >= 1f) return@drawWithContent drawContent()
            val todo = Rect(0f, 0f, size.width, size.height); val ahora = lerp(desde ?: Rect(0f, size.height, size.width, size.height), todo, t)
            silueta.rewind(); silueta.addRoundRect(RoundRect(ahora, CornerRadius(12.dp.toPx() * (1 - t))))
            clipPath(silueta) { drawRect(vivo); this@drawWithContent.drawContent() }
        }.pointerInput(Unit) { detectTapGestures { } }.tomarFoco().semantics { paneTitle = titulo },
    ) {
        // primero crece el color y, ya con sitio, aparece lo escrito
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = ((abierto.value - .45f) / .45f).coerceIn(0f, 1f) }.background(color.fondo)) {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), content = contenido)
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
            }
            Box(Modifier.fillMaxWidth().background(vivo).windowInsetsTopHeight(WindowInsets.safeDrawing))
        }
    }
}
