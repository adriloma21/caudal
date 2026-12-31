package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.QuienPaga
import com.suscripciones.calendario.cobros.Situacion
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.cobrar
import com.suscripciones.calendario.cobros.deudasDe
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.largo
import com.suscripciones.calendario.cobros.mensajePara
import com.suscripciones.calendario.cobros.pagoYo
import com.suscripciones.calendario.web.compartirTexto
import java.time.LocalDate
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/* Como pantallas/Gente.kt del móvil: al cambiar una, cambiar la otra. */

/** Cuántos cobros pendientes se pueden marcar de uno en uno; los más antiguos se marcan con «Me ha pagado». */
private const val SUELTOS = 12

/** En la ficha de una compartida: quién la paga y, si eres tú, cuánto te debe cada uno, marcar lo que te devuelven y pedirlo. */
@Composable
fun LaGente(m: Modelo, sub: Suscripcion) {
    // si la paga otra persona, nadie te debe nada
    if (sub.laPago == false) return
    // sin nadie apuntado solo hay algo que decir si hoy se comparte y todavía se puede editar
    if (sub.gente.isEmpty() && (sub.tramo.reparto == null || sub.situacion == Situacion.CANCELADA)) return
    if (!sub.pagoYo) {
        Div({ classes("bloque", "la-gente") }) {
            H3 { Text("Quién la paga") }
            Div({ classes("suave", "menor") }) { Text("Si la pagas tú, puedes apuntar quién te devuelve su parte.") }
            Div({ classes("pedir") }) {
                for (q in QuienPaga.entries) Boton(alTocar = { m.cambiarSub(sub.id) { it.copy(laPago = q == QuienPaga.YO) } }) { Text(q.nombre) }
            }
        }
        return
    }
    val hoy = m.hoy
    val deudas = remember(sub, hoy) { sub.gente.map { deudasDe(sub, it, hoy) } }
    Div({ classes("bloque", "la-gente") }) {
        H3 { Text("Quién te debe") }
        if (sub.gente.isEmpty()) {
            Div({ classes("suave", "menor") }) { Text("Pon nombre a quienes la comparten y apunta quién te ha pagado.") }
            Boton(alTocar = { m.corregir(sub) }) { Text("Poner nombres") }
            return@Div
        }
        val total = deudas.sumOf { l -> l.sumOf { it.centimos } }
        Div({ classes("suave", "menor") }) { Text(if (total > 0) "Entre todos, ${dinero(total)}" else "Todos al día") }
        sub.gente.forEachIndexed { i, persona ->
            key(sub.id, i, persona.nombre) {
                val suyas = deudas[i]; val debe = suyas.sumOf { it.centimos }
                // lo último marcado aquí, por si ha sido sin querer
                var marcado by remember { mutableStateOf(emptyList<LocalDate>()) }
                var copiado by remember(debe) { mutableStateOf(false) }
                fun apuntar(dias: List<LocalDate>, pagado: Boolean) = m.cambiarSub(sub.id) { cobrar(it, i, dias, pagado) }
                fun pagar(dias: List<LocalDate>) { marcado = dias; apuntar(dias, true) }
                Div({ classes("persona") }) {
                    Div({ attr("aria-live", "polite") }) {
                        Div({ classes("fila", "entre") }) {
                            Span({ classes("fuerte", "quien") }) { Text(persona.nombre) }
                            Span({ classes(if (debe > 0) "monto" else "suave") }) { Text(if (debe > 0) dinero(debe) else "Al día") }
                        }
                        if (suyas.size == 1) Div({ classes("suave", "menor") }) { Text("Del cobro del ${largo(suyas[0].dia, hoy)}") }
                        else if (suyas.size > 1) Div({ classes("suave", "menor") }) { Text("De ${suyas.size} cobros. Toca uno si solo te ha pagado ese.") }
                    }
                    if (suyas.size > 1) Div({ classes("chips") }) {
                        for (d in suyas.takeLast(SUELTOS)) Boton("chip", "${persona.nombre} ha pagado el del ${diaCorto(d.dia)}", { pagar(listOf(d.dia)) }) { Text(diaCorto(d.dia)) }
                    }
                    if (debe > 0 || marcado.isNotEmpty()) Div({ classes("pedir") }) {
                        if (debe > 0) {
                            Boton(alTocar = { compartirTexto(mensajePara(sub, persona.nombre, suyas, hoy)) { copiado = true } }) { Text(if (copiado) "Copiado" else "Pedírselo") }
                            Boton("boton negro", alTocar = { pagar(suyas.map { it.dia }) }) { Text("Me ha pagado") }
                        }
                        if (marcado.isNotEmpty()) Boton(alTocar = { apuntar(marcado, false); marcado = emptyList() }) { Text("Deshacer") }
                    }
                }
            }
        }
    }
}
