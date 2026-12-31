package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Parcela
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.altoDelMapa
import com.suscripciones.calendario.cobros.conLetras
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.estadisticasDe
import com.suscripciones.calendario.cobros.gastosAlMes
import com.suscripciones.calendario.cobros.lineasDeCambios
import com.suscripciones.calendario.cobros.pagadoEn
import com.suscripciones.calendario.cobros.previsionDe
import com.suscripciones.calendario.cobros.repartir
import kotlin.math.roundToLong
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

private const val ANCHO = 288f
private const val HUECO = 4f
/** Desde esta altura caben el logo, dos líneas de nombre y el importe. */
private const val ALTA = 112f

/** Lo que mide un nombre escrito en una casilla. */
private fun largoDe(texto: String): Double {
    val c = document.createElement("canvas").asDynamic().getContext("2d")
    c.font = "600 12px " + window.getComputedStyle(document.body!!).fontFamily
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

/** Las cuotas de los doce meses que vienen, plegadas hasta que se piden. */
@Composable
fun Prevision(subs: List<Suscripcion>, hoy: java.time.LocalDate) {
    val p = remember(subs, hoy) { previsionDe(subs, hoy) } ?: return
    var abierta by remember { mutableStateOf(false) }
    Div({ classes("bloque", "en-prevision") }) {
        Boton("plegable", alTocar = { abierta = !abierta }) {
            Icono("calendario", 22)
            Span({ classes("linea-texto") }) { Span({ classes("fuerte") }) { Text("Próximos 12 meses") }; Span({ classes("suave", "menor") }) { Text("${p.total} en cuotas, mes a mes") } }
            Icono(if (abierta) "desplegar" else "seguir", 16)
        }
        if (abierta) {
            p.resto?.let { Div({ classes("suave", "menor") }) { Text(it) } }
            for (x in p.meses) Div({ classes("barra"); if (x.sueltos.isNotEmpty()) classes("si") }) {
                Span({ classes("fila", "entre") }) { Span { Text(x.nombre) }; Span { Text(x.total) } }
                // los meses con pagos que no son de cada mes se ven en el color fuerte
                if (x.lleno > 0) Span({ classes("raya"); if (x.sueltos.isEmpty()) classes("floja"); style { property("width", "${(x.lleno * 100).toInt()}%") } })
                for (s in x.sueltos) Span({ classes("suave", "bajo") }) { Text("Incluye $s") }
            }
            if (p.conPruebas) Div({ classes("suave", "menor") }) { Text("Cuenta también las pruebas gratis, por si no las cancelas.") }
        }
    }
}

/** Lo pagado cada mes de un año, en qué y qué ha cambiado de precio. */
@Composable
fun Estadisticas(m: Modelo) {
    val subs = m.datos.subs; val hoy = m.hoy
    var ano by remember { mutableStateOf(hoy.year) }
    var mes by remember { mutableStateOf<Int?>(null) }
    val e = remember(subs, ano, mes, hoy) { estadisticasDe(subs, ano, mes, hoy) }
    // lo que pesa cada una respecto a la que más, para su barra
    val partes = remember(subs, ano, mes, hoy) { pagadoEn(subs, ano, mes, hoy).subs.let { l -> l.map { it.second.toFloat() / l[0].second } } }
    val cambios = remember(subs, hoy) { lineasDeCambios(subs, hoy) }
    Div({ classes("estadisticas") }) {
        Div({ classes("fila") }) {
            H2({ classes("ano") }) { Text("$ano") }
            Boton("boton cuadrado", "Año anterior", { if (e.hayAntes) { ano--; mes = null } }) { Span({ if (!e.hayAntes) classes("apagado") }) { Icono("volver") } }
            Boton("boton cuadrado", "Año siguiente", { if (e.hayDespues) { ano++; mes = null } }) { Span({ if (!e.hayDespues) classes("apagado") }) { Icono("seguir") } }
        }
        Div {
            Div({ classes("cifra", "grande") }) { Text(e.total) }
            Div({ classes("suave") }) { Text(e.rotulo) }
        }
        if (e.barras.isNotEmpty()) {
            Div({ classes("suave", "menor") }) { Text(e.maximo) }
            Div({ classes("columnas") }) {
                for (b in e.barras) Boton(if (mes == b.mes) "columna si" else if (mes != null) "columna floja" else "columna", b.texto, { if (b.llego) mes = if (mes == b.mes) null else b.mes }) {
                    Span({ classes("hueco-columna") }) { Span({ style { property("height", "${(b.lleno * 100).toInt()}%") } }) }
                    Span { Text(b.letra) }
                }
            }
            if (mes != null) Boton("enlace", alTocar = { mes = null }) { Text("Ver todo el año") }
        }
        val vacio = e.vacio
        if (vacio != null) Div({ classes("suave") }) { Text(vacio) }
        else {
            H3 { Text("Por categoría") }
            for ((c, cuanto, lleno) in e.categorias) Div({ classes("barra") }) {
                Span({ classes("fila", "entre") }) { Span { Text(c.nombre) }; Span { Text(cuanto) } }
                Span({ classes("raya"); style { property("width", "${(lleno * 100).toInt()}%") } })
            }
            H3 { Text("Por suscripción") }
            e.subs.forEachIndexed { i, (s, cuanto) ->
                Boton("renglon", "Ver ${s.nombre}", { m.encima(Abierta.Detalle(s.id)) }) {
                    Insignia(s.aspecto, s.nombre, 30)
                    Span({ classes("renglon-texto") }) {
                        Span({ classes("nombre") }) { Text(s.nombre) }
                        Span({ classes("peso"); style { property("width", "${(partes[i] * 100).toInt()}%"); property("background", tonoDe(s.aspecto).fondo) } })
                    }
                    Span({ classes("monto") }) { Text(cuanto) }
                }
            }
        }
        H3 { Text("Cambios de precio") }
        if (cambios.isEmpty()) Div({ classes("suave", "menor") }) { Text("Ninguna ha cambiado de precio. Cuando una suba, edita su importe y quedará apuntado aquí.") }
        for (c in cambios) Boton("renglon", "Ver ${c.sub.nombre}", { m.encima(Abierta.Detalle(c.sub.id)) }) {
            Insignia(c.sub.aspecto, c.sub.nombre, 30)
            Span({ classes("renglon-texto") }) { Span({ classes("nombre") }) { Text(c.sub.nombre) }; Span({ classes("menor", "suave") }) { Text(c.precios) }; Span({ classes("menor", "suave") }) { Text(c.desde) } }
            Span({ classes("monto") }) { Text("${c.sentido} ${c.porcentaje}") }
        }
    }
}
