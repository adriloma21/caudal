package com.suscripciones.calendario.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Comparte
import com.suscripciones.calendario.cobros.Formulario
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.cobros.VistaFormulario
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.cobros.monedasDe
import com.suscripciones.calendario.comun.Pulsador
import com.suscripciones.calendario.datos.Nota

/*
 * Las piezas con las que se añade una suscripción. La web tiene este mismo archivo, con las mismas firmas y su propio aspecto.
 */

/** Lo que se busca, dos formas de seguir sin elegir y los servicios. `servicios`: cada uno y si está marcado; null si no se están marcando. `alEntrar` solo lo usa el teclado de la web. */
@Composable
fun ElegirServicio(texto: String, alEscribir: (String) -> Unit, @Suppress("UNUSED_PARAMETER") alEntrar: () -> Unit, varias: Pulsador, propia: Pulsador, servicios: List<Pair<Inicio, Boolean?>>, alElegir: (Inicio) -> Unit, seguir: Pulsador?) = Column(Modifier.fillMaxHeight()) {
    val color = LocalPaleta.current
    Buscar(texto, "Busca un servicio", FRASE, 40, alEscribir)
    LazyVerticalGrid(GridCells.Adaptive((104 * LocalDensity.current.fontScale.coerceIn(1f, 1.5f)).dp), Modifier.weight(1f), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "varias") {
            Opcion(varias, Modifier.hito("varias")) { Box(Modifier.size(44.dp), Alignment.Center) { Icono(varias.icono ?: "lista", color.texto) } }
        }
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "propia") {
            Opcion(propia) { Box(Modifier.size(44.dp).clip(ESQUINA_ICONO).background(color.texto), Alignment.Center) { Icono("mas", color.fondo) } }
        }
        items(servicios, { "${it.first}" }, contentType = { "servicio" }) { (s, marcada) -> Servicio(s, marcada) { alElegir(s) } }
    }
    if (seguir != null) Principal(seguir.texto, Modifier.fillMaxWidth().padding(vertical = 12.dp), seguir.puede, seguir.alTocar)
}
@Composable
private fun Opcion(p: Pulsador, modifier: Modifier = Modifier, icono: @Composable () -> Unit) =
    Row(modifier.fillMaxWidth().tocable(puede = p.puede, alTocar = p.alTocar).alpha(if (p.puede) 1f else .5f).heightIn(min = 54.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { icono(); Texto(p.texto, Modifier.weight(1f), peso = 600, lineas = 2) }
@Composable
private fun Servicio(s: Inicio, marcada: Boolean?, alTocar: () -> Unit) {
    val color = LocalPaleta.current; val fondo = color.vivo(s.aspecto); val tinta = tintaSobre(fondo); val forma = RoundedCornerShape(16.dp)
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f).tocable(rol = if (marcada == null) Role.Button else Role.Checkbox, alTocar = alTocar).semantics { if (marcada != null) selected = marcada }
            .clip(forma).background(fondo).then(if (marcada == true) Modifier.border(3.dp, color.texto, forma) else Modifier),
    ) {
        Column(Modifier.fillMaxSize().padding(12.dp), Arrangement.SpaceBetween) { Logo(s.aspecto, s.nombre, 30.dp, tinta); Texto(s.nombre, tamano = 14.sp, color = tinta, peso = 600, lineas = 2, alto = 1.2f) }
        if (marcada == true) Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(26.dp).clip(CircleShape).background(color.texto), Alignment.Center) { Icono("elegido", color.fondo, lado = 16.dp) }
    }
}

/** Una de varias: de qué servicio es, el botón que la quita y sus campos. */
@Composable
fun Quitable(s: Inicio, alQuitar: () -> Unit, contenido: @Composable () -> Unit) = LocalPaleta.current.let { color ->
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Logo(s.aspecto, s.nombre, 28.dp, color.texto)
            Texto(s.nombre, Modifier.weight(1f), 18.sp, peso = 700, lineas = 1)
            Box(Modifier.tocable(alTocar = alQuitar).size(44.dp).semantics { contentDescription = "Quitar ${s.nombre}" }, Alignment.Center) { Icono("cerrar", color.textoSuave) }
        }
        contenido()
    }
}
/** Campos cortos en la misma línea. */
@Composable
fun Juntos(texto: String = "", contenido: @Composable () -> Unit) =
    Row(Modifier.padding(top = 12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { if (texto.isNotEmpty()) Suave(texto, tamano = 14.sp); contenido() }
/** Una lista que se despliega, sin nombre a la vista. */
@Composable
fun <T> Elegir(nombre: String, opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) = LocalPaleta.current.let { color ->
    Desplegable(nombre, opciones, elegida, alElegir) {
        Row(Modifier.clip(CONTROL).background(color.superficie).heightIn(min = 48.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Texto(opciones.find { it.first == elegida }?.second.orEmpty(), lineas = 1); Icono("desplegar", color.textoSuave, lado = 16.dp)
        }
    }
}

/** De qué suscripción se trata, con su color, y su precio, que se escribe ahí. */
@Composable
fun Precio(f: Formulario, v: VistaFormulario, mal: Boolean, debajo: List<String>, alElegir: (String) -> Unit, alEscribir: (String) -> Unit) {
    val color = LocalPaleta.current; val fondo = color.vivo(f.aspecto); val tinta = tintaSobre(fondo); val comparte = f.comparte != Comparte.NO
    CompositionLocalProvider(LocalPaleta provides color.sobre(tinta)) {
        Column(Modifier.fillMaxWidth().clip(TARJETA).background(fondo).padding(20.dp), Arrangement.spacedBy(8.dp)) {
            Row(Modifier.padding(bottom = 8.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Logo(f.aspecto, f.nombre, 30.dp, tinta); Texto(f.nombre.ifBlank { "Sin nombre" }, tamano = 20.sp, color = tinta, peso = 700, familia = Ancha, lineas = 1, alto = 1.2f)
            }
            ImporteGrande(f.importe, if (comparte) "Precio completo" else "Importe", mal, alEscribir) {
                Desplegable("Moneda", remember(f.moneda) { monedasDe(f) }, f.moneda, alElegir, color = color) {
                    Row(Modifier.heightIn(min = 48.dp), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) { Signo(v.signo); Icono("desplegar", tinta) }
                }
            }
            if (comparte) Texto("Precio completo", color = tinta)
            for (t in debajo) Texto(t, color = tinta)
        }
    }
}
/** Donde se escribe algo de varias líneas. */
@Composable
fun CampoLargo(nombre: String, valor: String, ejemplo: String, maximo: Int, alEscribir: (String) -> Unit) = Column {
    val foco = remember { FocusRequester() }
    Suave(nombre, Modifier.fillMaxWidth().llevaA(foco).padding(top = 12.dp), 14.sp)
    Escribir(valor, nombre, Modifier.fillMaxWidth().focusRequester(foco).padding(top = 8.dp, bottom = 12.dp), ejemplo, maximo = maximo, lineas = 2, alCambiar = alEscribir)
    Raya()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Muestrario(cosas: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit, dibujar: @Composable (T, Boolean) -> Unit) = FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    for ((cosa, nombre) in cosas) Box(Modifier.tocable(rol = Role.RadioButton) { alElegir(cosa) }.semantics { contentDescription = nombre; selected = cosa == elegida }) { dibujar(cosa, cosa == elegida) }
}
@Composable
fun Dibujos(elegido: String?, alElegir: (String) -> Unit) = LocalPaleta.current.let { color ->
    Muestrario<String?>(DIBUJOS, elegido, { if (it != null) alElegir(it) }) { dibujo, si ->
        Box(Modifier.size(46.dp).clip(CONTROL).background(if (si) color.marcador else color.superficie), Alignment.Center) { Icono(dibujo.orEmpty(), if (si) color.sobreMarcador else color.texto, lado = 21.dp) }
    }
}
@Composable
fun Colores(elegido: String, alElegir: (String) -> Unit) = LocalPaleta.current.let { color ->
    Muestrario(COLORES.mapIndexed { i, c -> c to "Color ${i + 1}" }, elegido, alElegir) { c, si ->
        Box(Modifier.size(46.dp).then(if (si) Modifier.border(2.dp, color.texto, CONTROL) else Modifier), Alignment.Center) { Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(colorDe(c))) }
    }
}

/** Lo que ha cambiado en cada versión. */
@Composable
fun Notas(notas: List<Nota>, instalada: String) = Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
    val color = LocalPaleta.current
    notas.forEachIndexed { i, n ->
        if (i > 0) Raya()
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Texto(n.version, Modifier.semantics { heading() }, 22.sp, peso = 700, familia = Ancha)
                if (n.version == instalada) Texto("Tu versión", Modifier.clip(CONTROL).background(color.superficie).padding(12.dp, 2.dp), 14.sp)
            }
            Suave(listOfNotNull(n.titulo, n.dia?.let(::fechaCompleta)).joinToString(" · "), Modifier.padding(top = 4.dp), 14.sp)
            for ((clase, lineas) in n.cambios) Column(Modifier.padding(top = 16.dp), Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Icono(clase.icono, color.textoSuave, lado = 16.dp); Texto(clase.nombre, tamano = 14.sp, peso = 600) }
                for (l in lineas) Texto(l, Modifier.padding(start = 24.dp))
            }
        }
    }
}
