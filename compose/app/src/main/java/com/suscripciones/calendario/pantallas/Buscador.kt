package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.ui.COLORES
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.ESQUINA_ICONO
import com.suscripciones.calendario.ui.Escribir
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Logo
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.buscarServicios
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.vivo

/** El primer paso de una nueva: elegir el servicio o crear una propia. */
@Composable
fun Buscador(alElegir: (Inicio) -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }; val color = LocalPaleta.current; val hallados = remember(texto) { buscarServicios(texto) }
    // ocupa siempre lo mismo: la hoja no sube y baja según lo que se encuentre
    Column(Modifier.fillMaxHeight()) {
        Row(Modifier.fillMaxWidth().clip(CONTROL).background(color.superficie).heightIn(min = 54.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Icono("buscar", color.textoSuave, lado = 19.dp); Escribir(texto, "Busca un servicio", Modifier.weight(1f).padding(vertical = 12.dp), "Busca un servicio") { texto = it }
        }
        LazyVerticalGrid(GridCells.Adaptive((104 * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).dp), Modifier.weight(1f), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "propia") {
                val nombre = texto.trim()
                Row(Modifier.fillMaxWidth().tocable { alElegir(Inicio(nombre, Categoria.OTROS, Aspecto(dibujo = "card", color = COLORES[0]))) }.heightIn(min = 62.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(ESQUINA_ICONO).background(color.texto), Alignment.Center) { Icono("mas", color.fondo) }
                    Texto(if (nombre.isEmpty()) "Crear una propia" else "Crear «$nombre»", Modifier.weight(1f), peso = 600, lineas = 2); Icono("seguir", color.textoSuave)
                }
            }
            items(hallados, { it.nombre }, contentType = { "servicio" }) { s ->
                val fondo = color.vivo(s.aspecto); val tinta = tintaSobre(fondo)
                Column(Modifier.fillMaxWidth().aspectRatio(1f).tocable { alElegir(s) }.clip(RoundedCornerShape(16.dp)).background(fondo).padding(12.dp), Arrangement.SpaceBetween) {
                    Logo(s.aspecto, s.nombre, 30.dp, tinta); Texto(s.nombre, tamano = 14.sp, color = tinta, peso = 600, lineas = 2, alto = 1.2f)
                }
            }
        }
    }
}
