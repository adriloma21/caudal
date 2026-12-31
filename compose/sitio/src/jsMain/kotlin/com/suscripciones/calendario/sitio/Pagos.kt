package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.enDivisa
import com.suscripciones.calendario.cobros.filaDe
import com.suscripciones.calendario.cobros.pagoYo
import com.suscripciones.calendario.cobros.salidas
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/* Como pantallas/Pagos.kt del móvil: al cambiar una, cambiar la otra. */

/** Qué se paga con cada tarjeta o cuenta, y cuánto saldrá de cada una en los próximos días. */
@Composable
fun Pagos(m: Modelo) = Div({ classes("pagos") }) {
    val subs = m.datos.subs; val hoy = m.hoy
    val grupos = remember(subs, hoy) { salidas(subs, hoy) }
    if (grupos.isEmpty()) { Div({ classes("suave") }) { Text("No hay ninguna suscripción por cobrar.") }; return@Div }
    Div {
        Span({ classes("cifra", "media") }) { Text(dinero(grupos.sumOf { it.total })) }
        Div({ classes("suave") }) { Text("salen en los próximos 30 días") }
    }
    if (grupos.all { it.nombre == null }) Div({ classes("suave", "menor") }) { Text("Aún no has dicho con qué pagas ninguna. Toca una, pulsa Editar y rellena «Se paga con».") }
    for (g in grupos) Div({ classes("salida") }) {
        Div({ classes("fila", "entre") }) { H3 { Text(g.nombre ?: "Sin indicar") }; Span({ classes("monto") }) { Text(dinero(g.total)) } }
        for (l in g.lineas) {
            val f = filaDe(l.sub, hoy)
            // si la pagas tú, lo que sale es el recibo entero
            val entero = l.sub.tramo.reparto?.takeIf { l.sub.pagoYo }
            val cuanto = entero?.let { r -> l.sub.tramo.divisa?.let { enDivisa(it.total ?: it.centimos, it.codigo) } ?: dinero(r.total) } ?: f.precio
            RenglonDeSub(f.sub, f.cuando, cuanto, f.detalle, f.apagada) { m.encima(Abierta.Detalle(f.sub.id)) }
        }
    }
    val (tuyas, ajenas) = grupos.flatMap { g -> g.lineas.map { it.sub } }.filter { it.tramo.reparto != null }.partition { it.pagoYo }
    if (tuyas.isNotEmpty()) Div({ classes("suave", "menor") }) { Text("En las compartidas que pagas tú cuenta el recibo entero: los demás te devuelven su parte después.") }
    if (ajenas.isNotEmpty()) Div({ classes("suave", "menor") }) { Text("De ${if (tuyas.isEmpty()) "las" else "las demás"} que compartes cuenta solo tu parte.") }
}

/** Una suscripción en una de estas listas, como su fila en el móvil. */
@Composable
internal fun RenglonDeSub(sub: Suscripcion, linea: String?, cuanto: String, detalle: String, apagada: Boolean = false, alTocar: () -> Unit) =
    Boton(if (apagada) "renglon de-sub pagado" else "renglon de-sub", alTocar = alTocar) {
        Insignia(sub.aspecto, sub.nombre, 34)
        Span({ classes("renglon-texto") }) {
            Span({ classes("nombre") }) { Text(sub.nombre) }
            if (linea != null) Span({ classes("suave", "menor") }) { Text(linea) }
        }
        Span({ classes("renglon-fin") }) { Span({ classes("monto") }) { Text(cuanto) }; Span({ classes("suave", "menor") }) { Text(detalle) } }
    }
