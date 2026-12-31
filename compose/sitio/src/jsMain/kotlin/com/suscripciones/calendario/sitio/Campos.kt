package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.ModeloPatrimonio
import com.suscripciones.calendario.pantallas.patrimonio.TAPADO
import org.jetbrains.compose.web.attributes.type
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.pantallas.patrimonio.sentido
import com.suscripciones.calendario.pantallas.patrimonio.textoVariacion
import com.suscripciones.calendario.pantallas.patrimonio.variacionLeida
import java.time.LocalDate
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Option
import org.jetbrains.compose.web.dom.Select
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/* Las piezas de los formularios y de las hojas. */

@Composable
fun <T> Opciones(opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) = Div({ classes("chips") }) {
    for ((valor, nombre) in opciones) Button({
        classes("chip"); if (valor == elegida) classes("si"); type(ButtonType.Button); attr("aria-pressed", "${valor == elegida}")
        onClick { alElegir(valor) }
    }) { Text(nombre) }
}

@Composable
fun <T> Elegir(nombre: String, opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) = key(elegida, opciones.size) {
    Select({ attr("aria-label", nombre); onChange { e -> e.value?.toIntOrNull()?.let { alElegir(opciones[it].first) } } }) {
        // sin nada elegido, que no parezca elegida la primera
        if (opciones.none { it.first == elegida }) Option("-1", { attr("selected", ""); attr("disabled", "") }) { Text("Elegir") }
        opciones.forEachIndexed { i, (valor, texto) -> Option("$i", { if (valor == elegida) attr("selected", "") }) { Text(texto) } }
    }
}

@Composable
fun <T> CampoElegir(nombre: String, opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    Elegir(nombre, opciones, elegida, alElegir)
}

@Composable
fun Campo(nombre: String, valor: String, ejemplo: String = "", mal: Boolean = false, maximo: Int = 60, teclado: String? = null, alEscribir: (String) -> Unit) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    Input(InputType.Text) {
        value(valor); placeholder(ejemplo); attr("maxlength", "$maximo"); attr("autocomplete", "off"); if (teclado != null) attr("inputmode", teclado)
        if (mal) attr("aria-invalid", "true"); onInput { alEscribir(it.value) }
    }
}

@Composable
fun CampoDia(nombre: String, dia: LocalDate?, rango: ClosedRange<LocalDate>, alElegir: (LocalDate) -> Unit) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    Input(InputType.Date) {
        value(dia?.toString().orEmpty()); attr("min", rango.start.toString()); attr("max", rango.endInclusive.toString())
        onInput { e -> runCatching { LocalDate.parse(e.value) }.getOrNull()?.takeIf { it in rango }?.let(alElegir) }
    }
}

/** La cantidad que se viene a escribir, en grande. */
@Composable
fun ImporteGrande(valor: String, etiqueta: String, mal: Boolean, alEscribir: (String) -> Unit, signo: String = "€", foco: Boolean = false) = Div({ classes("importe", "suelto") }) {
    Input(InputType.Text) {
        value(valor); placeholder("0,00"); attr("inputmode", "decimal"); attr("maxlength", "16"); attr("autocomplete", "off"); attr("aria-label", etiqueta)
        if (mal) attr("aria-invalid", "true"); onInput { alEscribir(it.value) }
        if (foco) ref { it.focus(); onDispose { } }
    }
    Span({ classes("signo") }) { Text(signo) }
}

/*
 * Con los importes ocultos, lo que hay guardado no se enseña ni se cambia: una casilla vacía parecería un cero.
 * En su sitio van los puntos y el botón para volver a mostrarlos.
 */
@Composable
fun ImporteOculto(debajo: String) = Div({ classes("importe-oculto") }) {
    Span({ classes("puntos"); attr("role", "img"); attr("aria-label", "Importe oculto") }) { Text(TAPADO) }
    Span({ classes("suave") }) { Text(debajo) }
}

@Composable
fun MostrarImportes(p: ModeloPatrimonio) = Principal("Mostrar los importes") { p.tapar(false) }

@Composable
fun Mal(texto: String?) { if (texto != null) Div({ classes("mal", "menor"); attr("role", "alert") }) { Text(texto) } }
@Composable
fun Pista(texto: String?) { if (texto != null) Div({ classes("suave", "menor") }) { Text(texto) } }

/** El botón que cierra un formulario. */
@Composable
fun Principal(texto: String, puede: Boolean = true, alTocar: () -> Unit) = Button({
    classes("boton", "negro", "guardar"); type(ButtonType.Button); if (!puede) attr("disabled", ""); onClick { alTocar() }
}) { Text(texto) }

/** Pregunta en el sitio antes de algo que no se puede deshacer. */
@Composable
fun Confirmar(texto: String, si: String, alNo: () -> Unit, alSi: () -> Unit) = Div({ classes("borrar"); attr("role", "alert") }) {
    Span { Text(texto) }
    Div({ classes("fila", "fin") }) {
        Boton(alTocar = alNo) { Text("Conservar") }
        Boton("boton peligro", alTocar = alSi) { Text(si) }
    }
}

/** El enlace que borra algo, con su pregunta. */
@Composable
fun Borrable(texto: String, pregunta: String, si: String = texto, alBorrar: () -> Unit) {
    var seguro by remember { mutableStateOf(false) }
    if (seguro) Confirmar(pregunta, si, { seguro = false }) { seguro = false; alBorrar() }
    else Boton("enlace mal centro-boton", alTocar = { seguro = true }) { Icono("borrar", 16); Text(texto) }
}

@Composable
fun Dato(nombre: String, valor: String, detalle: String? = null) = Div({ classes("dato") }) {
    Span({ classes("linea-texto") }) { Span({ classes("suave") }) { Text(nombre) }; if (detalle != null) Span({ classes("suave", "menor", "lineas") }) { Text(detalle) } }
    Span({ classes("fuerte", "monto") }) { Text(valor) }
}

/** Una línea que lleva a otro sitio. */
@Composable
fun Ir(icono: String, titulo: String, detalle: String, alTocar: () -> Unit) = Boton("ir", alTocar = alTocar) {
    Span({ classes("insignia", "negra", "chica") }) { Icono(icono, 17) }
    Span({ classes("linea-texto") }) { Span({ classes("fuerte") }) { Text(titulo) }; Span({ classes("suave", "menor") }) { Text(detalle) } }
    Icono("seguir", 16)
}

/** Lo que se gana o se pierde, con su flecha y su signo: el color solo no basta. */
@Composable
fun Variacion(centimos: Long?, parte: Double?, tapado: Boolean, cuando: String = "", clases: String = "fuerte") {
    val s = sentido(centimos, parte)
    Span({ classes("variacion", *clases.split(' ').toTypedArray()); if (s < 0) classes("mal"); attr("aria-label", "${variacionLeida(centimos, parte, tapado)} $cuando".trim()) }) {
        if (s != 0) Icono(if (s > 0) "sube" else "cae", 16, 2.5)
        Span { Text("${textoVariacion(centimos, parte, tapado)} $cuando".trim()) }
    }
}
