package com.suscripciones.calendario.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.suscripciones.calendario.cobros.Comparte
import com.suscripciones.calendario.cobros.Formulario
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.cobros.VistaFormulario
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.cobros.monedasDe
import com.suscripciones.calendario.comun.Pulsador
import com.suscripciones.calendario.datos.Nota
import com.suscripciones.calendario.datos.texto
import com.suscripciones.calendario.sitio.Boton
import com.suscripciones.calendario.sitio.Icono
import com.suscripciones.calendario.sitio.Logo
import com.suscripciones.calendario.sitio.importe
import com.suscripciones.calendario.sitio.tonoDe
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.onSubmit
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.TextArea

/*
 * Las piezas con las que se añade una suscripción. El móvil tiene este mismo archivo, con las mismas firmas y su propio aspecto.
 */

/** Lo que se busca, dos formas de seguir sin elegir y los servicios. `servicios`: cada uno y si está marcado; null si no se están marcando. */
@Composable
fun ElegirServicio(texto: String, alEscribir: (String) -> Unit, alEntrar: () -> Unit, varias: Pulsador, propia: Pulsador, servicios: List<Pair<Inicio, Boolean?>>, alElegir: (Inicio) -> Unit, seguir: Pulsador?) =
    Form(attrs = { classes("buscador"); onSubmit { it.preventDefault(); alEntrar() } }) {
        Div({ classes("filtro", "grande") }) {
            Icono("buscar", 18)
            Input(InputType.Text) { value(texto); placeholder("Busca un servicio"); attr("aria-label", "Busca un servicio"); onInput { alEscribir(it.value) }; ref { it.focus(); onDispose { } } }
        }
        Hito("varias") { Opcion(varias) { Span({ classes("insignia", "de-varias") }) { Icono(varias.icono ?: "lista", 20) } } }
        Opcion(propia) { Span({ classes("insignia", "negra") }) { Icono("mas", 20, 2.5) } }
        Div({ classes("servicios") }) { for ((s, marcada) in servicios) key("$s") { Servicio(s, marcada) { alElegir(s) } } }
        if (seguir != null) Button({ classes("boton", "negro", "seguir-varias"); type(ButtonType.Button); if (!seguir.puede) attr("disabled", ""); onClick { seguir.alTocar() } }) { Text(seguir.texto) }
    }
@Composable
private fun Opcion(p: Pulsador, icono: @Composable () -> Unit) =
    Button({ classes("propia"); type(ButtonType.Button); onClick { p.alTocar() }; if (!p.puede) attr("disabled", "") }) { icono(); Span { Text(p.texto) } }
@Composable
private fun Servicio(s: Inicio, marcada: Boolean?, alTocar: () -> Unit) = tonoDe(s.aspecto).let { tono ->
    Button({
        classes("servicio"); type(ButtonType.Button); style { property("background", tono.fondo); property("color", tono.tinta) }; onClick { alTocar() }
        if (marcada != null) { attr("role", "checkbox"); attr("aria-checked", "$marcada") }
    }) {
        Logo(s.aspecto, s.nombre, 28); Span { Text(s.nombre) }
        if (marcada == true) Span({ classes("elegida"); attr("aria-hidden", "true") }) { Icono("elegido", 16, 2.5) }
    }
}

/** Una de varias: de qué servicio es, el botón que la quita y sus campos. */
@Composable
fun Quitable(s: Inicio, alQuitar: () -> Unit, contenido: @Composable () -> Unit) = Div({ classes("rapida") }) {
    Div({ classes("fila") }) {
        Logo(s.aspecto, s.nombre, 28)
        Span({ classes("fuerte", "nombre-rapida") }) { Text(s.nombre) }
        Boton("icono-boton", "Quitar ${s.nombre}", alQuitar) { Icono("cerrar", 18, 2.25) }
    }
    contenido()
}
/** Campos cortos en la misma línea. */
@Composable
fun Juntos(texto: String = "", contenido: @Composable () -> Unit) = Div({ classes("fila", "corta") }) { if (texto.isNotEmpty()) Span({ classes("suave") }) { Text(texto) }; contenido() }

/** De qué suscripción se trata, con su color, y su precio, que se escribe ahí. */
@Composable
fun Precio(f: Formulario, @Suppress("UNUSED_PARAMETER") v: VistaFormulario, mal: Boolean, debajo: List<String>, alElegir: (String) -> Unit, alEscribir: (String) -> Unit) {
    val tono = tonoDe(f.aspecto); val comparte = f.comparte != Comparte.NO
    Div({ classes("muestra"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
        Span({ classes("fila") }) { Logo(f.aspecto, f.nombre, 24); Text(f.nombre.ifBlank { "Sin nombre" }) }
        Div({ classes("importe") }) { Linea(f.importe, "0,00", 16, "decimal", mal, if (comparte) "Precio completo" else "Importe", alEscribir = alEscribir); Elegir("Moneda", monedasDe(f), f.moneda, alElegir) }
        if (comparte) Div { Text("Precio completo") }
        for (t in debajo) Div { Text(t) }
    }
}
/** Donde se escribe algo de varias líneas. */
@Composable
fun CampoLargo(nombre: String, valor: String, ejemplo: String, maximo: Int, alEscribir: (String) -> Unit) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    TextArea(valor) { placeholder(ejemplo); attr("maxlength", "$maximo"); attr("rows", "2"); onInput { alEscribir(it.value) } }
}

@Composable
fun Dibujos(elegido: String?, alElegir: (String) -> Unit) = Div({ classes("iconos") }) {
    for ((dibujo, nombre) in DIBUJOS) Boton(if (dibujo == elegido) "icono-opcion si" else "icono-opcion", nombre, { alElegir(dibujo) }) { Icono(dibujo, 20) }
}
@Composable
fun Colores(elegido: String, alElegir: (String) -> Unit) = Div({ classes("iconos") }) {
    COLORES.forEachIndexed { i, c -> Button({ classes("color"); if (c == elegido) classes("si"); type(ButtonType.Button); attr("aria-label", "Color ${i + 1}"); style { property("background", c) }; onClick { alElegir(c) } }) }
}

/** Lo que ha cambiado en cada versión. */
@Composable
fun Notas(notas: List<Nota>, instalada: String) {
    for (n in notas) Div({ classes("nota-version") }) {
        Div({ classes("fila") }) {
            H2 { Text(n.version) }
            if (n.version == instalada) Span({ classes("marca-tuya") }) { Text("Tu versión") }
        }
        Div({ classes("suave", "menor") }) { Text(listOfNotNull(n.titulo, n.dia?.let(::fechaCompleta)).joinToString(" · ")) }
        for ((clase, lineas) in n.cambios) Div({ classes("cambios") }) {
            Div({ classes("fila", "suave", "fuerte", "menor") }) { Icono(clase.icono, 16); Span { Text(clase.nombre) } }
            for (l in lineas) Div({ classes("cambio") }) { Text(l) }
        }
    }
}
