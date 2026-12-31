package com.suscripciones.calendario.sitio

import org.jetbrains.compose.web.attributes.type
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.pantallas.patrimonio.escalaDe
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.pantallas.patrimonio.gananciaDe
import com.suscripciones.calendario.pantallas.patrimonio.lugarDe
import com.suscripciones.calendario.pantallas.patrimonio.momentoDe
import com.suscripciones.calendario.pantallas.patrimonio.parteDe
import com.suscripciones.calendario.pantallas.patrimonio.variacionLeida
import com.suscripciones.calendario.patrimonio.CambioPlazo
import com.suscripciones.calendario.patrimonio.Cuenta
import com.suscripciones.calendario.patrimonio.Dia
import com.suscripciones.calendario.pantallas.patrimonio.nombreDe
import com.suscripciones.calendario.patrimonio.Deuda
import com.suscripciones.calendario.patrimonio.primerDia
import com.suscripciones.calendario.patrimonio.DiaTotal
import com.suscripciones.calendario.patrimonio.completoDesde
import com.suscripciones.calendario.pantallas.patrimonio.bancoDe
import com.suscripciones.calendario.patrimonio.Futuro
import com.suscripciones.calendario.patrimonio.Plazo
import com.suscripciones.calendario.patrimonio.primerSaldo
import java.time.LocalDate
import kotlin.math.abs
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.Element

/* Las gráficas de Patrimonio. El dibujo es un SVG que se estira; los trazos no engordan al estirarlo. */

/** Un punto del dibujo: `x` de izquierda a derecha y `y` de arriba abajo, de 0 a 1. */
class Donde(val x: Float, val y: Float)

private fun n(v: Float) = (v * 1000).toInt().toString()
private fun camino(puntos: List<Donde>) = puntos.mapIndexed { i, p -> "${if (i == 0) "M" else "L"}${n(p.x)} ${n(p.y)}" }.joinToString("")
internal fun linea(puntos: List<Donde>, clase: String) = "<path class=\"$clase\" d=\"${camino(puntos)}\" vector-effect=\"non-scaling-stroke\"/>"
internal fun area(puntos: List<Donde>) = "<path class=\"g-area\" d=\"${camino(puntos)}L${n(puntos.last().x)} 1000L${n(puntos.first().x)} 1000Z\"/>"

/**
 * El dibujo, y lo que se señala en él con el ratón, el dedo o las flechas. `xs`: dónde cae cada dato a lo ancho;
 * `puntos`: las alturas que se marcan en el elegido. `trazos` solo lleva números que salen de aquí.
 */
@Composable
fun Lienzo(alto: Int, trazos: String, xs: List<Float>, puntos: (Int) -> List<Float>, elegido: Int?, etiqueta: String, leido: String, alElegir: (Int?) -> Unit) = Div({
    classes("grafica"); style { property("height", "${alto}px") }
    attr("tabindex", "0"); attr("role", "slider"); attr("aria-label", etiqueta); attr("aria-valuemin", "0"); attr("aria-valuemax", "${xs.lastIndex}")
    attr("aria-valuenow", "${elegido ?: xs.lastIndex}"); attr("aria-valuetext", leido)
    fun senalar(e: dynamic) {
        val caja = (e.currentTarget as Element).getBoundingClientRect()
        if (caja.width <= 0 || xs.isEmpty()) return
        val x = (((e.clientX as Double) - caja.left) / caja.width).toFloat().coerceIn(0f, 1f)
        alElegir(xs.indices.minBy { abs(xs[it] - x) })
    }
    addEventListener("pointermove") { senalar(it.nativeEvent) }
    addEventListener("pointerdown") { senalar(it.nativeEvent) }
    addEventListener("pointerleave") { alElegir(null) }
    onKeyDown { e ->
        val ahora = elegido ?: xs.lastIndex
        when (e.key) {
            "ArrowLeft" -> { e.preventDefault(); e.stopPropagation(); alElegir((ahora - 1).coerceAtLeast(0)) }
            "ArrowRight" -> { e.preventDefault(); e.stopPropagation(); alElegir((ahora + 1).coerceAtMost(xs.lastIndex)) }
        }
    }
    onBlur { alElegir(null) }
}) {
    key(trazos) {
        Span({ classes("g-dibujo"); attr("aria-hidden", "true"); ref { e -> e.innerHTML = "<svg viewBox=\"0 0 1000 1000\" preserveAspectRatio=\"none\">$trazos</svg>"; onDispose { } } })
    }
    elegido?.takeIf { it in xs.indices }?.let { i ->
        Span({ classes("g-cruz"); style { property("left", "${xs[i] * 100}%") } })
        for (y in puntos(i)) Span({ classes("g-punto"); style { property("left", "${xs[i] * 100}%"); property("top", "${y * 100}%") } })
    }
}

/** Las opciones en una barra: los apartados y los plazos. */
@Composable
fun <T> Segmentos(opciones: List<Pair<T, String>>, elegida: T, etiqueta: String, alElegir: (T) -> Unit) = Div({ classes("seg"); attr("role", "group"); attr("aria-label", etiqueta) }) {
    for ((valor, nombre) in opciones) Button({
        if (valor == elegida) classes("si"); type(ButtonType.Button); attr("aria-pressed", "${valor == elegida}")
        onClick { alElegir(valor) }
    }) { Text(nombre) }
}

@Composable
fun Leyenda(vararg claves: Pair<String, String>) = Div({ classes("leyenda"); attr("aria-hidden", "true") }) {
    for ((texto, clase) in claves) Span({ classes("fila") }) { Span({ classes("g-clave", clase) }); Text(texto) }
}

@Composable
private fun Plazos(plazo: Plazo, alPlazo: (Plazo) -> Unit) = Segmentos(Plazo.entries.map { it to it.nombre }, plazo, "Plazo", alPlazo)

/** La evolución de las inversiones: lo que vale y, a trazos, lo que se ha puesto. */
@Composable
fun GraficaInversiones(dias: List<Dia>, plazo: Plazo, tapado: Boolean, cambio: CambioPlazo?, alto: Int, alPlazo: (Plazo) -> Unit) {
    if (dias.size < 2) {
        Div({ classes("suave") }) { Text("Aún no hay precios de bastantes días para dibujar este plazo.") }
        Div({ classes("bajo-grafica") }) { Span(); Plazos(plazo, alPlazo) }
        return
    }
    var elegido by remember(dias) { mutableStateOf<Int?>(null) }; val d = elegido?.let(dias::getOrNull)
    val rango = remember(dias) { "Entre ${euros(dias.minOf { it.valor })} y ${euros(dias.maxOf { it.valor })}" }
    val escala = remember(dias) { escalaDe(dias) }
    val xs = remember(dias) { dias.map { lugarDe(it.dia, dias) } }
    val trazos = remember(dias) {
        val vale = dias.mapIndexed { i, x -> Donde(xs[i], escala.y(x.valor)) }
        // lo puesto no sube poco a poco: salta el día en que se compra
        val puesto = buildList { dias.forEachIndexed { i, x -> if (i > 0) add(Donde(xs[i], escala.y(dias[i - 1].puesto))); add(Donde(xs[i], escala.y(x.puesto))) } }
        area(vale) + linea(puesto, "g-puesto") + linea(vale, "g-vale")
    }
    Div({ classes("lectura"); attr("aria-live", "off") }) {
        if (d == null) Div {
            if (cambio != null) Span({ classes("fila") }) {
                Span({ classes("suave") }) { Text(if (cambio.entero) "Desde el principio" else when (plazo) { Plazo.MES -> "En el último mes"; Plazo.MEDIO -> "En los últimos 6 meses"; else -> "En el último año" }) }
                Variacion(cambio.centimos, cambio.parte, tapado)
            }
            if (cambio != null) Div({ classes("suave", "menor") }) { Text(if (cambio.movido) "Sin contar lo que has metido o sacado" else "No has metido ni sacado dinero") }
            Div({ classes("suave", "menor", "periodo") }) { Text("Del ${diaCorto(dias.first().dia)} ${dias.first().dia.year} al ${diaCorto(dias.last().dia)} ${dias.last().dia.year}") }
            Div({ classes("fuerte") }) { Text(if (tapado) "Pasa el ratón o el dedo para ver cada día" else rango) }
        } else Div {
            Div({ classes("suave", "menor") }) { Text(fechaCompleta(d.dia)) }
            Span({ classes("fila") }) { Span({ classes("fuerte") }) { Text(euros(d.valor, tapado)) }; Variacion(null, gananciaDe(d), tapado) }
        }
    }
    val x = d ?: dias.last()
    Lienzo(
        alto, trazos, xs, { i -> listOf(escala.y(dias[i].valor)) }, elegido, "Evolución" + if (tapado) "" else ". $rango",
        fechaCompleta(x.dia) + ": " + (if (tapado) "" else "${euros(x.valor)}, ") + variacionLeida(null, gananciaDe(x), tapado),
    ) { elegido = it }
    Div({ classes("bajo-grafica") }) { Leyenda("Lo que vale" to "entera", "Lo que has puesto" to "trazos"); Plazos(plazo, alPlazo) }
}

/**
 * Todo el patrimonio, bancos incluidos, desde que se sabe el saldo de todos.
 * `conSoloInversiones`: al lado está el botón para ver solo las inversiones.
 */
@Composable
fun GraficaTotal(dias: List<DiaTotal>, cuentas: List<Cuenta>, deudas: List<Deuda>, conSoloInversiones: Boolean, plazo: Plazo, tapado: Boolean, alto: Int, alPlazo: (Plazo) -> Unit) {
    // si de un banco o una deuda se sabe desde más tarde que de otro, la gráfica empieza con él y se dice por qué
    val completo = completoDesde(cuentas, deudas) ?: return
    val empiezan = cuentas.map { Triple(it.primerSaldo, bancoDe(it.banco)?.nombre ?: it.nombre ?: "tu último banco", false) } + deudas.map { Triple(it.primerDia, "«${nombreDe(it)}»", true) }
    val ultimo = empiezan.maxBy { it.first }
    val tarde = ultimo.second.takeIf { empiezan.any { it.first < completo } }
    if (dias.size < 2) {
        Div({ classes("suave") }) {
            Text(
                (if (tarde != null) "Hoy has apuntado $tarde. Tu total se dibuja desde que se sabe ${if (deudas.isEmpty()) "el saldo de todos tus bancos" else "lo de todos tus bancos y deudas"}, así que vuelve a empezar: mañana verás cómo cambia."
                else if (deudas.isEmpty()) "Tu total, con los bancos, empieza hoy: de antes no se sabe cuánto tenías en ellos. Mañana verás aquí cómo cambia."
                else "Tu total, restando lo que debes, empieza hoy: de antes no se sabe cuánto debías${if (cuentas.isEmpty()) "" else " ni cuánto tenías en los bancos"}. Mañana verás aquí cómo cambia.") +
                    if (conSoloInversiones) " Cómo han ido tus inversiones está en «Solo inversiones»." else "",
            )
        }
        return
    }
    var elegido by remember(dias) { mutableStateOf<Int?>(null) }; val d = elegido?.let(dias::getOrNull)
    val rango = "Entre ${euros(dias.minOf { it.total })} y ${euros(dias.maxOf { it.total })}"
    val puntos = remember(dias) { dias.map { Dia(it.dia, it.total, it.total) } }; val escala = remember(puntos) { escalaDe(puntos) }
    val xs = remember(dias) { puntos.map { lugarDe(it.dia, puntos) } }
    val trazos = remember(dias) {
        val donde = dias.mapIndexed { i, x -> Donde(xs[i], escala.y(x.total)) }
        area(donde) + linea(donde, "g-vale")
    }
    Div({ classes("lectura") }) {
        if (d == null) Div {
            // las cifras, las fechas y la línea son de los mismos días
            Variacion(dias.last().total - dias.first().total, null, tapado, "desde el ${diaCorto(dias.first().dia)} ${dias.first().dia.year}")
            Div({ classes("suave", "menor") }) { Text("Cuenta lo ahorrado y lo que suben o bajan tus inversiones" + if (deudas.isEmpty()) "" else ", menos lo que debes") }
            Div({ classes("suave", "menor", "periodo") }) { Text("Del ${diaCorto(dias.first().dia)} ${dias.first().dia.year} al ${diaCorto(dias.last().dia)} ${dias.last().dia.year}") }
            Div({ classes("fuerte") }) { Text(if (tapado) "Pasa el ratón o el dedo para ver cada día" else rango) }
        } else Div {
            Div({ classes("suave", "menor") }) { Text(fechaCompleta(d.dia)) }
            Div({ classes("fuerte") }) { Text(euros(d.total, tapado)) }
            Div({ classes("suave", "menor") }) { Text(parteDe(d, tapado)) }
        }
    }
    val x = d ?: dias.last()
    Lienzo(
        alto, trazos, xs, { i -> listOf(escala.y(dias[i].total)) }, elegido, "Tu total en el tiempo" + if (tapado) "" else ". $rango",
        fechaCompleta(x.dia) + ": " + (if (tapado) "" else "${euros(x.total)}. ") + parteDe(x, tapado),
    ) { elegido = it }
    // solo cuando el plazo elegido llegaría más atrás
    if (tarde != null && dias.first().dia == completo) Div({ classes("suave", "menor") }) { Text("Empieza cuando apuntaste $tarde: antes no se sabía ${if (ultimo.third) "cuánto debías" else "cuánto había en todos tus bancos"}.") }
    Div({ classes("bajo-grafica") }) { Span(); Plazos(plazo, alPlazo) }
}

/** Año a año: lo que habría y, a trazos, lo que se habría puesto. Empieza en cero, para que se vea cuánto es cada cosa. */
@Composable
fun Curva(anos: List<Futuro>, hoy: LocalDate, tapado: Boolean) {
    var elegido by remember(anos) { mutableStateOf<Int?>(null) }; val fin = anos.last(); val visto = elegido?.let(anos::getOrNull) ?: fin
    val tope = maxOf(fin.total, fin.puesto, 1L).toDouble()
    fun y(centimos: Long) = (1 - centimos / tope).toFloat()
    val xs = remember(anos) { anos.indices.map { it.toFloat() / anos.lastIndex } }
    val trazos = remember(anos) {
        val total = anos.mapIndexed { i, a -> Donde(xs[i], y(a.total)) }
        area(total) + linea(anos.mapIndexed { i, a -> Donde(xs[i], y(a.puesto)) }, "g-puesto") + linea(total, "g-vale")
    }
    Div({ classes("lectura") }) {
        Div({ classes("suave", "menor") }) { Text(momentoDe(visto.anos, hoy)) }
        Div({ classes("fuerte") }) { Text("Tendrías ${euros(visto.total, tapado)}") }
        Div { Text("Habrías puesto ${euros(visto.puesto, tapado)}") }
    }
    Lienzo(
        180, trazos, xs, { i -> listOf(y(anos[i].total), y(anos[i].puesto)) }, elegido,
        "Gráfica de cómo crecería" + if (tapado) "" else ": de ${euros(anos.first().total)} hoy a ${euros(fin.total)}, de los que habrías puesto ${euros(fin.puesto)}",
        momentoDe(visto.anos, hoy) + if (tapado) "" else ": tendrías ${euros(visto.total)}, habrías puesto ${euros(visto.puesto)}",
    ) { elegido = it }
    Div({ classes("fila", "entre", "suave", "menor") }) { Span { Text("Hoy") }; Span { Text("En ${fin.anos} años") } }
    Leyenda("Lo que tendrías" to "entera", "Lo que habrías puesto" to "trazos")
    Div({ classes("suave", "menor") }) { Text("Pasa el ratón o el dedo por la gráfica para ver cada año.") }
}
