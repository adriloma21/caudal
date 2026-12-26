package com.suscripciones.calendario.ui

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

/** Los sitios de la pantalla que se pueden señalar. `buscado`: los que hay que traer a la vista. */
class Hitos {
    val sitios = mutableStateMapOf<String, Rect>()
    var buscado by mutableStateOf(emptyList<String>())
}
val LocalHitos = staticCompositionLocalOf<Hitos?> { null }

/** Apunta dónde está esto, para poder señalarlo. */
@Composable
fun Modifier.hito(clave: String): Modifier {
    val h = LocalHitos.current ?: return this
    val traer = remember { BringIntoViewRequester() }; val medida = remember { arrayOf(IntSize.Zero) }
    // debajo está la barra: que no se quede detrás de ella
    val bajo = with(LocalDensity.current) { 130.dp.toPx() }
    val buscado = clave == h.buscado.firstOrNull()
    LaunchedEffect(buscado) {
        if (!buscado) return@LaunchedEffect
        withFrameNanos { }
        val suya = medida[0].toSize()
        traer.bringIntoView(Rect(0f, 0f, suya.width, suya.height + bajo))
        // ya está a la vista: que al volver otro día no se mueva sola
        h.buscado = emptyList()
    }
    DisposableEffect(h, clave) { onDispose { h.sitios.remove(clave) } }
    return bringIntoViewRequester(traer).onSizeChanged { medida[0] = it }.onGloballyPositioned { h.sitios[clave] = it.boundsInRoot() }
}
