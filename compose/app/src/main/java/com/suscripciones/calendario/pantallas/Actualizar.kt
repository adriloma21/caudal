package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.datos.DONDE_DESCARGAR
import com.suscripciones.calendario.ui.AlVolver
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.sistema

/** Hay una versión nueva, y se puede dejar para otro día. */
@Composable
fun HayVersionNueva(version: String, alDejarlo: () -> Unit) {
    val color = LocalPaleta.current; val sistema = sistema()
    Column(Modifier.fillMaxWidth().clip(CONTROL).background(color.superficie).padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(12.dp)) {
        Column { Texto("Hay una versión nueva", peso = 700); Suave("Ya puedes descargar la $version.", tamano = 14.sp) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Boton("Actualizar", fondo = color.texto, tinta = color.fondo) { sistema.abrirWeb(DONDE_DESCARGAR) }
            Boton("Ahora no", fondo = color.fondo, alTocar = alDejarlo)
        }
    }
}

/** Esta versión ya no se puede usar. Tapa la app entera; lo guardado sigue en el aparato, y se puede sacar una copia. */
@Composable
fun HayQueActualizar(m: Modelo, alIrse: () -> Unit) {
    val color = LocalPaleta.current; val foco = LocalFocusManager.current; val sistema = sistema(); val p = m.publicada ?: return
    LaunchedEffect(Unit) { foco.clearFocus() }
    AlVolver(hacer = alIrse)
    Box(Modifier.fillMaxSize().background(color.fondo).pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }.semantics { paneTitle = "Actualización obligatoria" }.windowInsetsPadding(WindowInsets.safeDrawing), Alignment.BottomCenter) {
        Column(Modifier.widthIn(max = 512.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp, 32.dp), Arrangement.spacedBy(12.dp)) {
            // con la letra del móvil muy grande, las palabras se partirían
            Texto("Actualiza Caudal para seguir", Modifier.semantics { heading() }, 34.sp * minOf(1f, 1.4f / LocalDensity.current.fontScale), peso = 700, familia = Ancha, alto = 1.15f, juntar = -.03f)
            Texto(p.motivo.ifEmpty { "Esta versión ya no funciona bien." }, tamano = 17.sp)
            Suave("Instala la ${p.ultima} encima de esta, sin desinstalarla. Así conservas todo lo que has apuntado.", tamano = 16.sp)
            Principal("Actualizar", Modifier.padding(top = 12.dp).fillMaxWidth()) { sistema.abrirWeb(DONDE_DESCARGAR) }
            Box(Modifier.fillMaxWidth(), Alignment.Center) { Boton("Guardar una copia antes", Modifier.fillMaxWidth().heightIn(min = 52.dp), alTocar = m::guardarCopiaAntesDeActualizar) }
            m.avisoCopia?.let { Suave(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 14.sp) }
        }
    }
}
