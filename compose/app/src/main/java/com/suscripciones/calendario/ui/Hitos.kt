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
import androidx.compose.ui.layout.LayoutCoordinates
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
    /** El apartado de Patrimonio que el tour quiere a la vista. */
    var dentro by mutableStateOf<Int?>(null)
    /** Lo que ocupa el globo del tour debajo de lo señalado, en píxeles: al traerlo a la vista se le deja ese sitio. */
    var globo = 0
    private val cajas = HashMap<String, LayoutCoordinates>()
    internal fun apuntar(clave: String, c: LayoutCoordinates) { cajas[clave] = c; sitios[clave] = c.boundsInRoot() }
    internal fun olvidar(clave: String) { cajas.remove(clave); sitios.remove(clave) }
    /** Lo que sube o crece mueve su dibujo sin volver a colocarse: hay que volver a medirlo. */
    fun medir(claves: List<String>) { for (k in claves) cajas[k]?.takeIf { it.isAttached }?.let { val r = it.boundsInRoot(); if (sitios[k] != r) sitios[k] = r } }
}
val LocalHitos = staticCompositionLocalOf<Hitos?> { null }

/** Apunta dónde está esto, para poder señalarlo. */
@Composable
fun Modifier.hito(clave: String): Modifier {
    val h = LocalHitos.current ?: return this
    val traer = remember { BringIntoViewRequester() }; val medida = remember { arrayOf(IntSize.Zero) }
    // debajo está la barra o el globo del tour, y encima la hora: que no se quede detrás de ellos
    val bajo = with(LocalDensity.current) { 130.dp.toPx() }; val alto = with(LocalDensity.current) { 48.dp.toPx() }
    val buscado = clave == h.buscado.firstOrNull()
    LaunchedEffect(buscado) {
        if (!buscado) return@LaunchedEffect
        withFrameNanos { }
        val suya = medida[0].toSize()
        traer.bringIntoView(Rect(0f, -alto, suya.width, suya.height + maxOf(bajo, h.globo.toFloat())))
        // ya está a la vista: que al volver otro día no se mueva sola
        h.buscado = emptyList()
    }
    DisposableEffect(h, clave) { onDispose { h.olvidar(clave) } }
    return bringIntoViewRequester(traer).onSizeChanged { medida[0] = it }.onGloballyPositioned { h.apuntar(clave, it) }
}
