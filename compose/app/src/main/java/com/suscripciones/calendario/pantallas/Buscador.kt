package com.suscripciones.calendario.pantallas

import com.suscripciones.calendario.ui.hito
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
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
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.SERVICIOS
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.buscarServicios
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.vivo

/**
 * El primer paso de una nueva: elegir el servicio o crear una propia. Con `marcadas` (no es null) se marcan varias
 * y luego se les pone el importe y el día a todas de una vez.
 */
@Composable
fun Buscador(marcadas: List<Inicio>?, alElegirVarias: (Boolean) -> Unit, alMarcar: (Inicio) -> Unit, alSeguir: () -> Unit, alElegir: (Inicio) -> Unit) {
    var texto by rememberSaveable { mutableStateOf("") }; val color = LocalPaleta.current; val hallados = remember(texto) { buscarServicios(texto) }
    // ocupa siempre lo mismo: la hoja no sube y baja según lo que se encuentre
    Column(Modifier.fillMaxHeight()) {
        Row(Modifier.fillMaxWidth().clip(CONTROL).background(color.superficie).heightIn(min = 54.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Icono("buscar", color.textoSuave, lado = 19.dp); Escribir(texto, "Busca un servicio", Modifier.weight(1f).padding(vertical = 12.dp), "Busca un servicio") { texto = it }
        }
        val varias = marcadas != null
        LazyVerticalGrid(GridCells.Adaptive((104 * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).dp), Modifier.weight(1f), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "varias") {
                Row(Modifier.fillMaxWidth().hito("varias").tocable { alElegirVarias(!varias) }.heightIn(min = 48.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp), Alignment.Center) { Icono(if (varias) "cerrar" else "lista", color.texto) }
                    Texto(if (varias) "Volver a elegir de una en una" else "Añadir varias de golpe", Modifier.weight(1f), peso = 600, lineas = 2)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, contentType = "propia") {
                val nombre = texto.trim(); val propia = Inicio(nombre, Categoria.OTROS, Aspecto(dibujo = "card", color = COLORES[0]))
                // sin nombre no se puede marcar: en la lista de varias no habría dónde ponérselo
                val puede = !varias || nombre.isNotEmpty()
                Row(Modifier.fillMaxWidth().tocable(puede = puede) { if (varias) { crearPropia(marcadas.orEmpty(), propia, alMarcar); texto = "" } else alElegir(propia) }.alpha(if (puede) 1f else .5f).heightIn(min = 62.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(ESQUINA_ICONO).background(color.texto), Alignment.Center) { Icono("mas", color.fondo) }
                    Texto(if (nombre.isNotEmpty()) "Crear «$nombre»" else if (varias) "Para una propia, escribe su nombre arriba" else "Crear una propia", Modifier.weight(1f), peso = 600, lineas = 2)
                    if (!varias) Icono("seguir", color.textoSuave)
                }
            }
            // las propias ya marcadas no están entre los servicios: van delante, para verlas y poder quitarlas
            val propias = propiasDe(marcadas.orEmpty())
            items(propias, { "propia:${it.nombre}" }, contentType = { "servicio" }) { s -> Ficha(s, true) { alMarcar(s) } }
            items(hallados, { it.nombre }, contentType = { "servicio" }) { s -> Ficha(s, marcadas?.contains(s)) { if (varias) alMarcar(s) else alElegir(s) } }
        }
        if (marcadas != null) Principal(if (marcadas.isEmpty()) "Toca las que tengas" else "Seguir con ${marcadas.size}", Modifier.fillMaxWidth().padding(vertical = 12.dp), puede = marcadas.isNotEmpty(), alTocar = alSeguir)
    }
}

/** «Crear» añade la escrita a las marcadas; para quitarla está su casilla. */
internal fun crearPropia(marcadas: List<Inicio>, propia: Inicio, alMarcar: (Inicio) -> Unit) { if (propia !in marcadas) alMarcar(propia) }

/** Las escritas a mano, que no están entre los servicios. */
internal fun propiasDe(marcadas: List<Inicio>): List<Inicio> = marcadas.filter { it !in SERVICIOS }

/** Un servicio. `marcada`: null si no se están marcando. */
@Composable
private fun Ficha(s: Inicio, marcada: Boolean?, alTocar: () -> Unit) {
    val color = LocalPaleta.current; val fondo = color.vivo(s.aspecto); val tinta = tintaSobre(fondo)
    Box(Modifier.fillMaxWidth().aspectRatio(1f).tocable(rol = if (marcada == null) Role.Button else Role.Checkbox, alTocar = alTocar).then(if (marcada == null) Modifier else Modifier.semantics { selected = marcada }).clip(RoundedCornerShape(16.dp)).background(fondo).then(if (marcada == true) Modifier.border(3.dp, color.texto, RoundedCornerShape(16.dp)) else Modifier)) {
        Column(Modifier.fillMaxSize().padding(12.dp), Arrangement.SpaceBetween) {
            Logo(s.aspecto, s.nombre, 30.dp, tinta); Texto(s.nombre, tamano = 14.sp, color = tinta, peso = 600, lineas = 2, alto = 1.2f)
        }
        if (marcada == true) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).clip(CircleShape).background(color.texto), Alignment.Center) { Icono("elegido", color.fondo, lado = 16.dp) }
    }
}
