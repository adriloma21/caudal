package com.suscripciones.calendario.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.AnoDeUna
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Barra
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.comun.Pulsador
import com.suscripciones.calendario.comun.Realce
import com.suscripciones.calendario.sitio.Boton
import com.suscripciones.calendario.sitio.Icono
import com.suscripciones.calendario.sitio.Insignia
import com.suscripciones.calendario.sitio.tonoDe
import com.suscripciones.calendario.web.abrirFuera
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/*
 * Las piezas de Cuotas. El móvil tiene este mismo archivo, con las mismas firmas y su propio aspecto.
 */

/** Lo primero de una hoja, que se dice al cambiar. `sub`: con su logo al lado. */
@Composable
fun Encabezado(texto: String, sub: Suscripcion? = null) = Div({ classes("fila", "encabezado"); attr("aria-live", "polite") }) {
    if (sub != null) Insignia(sub.aspecto, sub.nombre, 52)
    H2 { Text(texto) }
}
@Composable
fun Cifra(cifra: String, debajo: String? = null, encima: String? = null) = Div {
    Pista(encima)
    Span({ classes("cifra", "media") }) { Text(cifra) }
    if (debajo != null) Div({ classes("suave") }) { Text(debajo) }
}
@Composable
fun Tarjeta(contenido: @Composable () -> Unit) = Div({ classes("ahorro") }) { contenido() }

/* ── botones ── */

/** Las respuestas a una pregunta, una debajo de otra. */
@Composable
fun Apilados(contenido: @Composable () -> Unit) = Div({ classes("apilado") }) { contenido() }
@Composable
fun BotonAncho(texto: String, alTocar: () -> Unit) = Boton(texto, alTocar = alTocar)
/** Uno de muchos, corto. `leido`: cómo se dice en voz alta. */
@Composable
fun Chip(texto: String, leido: String, alTocar: () -> Unit) = Boton("chip", leido, alTocar) { Text(texto) }
/** Botones igual de anchos. */
@Composable
fun Mitades(botones: List<Pulsador>) { if (botones.isNotEmpty()) Div({ classes("pedir") }) { for (b in botones) Boton(if (b.fuerte) "boton negro" else "boton", alTocar = b.alTocar) { Text(b.texto) } } }
/** Lo que se puede hacer con lo que se está viendo. */
@Composable
fun Acciones(acciones: List<Pulsador>) = Div({ classes("acciones") }) {
    for (a in acciones) Boton("accion", alTocar = a.alTocar) { if (a.icono != null) Icono(a.icono, 18, 1.75); Span { Text(a.texto) } }
}
@Composable
fun AbrirWeb(texto: String, web: String) = Boton("boton entre", alTocar = { abrirFuera(web) }) { Span { Text(texto) }; Icono("fuera", 16) }

/* ── filas ── */

private fun ancho(parte: Float) = "${(parte * 100).toInt()}%"

/** Una suscripción en una lista. `barra`: cuánto pesa respecto a la mayor, de 0 a 1. */
@Composable
fun FilaDe(sub: Suscripcion, debajo: List<String>, derecha: String, detalle: String = "", barra: Float? = null, apagada: Boolean = false, alTocar: () -> Unit) =
    Boton(if (apagada) "renglon de-sub pagado" else "renglon de-sub", alTocar = alTocar) {
        Insignia(sub.aspecto, sub.nombre)
        Span({ classes("renglon-texto") }) {
            Span({ classes("nombre") }) { Text(sub.nombre) }
            for (t in debajo) Span({ classes("suave", "menor") }) { Text(t) }
            if (barra != null) Span({ classes("peso"); style { property("width", ancho(barra)); property("background", tonoDe(sub.aspecto).fondo) } })
        }
        Span({ classes("renglon-fin") }) { Span({ classes("monto") }) { Text(derecha) }; Span({ classes("suave", "menor") }) { Text(detalle) } }
    }
/** Un dato y lo que se puede hacer con él. */
@Composable
fun LineaCon(botones: List<Pulsador>, contenido: @Composable () -> Unit) = Div({ classes("linea") }) {
    Span({ classes("linea-texto") }) { contenido() }
    for (b in botones) Boton("boton chico", alTocar = b.alTocar) { Text(b.texto) }
}
/** Alguien con quien se comparte. `debe`: null si está al día. */
@Composable
fun Persona(nombre: String, debe: String?, detalle: String?, contenido: @Composable () -> Unit) = Div({ classes("persona") }) {
    Div({ attr("aria-live", "polite") }) {
        Div({ classes("fila", "entre") }) { Span({ classes("fuerte", "quien") }) { Text(nombre) }; Span({ classes(if (debe != null) "monto" else "suave") }) { Text(debe ?: "Al día") } }
        Pista(detalle)
    }
    contenido()
}
/** Una línea que enseña algo más al tocarla. */
@Composable
fun Plegable(icono: String, titulo: String, detalle: String, contenido: @Composable () -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Acceso(icono, titulo, detalle, if (abierto) "desplegar" else "seguir") { abierto = !abierto }
    if (abierto) contenido()
}
/** Una línea que abre otra pantalla. */
@Composable
fun Acceso(icono: String, titulo: String, debajo: String, flecha: String = "seguir", alTocar: () -> Unit) = Boton("plegable", alTocar = alTocar) {
    Icono(icono, 22)
    Span({ classes("linea-texto") }) { Span({ classes("fuerte") }) { Text(titulo) }; Span({ classes("suave", "menor") }) { Text(debajo) } }
    Icono(flecha, 16)
}

/* ── barras ── */

/** Un nombre, su valor y una barra según lo que pesa. */
@Composable
fun BarraCon(nombre: String, valor: String, parte: Float, realce: Realce = Realce.NORMAL, debajo: List<String> = emptyList()) = Div({ classes("barra"); if (realce == Realce.FUERTE) classes("si") }) {
    Span({ classes("fila", "entre") }) { Span { Text(nombre) }; Span { Text(valor) } }
    if (parte > 0) Span({ classes("raya"); if (realce == Realce.FLOJO) classes("floja"); style { property("width", ancho(parte)) } })
    for (d in debajo) Span({ classes("suave", "bajo") }) { Text(d) }
}
/** Los meses de un año, en columnas. Al tocar uno se elige, y al volver a tocarlo se ve otra vez el año. */
@Composable
fun Meses(barras: List<Barra>, maximo: String, elegido: Int?, alElegir: (Int?) -> Unit) {
    Pista(maximo)
    Div({ classes("columnas") }) {
        for (b in barras) Boton(when (elegido) { null -> "columna"; b.mes -> "columna si"; else -> "columna floja" }, b.texto, { if (b.llego) alElegir(b.mes.takeIf { it != elegido }) }) {
            Span({ classes("hueco-columna") }) { Span({ style { property("height", ancho(b.lleno)) } }) }
            Span { Text(b.letra) }
        }
    }
    if (elegido != null) Enlace("Ver todo el año") { alElegir(null) }
}
/** Los doce meses: lleno si se pagó, con borde rojo si falló y gris si no hay nada o está por llegar. */
@Composable
fun DoceMeses(ano: AnoDeUna, aspecto: Aspecto) = Div({ classes("doce"); attr("role", "img"); attr("aria-label", ano.leido) }) {
    for (c in ano.casillas) Div {
        Div({ classes("casilla"); if (c.estado == Estado.PAGADO) style { property("background", tonoDe(aspecto).fondo) }; if (c.estado == Estado.FALLIDO) classes("fallo") })
        Span { Text(c.letra) }
    }
}
