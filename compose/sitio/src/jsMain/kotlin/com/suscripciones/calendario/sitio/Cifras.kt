package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Parcela
import com.suscripciones.calendario.cobros.altoDelMapa
import com.suscripciones.calendario.cobros.conLetras
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.gastosAlMes
import com.suscripciones.calendario.cobros.repartir
import kotlin.math.roundToLong
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

private const val ANCHO = 288f
private const val HUECO = 4f
/** Desde esta altura caben el logo, dos líneas de nombre y el importe. */
private const val ALTA = 112f

/** Lo que mide un nombre escrito en una casilla. */
private fun largoDe(texto: String): Double {
    val c = document.createElement("canvas").asDynamic().getContext("2d")
    c.font = "600 12px " + document.body?.let { window.getComputedStyle(it).fontFamily }
    return c.measureText(texto).width as Double
}

/** Cada cuota ocupa lo que pesa al mes. */
@Composable
fun Mapa(m: Modelo) {
    val gastos = remember(m.datos.subs, m.hoy) { gastosAlMes(m.datos.subs, m.hoy) }
    if (gastos.isEmpty()) return
    MosaicoDe(gastos.map { it.second }, ANCHO) { i, p, escrita ->
        val (sub, centimos) = gastos[i]; val cuanto = dinero(centimos.roundToLong())
        // un nombre que no cabe en una línea ocupa dos, si la casilla da para ello y ninguna palabra quedaría partida
        val hueco = p.ancho - HUECO - 18
        val dos = escrita && p.alto - HUECO >= 83 && largoDe(sub.nombre) > hueco && sub.nombre.split(' ').all { largoDe(it) <= hueco }
        Parcela(p, tonoDe(sub.aspecto), "${sub.nombre}, $cuanto al mes", escrita, { m.abrir(Abierta.Detalle(sub.id)) }, dos) {
            if (p.ancho >= 30 && p.alto >= 30) Logo(sub.aspecto, sub.nombre, if (escrita && p.alto >= 90 && !(dos && p.alto < 95)) 24 else 16)
            if (escrita) Span({ classes("parcela-letras") }) { Span { Text(sub.nombre) }; Span({ classes("fuerte") }) { Text(cuanto) } }
        }
    }
}

/** Un rectángulo repartido según lo que vale cada cosa. Los valores, de más a menos. */
@Composable
fun MosaicoDe(valores: List<Double>, ancho: Float, alto: Float = altoDelMapa(valores.size), contenido: @Composable (Int, Parcela, Boolean) -> Unit) {
    val parcelas = remember(valores, ancho, alto) { repartir(valores, ancho + HUECO, alto + HUECO) }
    val escritas = conLetras(parcelas, 1f)
    // las medidas de cada parcela van en tanto por ciento a lo ancho, para que sirva a cualquier anchura
    Div({ classes("mapa"); style { property("height", "${alto.toInt()}px"); property("--entero", "${ancho + HUECO}") } }) {
        for (p in parcelas) contenido(p.i, p, p.i < escritas)
    }
}

@Composable
fun Parcela(p: Parcela, tono: Tono, etiqueta: String, escrita: Boolean, alTocar: () -> Unit, dos: Boolean = false, contenido: @Composable () -> Unit) = Button({
    classes("parcela"); if (!escrita) classes("sola"); if (dos || p.alto >= ALTA) classes("alta"); type(ButtonType.Button)
    attr("aria-label", etiqueta); attr("title", etiqueta)
    style {
        property("left", "calc(${p.x} * 100% / var(--entero))"); property("top", "${p.y}px")
        property("width", "calc(${p.ancho} * 100% / var(--entero) - ${HUECO}px)"); property("height", "${p.alto - HUECO}px")
        property("background", tono.fondo); property("color", tono.tinta)
    }
    onClick { alTocar() }
}) { contenido() }
