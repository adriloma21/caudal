package com.suscripciones.calendario.pantallas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto

/** Tapa toda la app, también las hojas abiertas. Sin `cerrada`, se acaba de salir y aún no hay que pedir nada. */
@Composable
fun Candado(cerrada: Boolean, alDesbloquear: () -> Unit, alIrse: () -> Unit) {
    val color = LocalPaleta.current; val foco = LocalFocusManager.current
    LaunchedEffect(Unit) { foco.clearFocus() }
    BackHandler(onBack = alIrse)
    Column(
        Modifier.fillMaxSize().background(color.fondo).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }.semantics { paneTitle = "App bloqueada" }.padding(20.dp, 32.dp),
        Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
    ) {
        if (cerrada) {
            Icono("candado", color.textoSuave, Modifier.padding(bottom = 12.dp), 36.dp)
            Texto("Suscripciones", Modifier.semantics { heading() }, 30.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
            Suave("La app está bloqueada", tamano = 16.sp)
            Principal("Desbloquear", Modifier.padding(top = 24.dp), alTocar = alDesbloquear)
        }
    }
}
