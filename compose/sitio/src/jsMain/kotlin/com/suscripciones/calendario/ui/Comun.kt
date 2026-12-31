package com.suscripciones.calendario.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.sitio.Icono
import java.time.LocalTime
import kotlinx.browser.window
import kotlinx.coroutines.awaitAnimationFrame
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.onSubmit
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.HTMLElement

/*
 * Las piezas con las que se escriben las pantallas de `comun`, que son las mismas en el móvil y en la web.
 * El móvil tiene este mismo archivo, con las mismas firmas y su propio aspecto.
 */

@Composable
private fun Letra(texto: String, vararg clases: String, vivo: Boolean = false) = Div({ classes(*clases); if (vivo) attr("aria-live", "polite") }) { Text(texto) }

/** Una explicación; null, ninguna. `vivo`: el lector de pantalla la dice en cuanto cambia. */
@Composable
fun Pista(texto: String?, vivo: Boolean = false) { if (texto != null) Letra(texto, "suave", "menor", vivo = vivo) }
/** Lo primero que se lee en una hoja. */
@Composable
fun Parrafo(texto: String, vivo: Boolean = false) = Letra(texto, vivo = vivo)
@Composable
fun Subtitulo(texto: String) = H3 { Text(texto) }
@Composable
fun Fallo(texto: String?) { if (texto != null) Div({ classes("mal", "menor"); attr("role", "alert") }) { Text(texto) } }
/** Un dato y lo que lo explica, leídos juntos. */
@Composable
fun Doble(texto: String, detalle: String, vivo: Boolean = false, mal: Boolean = false) = Div({ if (vivo) attr("aria-live", "polite") }) { Letra(texto, "fuerte"); Letra(detalle, if (mal) "mal" else "suave", "menor") }
/** Un nombre pequeño y, debajo, lo que importa. */
@Composable
fun Grupo(nombre: String, texto: String) = Div { Letra(nombre, "suave", "menor"); Letra(texto, "fuerte", "notas") }

@Composable
private fun Pulsable(clases: List<String>, puede: Boolean, alTocar: () -> Unit, contenido: @Composable () -> Unit) = Button({
    classes(clases); type(ButtonType.Button); if (!puede) attr("disabled", ""); onClick { it.stopPropagation(); alTocar() }
}) { contenido() }

@Composable
fun Botones(contenido: @Composable () -> Unit) = Div({ classes("fila", "botones") }) { contenido() }
@Composable
fun Boton(texto: String, puede: Boolean = true, alTocar: () -> Unit) = Pulsable(listOf("boton"), puede, alTocar) { Text(texto) }
/** El que más se espera de los que hay a la vista. */
@Composable
fun BotonFuerte(texto: String, puede: Boolean = true, alTocar: () -> Unit) = Pulsable(listOf("boton", "negro"), puede, alTocar) { Text(texto) }
@Composable
fun Enlace(texto: String, puede: Boolean = true, alTocar: () -> Unit) = Div { Pulsable(listOf("enlace"), puede, alTocar) { Text(texto) } }
/** El botón grande que cierra una pantalla. */
@Composable
fun Principal(texto: String, puede: Boolean = true, alTocar: () -> Unit) = Pulsable(listOf("boton", "negro", "guardar"), puede, alTocar) { Text(texto) }

/** Una de las dos cosas entre las que hay que elegir. */
@Composable
fun Eleccion(titulo: String, detalle: String, puede: Boolean, alTocar: () -> Unit) =
    Pulsable(listOf("eleccion"), puede, alTocar) { Span({ classes("fuerte") }) { Text(titulo) }; Span({ classes("suave", "menor") }) { Text(detalle) } }
/** Una línea de una lista que lleva a otra parte. */
@Composable
fun Fila(titulo: String, detalle: String, puede: Boolean, alTocar: () -> Unit) = Pulsable(listOf("linea", "version"), puede, alTocar) {
    Span({ classes("linea-texto") }) { Span({ classes("fuerte") }) { Text(titulo) }; Span({ classes("suave", "menor") }) { Text(detalle) } }
    Icono("seguir", 16)
}
/** Una línea de Ajustes: qué es y cómo está. `clave`: por la que la señala el tour. `mal`: hay algo que arreglar. */
@Composable
fun LineaDeAjustes(titulo: String, clave: String? = null, estado: String = "", mal: Boolean = false, alTocar: () -> Unit) = Pulsable(listOfNotNull("linea", clave?.let { "de-$it" }), true, alTocar) {
    Span({ classes("linea-texto", "fuerte") }) { Text(titulo) }
    if (estado.isNotEmpty()) Span({ classes(if (mal) "mal" else "suave") }) { Text(estado) }
    Icono("seguir", 16)
}
@Composable
fun GrupoDeAjustes(titulo: String?, lineas: @Composable () -> Unit) = Section({ classes("grupo") }) { if (titulo != null) H2 { Text(titulo) }; lineas() }
/** Las líneas de una lista, seguidas. */
@Composable
fun Filas(contenido: @Composable () -> Unit) = Div { contenido() }
/** Botones redondeados de los que se elige uno. */
@Composable
fun <T> Opciones(opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) = Div({ classes("chips") }) {
    for ((valor, nombre) in opciones) Button({
        classes("chip"); if (valor == elegida) classes("si"); type(ButtonType.Button); attr("aria-pressed", "${valor == elegida}"); onClick { alElegir(valor) }
    }) { Text(nombre) }
}

/** Pregunta en el sitio antes de algo que no se puede deshacer. */
@Composable
fun Confirmar(texto: String, si: String, no: String = "Conservar", puede: Boolean = true, alNo: () -> Unit, alSi: () -> Unit) = Div({ classes("borrar"); attr("role", "alert") }) {
    Span { Text(texto) }
    Div({ classes("fila", "fin") }) { Boton(no, puede, alNo); Pulsable(listOf("boton", "peligro"), puede, alSi) { Text(si) } }
}
/** Algo importante que se dice antes de seguir. */
@Composable
fun Ojo(titulo: String, texto: String) = Div({ classes("borrar", "fijo") }) { Span({ classes("fuerte") }) { Text(titulo) }; Span { Text(texto) } }

/** Campos y el botón que los manda. Si algo falla, se va al primer fallo. */
@Composable
fun Formulario(boton: String, puede: Boolean = true, alMandar: () -> Unit, campos: @Composable () -> Unit) {
    var intentos by remember { mutableStateOf(0) }; val aqui = remember { arrayOfNulls<HTMLElement>(1) }
    // los fallos se pintan después de mandarlo
    LaunchedEffect(intentos) { if (intentos > 0) { window.awaitAnimationFrame(); window.awaitAnimationFrame(); aqui[0]?.querySelector("[role=alert]")?.asDynamic()?.scrollIntoView(js("({ block: 'center' })")) } }
    Form(attrs = {
        classes("formulario"); attr("novalidate", ""); onSubmit { it.preventDefault(); intentos++; alMandar() }
        ref { e ->
            aqui[0] = e
            // con el dedo sacaría el teclado encima de lo que se viene a leer
            if (window.matchMedia("(pointer: fine)").matches) e.querySelector(".importe input")?.asDynamic()?.focus(js("({ preventScroll: true })"))
            onDispose { aqui[0] = null }
        }
    }) {
        campos()
        Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit); if (!puede) attr("disabled", "") }) { Text(boton) }
    }
}
/** Lo escrito en un campo. Se lee al momento: la pantalla puede ir un paso por detrás. */
class Escrito { var texto by mutableStateOf(""); fun vaciar() { texto = "" } }
/** Donde se escribe una contraseña. `alAcabar` solo lo usa el teclado del móvil: aquí Intro manda el formulario. */
@Composable
fun Secreto(nombre: String, escrito: Escrito, ver: Boolean, mal: Boolean, nueva: Boolean, @Suppress("UNUSED_PARAMETER") alAcabar: (() -> Unit)?) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    Input(if (ver) InputType.Text else InputType.Password) {
        value(escrito.texto); attr("autocomplete", if (nueva) "new-password" else "current-password"); attr("autocapitalize", "none"); attr("spellcheck", "false")
        if (mal) attr("aria-invalid", "true"); onInput { escrito.texto = it.value }
    }
}
@Composable
fun CampoHora(nombre: String, hora: LocalTime, alElegir: (LocalTime) -> Unit) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    Input(InputType.Time) { value(hora.toString().take(5)); onInput { e -> runCatching { LocalTime.parse(e.value) }.getOrNull()?.let(alElegir) } }
}
