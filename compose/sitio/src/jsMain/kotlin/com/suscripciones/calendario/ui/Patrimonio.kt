package com.suscripciones.calendario.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import com.suscripciones.calendario.cobros.precio
import com.suscripciones.calendario.comun.*
import com.suscripciones.calendario.comun.AltoGrafica
import com.suscripciones.calendario.comun.Cuanto
import com.suscripciones.calendario.comun.Curva
import com.suscripciones.calendario.comun.Emblema
import com.suscripciones.calendario.comun.Pulsador
import com.suscripciones.calendario.comun.cuantoDe
import com.suscripciones.calendario.comun.detallesDe
import com.suscripciones.calendario.datos.texto
import com.suscripciones.calendario.pantallas.patrimonio.*
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.patrimonio.*
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.sitio.Boton
import com.suscripciones.calendario.sitio.Icono
import com.suscripciones.calendario.sitio.MosaicoDe
import com.suscripciones.calendario.sitio.Parcela
import kotlinx.browser.window
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.Element

/*
 * Las piezas de la pestaña de Patrimonio y sus gráficas. El móvil tiene este mismo archivo, con las mismas firmas y su propio aspecto.
 */

/** Cosas seguidas de lo mismo, con aire entre ellas. */
@Composable
fun Separados(contenido: @Composable () -> Unit) = Div({ classes("separados") }) { contenido() }
/** El nombre de una pantalla vacía. */
@Composable
fun Portadilla(texto: String) = H1 { Text(texto) }
/** El título de una parte de la pantalla. */
@Composable
fun Rotulo(texto: String) = H2 { Text(texto) }
@Composable
fun ConIcono(icono: String, texto: String) = Div({ classes("fila", "suave", "menor") }) { Icono(icono, 18); Span { Text(texto) } }
/** Un botón con su dibujo. */
@Composable
fun ConDibujo(p: Pulsador) = Div { Boton("boton", alTocar = { if (p.puede) p.alTocar() }) { if (p.icono != null) Icono(p.icono, 16); Text(p.texto) } }
/** Las opciones en una barra: los apartados y los plazos. */
@Composable
fun <T> Segmentos(opciones: List<Pair<T, String>>, elegida: T, etiqueta: String, alElegir: (T) -> Unit) = Div({ classes("seg"); attr("role", "group"); attr("aria-label", etiqueta) }) {
    for ((valor, nombre) in opciones) Button({
        if (valor == elegida) classes("si"); type(ButtonType.Button); attr("aria-pressed", "${valor == elegida}")
        onClick { alElegir(valor) }
    }) { Text(nombre) }
}

/** Una lista con su nombre y, al lado, lo que se puede hacer con ella. */
@Composable
fun Lista(titulo: String, clave: String, enlaces: List<Pulsador> = emptyList(), arriba: @Composable () -> Unit = {}, filas: @Composable () -> Unit) = Hito(clave) {
    Div({ classes("fila", "entre") }) { H2 { Text(titulo) }; if (enlaces.isNotEmpty()) Div({ classes("fila", "enlaces") }) { for (e in enlaces) Boton("enlace", alTocar = e.alTocar) { Text(e.texto) } } }
    arriba()
    Div({ classes("bienes") }) { filas() }
}

/** En qué está el dinero: cada inversión ocupa según lo que vale. */
@Composable
fun Mapa(valoradas: List<Posicion>, todo: Long, p: Mesa) {
    // en ancho se reparte con las medidas del hueco, para que las parcelas no salgan aplastadas
    val ancha = window.innerWidth > 760
    MosaicoDe(valoradas.map { (it.valor ?: 0L).toDouble() }, if (ancha) (window.innerWidth - 290).coerceIn(500, 2000).toFloat() else (window.innerWidth - 32).coerceIn(280, 700).toFloat(), if (ancha && window.innerWidth >= 1400) 270f else 232f) { i, parcela, escrita ->
        val pos = valoradas[i]; val valor = pos.valor ?: 0L; val a = pos.activo; val logo = emblemaDe(a); val cuanto = euros(valor, p.tapado); val suPeso = peso(valor.toDouble() / todo)
        Parcela(parcela, tonoDe(logo), "${a.nombre}, $cuanto, $suPeso", escrita, { p.abrir(HojaPatrimonio.Inversion(a.id)) }) {
            Sello(logo, if (parcela.alto >= 100 && escrita) 34 else 20)
            if (escrita) Span({ classes("parcela-letras") }) { Span { Text(a.nombre) }; Span({ classes("parcela-valor") }) { Text(if (p.tapado) suPeso else cuanto) } }
        }
    }
}

/** Una inversión, como su fila en el móvil. */
@Composable
fun FilaInversion(pos: Posicion, parte: Double?, p: Mesa) {
    val a = pos.activo
    Div({ classes("bien", "fila-tabla"); if (pos.cerrada) classes("apagada"); onClick { p.abrir(HojaPatrimonio.Inversion(a.id)) } }) {
        Boton("nombre-tabla", alTocar = { p.abrir(HojaPatrimonio.Inversion(a.id)) }) {
            Insignia(emblemaDe(a))
            Span({ classes("linea-texto") }) {
                Span { Text(a.nombre) }
                for (d in detallesDe(pos, parte, p)) Span({ classes("suave", "menor", "sin-fuerza") }) { Text(d) }
            }
        }
        Div({ classes("cuanto-bien") }) {
            when (val c = cuantoDe(pos)) {
                Cuanto.SinPrecio -> Boton("boton chico", "Poner precio a ${a.nombre}", { p.abrir(HojaPatrimonio.Precio(a.id)) }) { Text("Poner precio") }
                Cuanto.Traspasada -> Text("Traspasado")
                is Cuanto.Vendida -> Variacion(c.ganado, null, p.tapado)
                is Cuanto.Vale -> { if (c.importe != null) Span({ classes("monto") }) { Text(euros(c.importe, p.tapado)) }; if (c.rentabilidad != null) Variacion(null, c.rentabilidad, p.tapado) }
            }
        }
    }
}

/* ── gráficas: un SVG que se estira; los trazos no engordan al estirarlo ── */

private fun n(v: Float) = (v * 1000).toInt()
private fun camino(puntos: List<Pair<Float, Float>>) = puntos.mapIndexed { i, (x, y) -> "${if (i == 0) "M" else "L"}${n(x)} ${n(y)}" }.joinToString("")
private fun trazo(puntos: List<Pair<Float, Float>>, clase: String) = if (puntos.isEmpty()) "" else "<path class=\"$clase\" d=\"${camino(puntos)}\" vector-effect=\"non-scaling-stroke\"/>"
/** Solo lleva números que salen de aquí. */
private fun dibujoDe(c: Curva) = "<svg viewBox=\"0 0 1000 1000\" preserveAspectRatio=\"none\"><path class=\"g-area\" d=\"${camino(c.linea)}L${n(c.xs.last())} 1000L${n(c.xs.first())} 1000Z\"/>${trazo(c.trazos, "g-puesto")}${trazo(c.linea, "g-vale")}</svg>"

/** Lo que se lee mientras se señala. Ocupa siempre lo mismo, para que la gráfica no se mueva; al lector se lo dice ella. */
@Composable
fun Lectura(contenido: @Composable () -> Unit) = Div({ classes("lectura"); attr("aria-hidden", "true") }) { contenido() }
@Composable
fun BajoGrafica(contenido: @Composable () -> Unit) = Div({ classes("bajo-grafica") }) { contenido() }
@Composable
fun Extremos(izquierda: String, derecha: String) = Div({ classes("fila", "entre", "suave", "menor"); attr("aria-hidden", "true") }) { Span { Text(izquierda) }; Span { Text(derecha) } }
@Composable
fun Leyenda(entera: String, trazos: String, @Suppress("UNUSED_PARAMETER") tinte: Emblema? = null) = Div({ classes("leyenda"); attr("aria-hidden", "true") }) {
    for ((texto, clase) in listOf(entera to "entera", trazos to "trazos")) Span({ classes("fila") }) { Span({ classes("g-clave", clase) }); Text(texto) }
}

/** La gráfica. Se recorre con el ratón, el dedo o las flechas; `etiqueta` y `leido` son para quien no la ve. `tinte` y `llave` solo los usa el móvil. */
@Composable
fun Lienzo(curva: Curva, alto: AltoGrafica, elegido: Int?, etiqueta: String, leido: String, @Suppress("UNUSED_PARAMETER") tinte: Emblema? = null, @Suppress("UNUSED_PARAMETER") llave: Any = Unit, alElegir: (Int?) -> Unit) = Div({
    val ultimo = curva.xs.lastIndex; val ahora = elegido ?: ultimo
    classes("grafica"); style { property("height", when (alto) { AltoGrafica.PESTANA -> if (window.innerWidth > 760) "300px" else "196px"; AltoGrafica.HOJA -> "170px" }) }
    attr("tabindex", "0"); attr("role", "slider"); attr("aria-label", etiqueta); attr("aria-valuemin", "0"); attr("aria-valuemax", "$ultimo"); attr("aria-valuenow", "$ahora"); attr("aria-valuetext", leido)
    fun senalar(e: dynamic) {
        val caja = (e.currentTarget as Element).getBoundingClientRect()
        if (caja.width > 0) alElegir(curva.cerca((((e.clientX as Double) - caja.left) / caja.width).toFloat()))
    }
    addEventListener("pointermove") { senalar(it.nativeEvent) }
    addEventListener("pointerdown") { senalar(it.nativeEvent) }
    addEventListener("pointerleave") { alElegir(null) }
    onKeyDown { e ->
        val paso = when (e.key) { "ArrowLeft" -> -1; "ArrowRight" -> 1; else -> return@onKeyDown }
        e.preventDefault(); e.stopPropagation(); alElegir((ahora + paso).coerceIn(0, ultimo))
    }
    onBlur { alElegir(null) }
}) {
    key(curva) { Span({ classes("g-dibujo"); attr("aria-hidden", "true"); ref { e -> e.innerHTML = dibujoDe(curva); onDispose { } } }) }
    elegido?.takeIf { it in curva.xs.indices }?.let { i ->
        Span({ classes("g-cruz"); style { property("left", "${curva.xs[i] * 100}%") } })
        for (y in curva.marcas(i)) Span({ classes("g-punto"); style { property("left", "${curva.xs[i] * 100}%"); property("top", "${y * 100}%") } })
    }
}
