package com.suscripciones.calendario.pantallas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.tocable

/** Tapa toda la app, también las hojas abiertas. Sin `cerrada`, se acaba de salir y aún no hay que pedir nada. */
@Composable
fun Candado(cerrada: Boolean, alDesbloquear: () -> Unit, alIrse: () -> Unit) {
    val color = LocalPaleta.current; val foco = LocalFocusManager.current
    LaunchedEffect(Unit) { foco.clearFocus() }
    BackHandler(onBack = alIrse)
    Column(
        Modifier.fillMaxSize().background(if (cerrada) color.texto else color.fondo).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }.semantics { paneTitle = "App bloqueada" }.windowInsetsPadding(WindowInsets.safeDrawing).padding(24.dp, 32.dp),
        Arrangement.spacedBy(8.dp, Alignment.Bottom), Alignment.CenterHorizontally,
    ) {
        if (cerrada) {
            Column(Modifier.widthIn(max = 464.dp).fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
                Icono("candado", color.fondo, Modifier.padding(bottom = 16.dp), 44.dp)
                Texto("Suscripciones", Modifier.semantics { heading() }, 34.sp, color.fondo, peso = 700, familia = Ancha, alto = 1.15f, juntar = -.03f)
                Texto("La app está bloqueada", tamano = 17.sp, color = color.fondo)
                Box(Modifier.padding(top = 24.dp).fillMaxWidth().tocable(alTocar = alDesbloquear).clip(CONTROL).background(color.fondo).heightIn(min = 56.dp), Alignment.Center) { Texto("Desbloquear", peso = 700) }
            }
        }
    }
}
