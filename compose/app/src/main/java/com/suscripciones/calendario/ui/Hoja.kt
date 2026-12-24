package com.suscripciones.calendario.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val ENTRA = ritmo(.16f, 1f, .3f, 1f)
private val SALE = ritmo(.7f, 0f, .84f, 0f)
private val FORMA = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)

/** Hoja que sube desde abajo. `cerrando` la baja, y al terminar llama a `alIrse`. Con `desplaza` a false, el contenido se desplaza él mismo. Otra `llave` es otro contenido: empieza desde arriba. */
@Composable
fun Hoja(titulo: String, llave: Any, cerrando: Boolean, alCerrar: () -> Unit, alIrse: () -> Unit, desplaza: Boolean = true, contenido: @Composable ColumnScope.() -> Unit) {
    val color = LocalPaleta.current; val scope = rememberCoroutineScope(); val ido by rememberUpdatedState(alIrse); val cerrar by rememberUpdatedState(alCerrar)
    // cuánto falta por subir: 0 arriba del todo, 1 fuera de la pantalla
    val baja = remember { Animatable(1f) }
    val foco = LocalFocusManager.current
    LaunchedEffect(cerrando) { if (cerrando) { foco.clearFocus(); baja.animateTo(1f, tween(200, easing = SALE)); ido() } else baja.animateTo(0f, tween(360, easing = ENTRA)) }
    BackHandler { if (!cerrando) cerrar() }
    Box(Modifier.fillMaxSize().drawBehind { drawRect(color.sombraHoja, alpha = 1 - baja.value.coerceIn(0f, 1f)) }.pointerInput(Unit) { detectTapGestures { cerrar() } }, Alignment.BottomCenter) {
        var alto = remember { 1 }
        Column(
            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).padding(top = 24.dp).widthIn(max = 512.dp).fillMaxWidth()
                .graphicsLayer { alto = size.height.toInt().coerceAtLeast(1); translationY = baja.value * size.height }
                .clip(FORMA).background(color.tarjeta).pointerInput(Unit) { detectTapGestures { } }.tomarFoco().semantics { paneTitle = titulo },
        ) {
            Row(
                Modifier.fillMaxWidth().draggable(
                    rememberDraggableState { d -> scope.launch { baja.snapTo((baja.value + d / alto).coerceIn(0f, 1f)) } }, Orientation.Vertical,
                    onDragStopped = { v -> if (baja.value > .25f || v > 1500) cerrar() else baja.animateTo(0f, tween(240, easing = ENTRA)) },
                ).padding(20.dp, 16.dp, 20.dp, 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
            ) {
                Texto(titulo, Modifier.weight(1f).semantics { heading() }, 22.sp, peso = 700, familia = Ancha, lineas = 1, alto = 1.2f, juntar = -.02f)
                Box(Modifier.tocable { cerrar() }.size(44.dp).clip(CircleShape).background(color.superficie).semantics { contentDescription = "Cerrar" }, Alignment.Center) { Icono("cerrar", color.texto) }
            }
            key(llave) {
                Column(Modifier.weight(1f, false).then(if (desplaza) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(horizontal = 20.dp).padding(top = 24.dp), Arrangement.spacedBy(24.dp)) {
                    contenido()
                    if (desplaza) Spacer(Modifier.height(0.dp))
                }
            }
            // fuera de lo que se desplaza: así nada se pisa con los botones de Android
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
        }
    }
}
