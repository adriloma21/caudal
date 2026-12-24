package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.ui.COLORES
import com.suscripciones.calendario.ui.ESQUINA_ICONO
import com.suscripciones.calendario.ui.Escribir
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Mosaico
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.buscarServicios
import com.suscripciones.calendario.ui.tocable

/** El primer paso de una nueva: elegir el servicio o crear una propia. */
@Composable
fun Buscador(alElegir: (Inicio) -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }; val color = LocalPaleta.current; val hallados = remember(texto) { buscarServicios(texto) }
    // ocupa siempre lo mismo: la hoja no sube y baja según lo que se encuentre
    Column(Modifier.fillMaxHeight()) {
        Row(Modifier.fillMaxWidth().clip(CircleShape).background(color.superficie).heightIn(min = 50.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Icono("buscar", color.textoSuave, lado = 19.dp); Escribir(texto, "Busca un servicio", Modifier.weight(1f).padding(vertical = 12.dp), "Busca un servicio") { texto = it }
        }
        LazyVerticalGrid(GridCells.Adaptive(80.dp), Modifier.weight(1f), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "propia") {
                val nombre = texto.trim()
                Row(Modifier.fillMaxWidth().tocable { alElegir(Inicio(nombre, Categoria.OTROS, Aspecto(dibujo = "card", color = COLORES[0]))) }.heightIn(min = 62.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(ESQUINA_ICONO).background(color.texto), Alignment.Center) { Icono("mas", color.fondo) }
                    Texto(if (nombre.isEmpty()) "Crear una propia" else "Crear «$nombre»", Modifier.weight(1f), lineas = 2); Icono("seguir", color.textoSuave)
                }
            }
            items(hallados, { it.nombre }, contentType = { "servicio" }) { s ->
                Column(Modifier.fillMaxWidth().tocable { alElegir(s) }, Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
                    Mosaico(s.aspecto, s.nombre, 52.dp, Modifier.border(.5.dp, color.borde, ESQUINA_ICONO))
                    Texto(s.nombre, tamano = 12.sp, alinear = TextAlign.Center, alto = 1.25f)
                }
            }
        }
    }
}
