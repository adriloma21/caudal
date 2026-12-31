package com.suscripciones.calendario.pantallas

import com.suscripciones.calendario.cobros.filtrar
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Listado
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.Escribir
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.tocable

@Composable
internal fun CampoBuscar(busca: MutableState<String>) {
    val color = LocalPaleta.current; val foco = LocalFocusManager.current
    Row(Modifier.fillMaxWidth().clip(CONTROL).background(color.superficie).heightIn(min = 54.dp).padding(start = 16.dp, end = 4.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Icono("buscar", color.textoSuave, lado = 19.dp)
        Escribir(busca.value, "Busca una suscripción", Modifier.weight(1f).padding(vertical = 12.dp), "Busca una suscripción", teclado = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done)) { busca.value = it }
        if (busca.value.isNotEmpty()) Box(Modifier.size(48.dp).tocable { busca.value = ""; foco.clearFocus() }.semantics { contentDescription = "Borrar lo escrito" }, Alignment.Center) { Icono("cerrar", color.textoSuave) }
    }
}

/** Lo encontrado, en los mismos grupos que la lista entera. */
@Composable
internal fun Hallazgos(l: Listado, texto: String, alAbrir: (Suscripcion) -> Unit) {
    val foco = LocalFocusManager.current
    val grupos = listOf("Por fecha de cobro" to l.activas, "Caducadas" to l.caducadas, "En pausa o canceladas" to l.paradas).map { (titulo, filas) -> titulo to filtrar(filas, texto) }.filter { it.second.isNotEmpty() }
    if (grupos.isEmpty()) Suave("No tienes ninguna con ese nombre.", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 16.sp)
    // sin soltar el campo, el teclado se quedaría encima de la ficha
    for ((titulo, filas) in grupos) Grupo(titulo, filas) { foco.clearFocus(); alAbrir(it) }
}
