package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.cobrosDelMes
import com.suscripciones.calendario.cobros.cuandoSeCobra
import com.suscripciones.calendario.cobros.desmarcar
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.diaFila
import com.suscripciones.calendario.cobros.diaLargo
import com.suscripciones.calendario.cobros.diaYMes
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.marcar
import com.suscripciones.calendario.cobros.nombreMes
import com.suscripciones.calendario.cobros.proximoDeTodas
import com.suscripciones.calendario.cobros.semanasDe
import com.suscripciones.calendario.cobros.tandasDelMes
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.browser.document
import kotlinx.browser.window
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.Element
import org.w3c.dom.events.Event
import org.w3c.dom.events.MouseEvent

private val DIAS = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")

/** Marca un cobro como pagado y deja a mano el deshacer. */
fun pagar(m: Modelo, v: Vista, c: Cobro) {
    val antes = c.estado
    m.cambiarSub(c.sub.id) { marcar(it, c.dia, Estado.PAGADO) }
    v.hecho = Hecho("${c.sub.nombre}, pagado") { m.cambiarSub(c.sub.id) { if (antes == Estado.FALLIDO) marcar(it, c.dia, Estado.FALLIDO) else desmarcar(it, c.dia) } }
}

fun importe(c: Cobro, m: Modelo) = if (c.estado != Estado.CADUCA) dinero(c.centimos) else if (c.dia > m.hoy) "Caduca" else if (c.dia == m.hoy) "Caduca hoy" else "Caducó"
private fun abrir(m: Modelo, c: Cobro) = m.abrir(Abierta.Detalle(c.sub.id, c.dia))
private fun clase(c: Cobro) = when (c.estado) { Estado.PAGADO -> "pagado"; Estado.FALLIDO -> "fallido"; Estado.CADUCA -> "caduca"; Estado.PENDIENTE -> "pendiente" }

/** Los días que se están recorriendo con el ratón o el dedo. */
private class Recorrido { var desde: LocalDate? = null; var ido = false }

private fun diaDe(donde: Any?) = (donde as? Element)?.closest("[data-dia]")?.getAttribute("data-dia")?.let(LocalDate::parse)

@Composable
fun Mes(m: Modelo, v: Vista) {
    val subs = m.datos.subs; val mes = v.mes; val hoy = m.hoy
    val cobros = remember(subs, mes, hoy) { cobrosDelMes(subs, mes, hoy) }
    val proximo = remember(subs, hoy) { proximoDeTodas(subs, hoy) }
    // los días elegidos, como en el móvil: al pasar de mes se sueltan
    var elegidos by remember { mutableStateOf<ClosedRange<LocalDate>?>(null) }
    LaunchedEffect(mes) { elegidos = null }
    val tramo = elegidos?.takeIf { YearMonth.from(it.start) == mes }
    val recorrido = remember { Recorrido() }
    fun tocarDia(dia: LocalDate, suyos: List<Cobro>) {
        if (recorrido.ido) return
        if (suyos.size == 1) abrir(m, suyos[0]) else elegidos = if (elegidos == dia..dia) null else dia..dia
    }
    Div({ classes("mes") }) {
        Section({ classes("hoja") }) {
            Div({ classes("cabecera") }) {
                val nombre = nombreMes(mes).replaceFirstChar(Char::uppercase)
                H1 { Text(if (mes.year == hoy.year) nombre else "$nombre ${mes.year}") }
                Boton("boton cuadrado", "Mes anterior", { v.mes = mes.plusMonths(-1) }) { Icono("volver") }
                Boton("boton cuadrado", "Mes siguiente", { v.mes = mes.plusMonths(1) }) { Icono("seguir") }
                if (mes != YearMonth.from(hoy)) Boton(alTocar = { v.mes = YearMonth.from(hoy) }) { Text("Hoy") }
            }
            Div({ classes("semana", "nombres") }) { for (d in DIAS) Div { Span({ classes("largo") }) { Text(d) }; Span({ classes("corto") }) { Text(if (d == "Miércoles") "X" else d.take(1)) } } }
            Div({
                classes("calendario"); if (tramo != null) classes("eligiendo")
                ref { calendario ->
                    val baja: (Event) -> Unit = { e -> e as MouseEvent; recorrido.ido = false; recorrido.desde = if (e.button.toInt() == 0) diaDe(e.target) else null }
                    // en horizontal se recorren varios días; en vertical, el dedo desplaza la pantalla
                    val mueve: (Event) -> Unit = mueve@{ e ->
                        e as MouseEvent
                        val desde = recorrido.desde ?: return@mueve
                        if (e.buttons.toInt() and 1 == 0) { recorrido.desde = null; return@mueve }
                        val hasta = diaDe(document.elementFromPoint(e.clientX.toDouble(), e.clientY.toDouble())) ?: return@mueve
                        if (hasta != desde) recorrido.ido = true
                        if (recorrido.ido) elegidos = minOf(desde, hasta)..maxOf(desde, hasta)
                    }
                    // el clic llega justo después de soltar, y ahí aún tiene que saber que se venía recorriendo
                    val suelta: (Event) -> Unit = { recorrido.desde = null; window.setTimeout({ recorrido.ido = false }, 0) }
                    val escuchas = listOf("pointerdown" to baja, "pointermove" to mueve, "pointerup" to suelta, "pointercancel" to suelta)
                    for ((que, f) in escuchas) calendario.addEventListener(que, f)
                    onDispose { for ((que, f) in escuchas) calendario.removeEventListener(que, f) }
                }
            }) {
                for (semana in semanasDe(mes)) for (dia in semana) {
                    if (YearMonth.from(dia) != mes) Div({ classes("dia", "fuera") })
                    else {
                        val suyos = cobros.filter { it.dia == dia }
                        val elegido = tramo != null && dia in tramo
                        val dicho = (listOf((if (dia == hoy) "Hoy, " else "") + diaLargo(dia)) + suyos.map { if (it.estado == Estado.CADUCA) "${it.sub.nombre} caduca" else "${it.sub.nombre} ${dinero(it.centimos)}, ${clase(it)}" }).joinToString(". ")
                        Div({
                            classes("dia"); if (dia == hoy) classes("hoy"); if (suyos.size > 2) classes("varios"); if (elegido) classes("elegido")
                            attr("data-dia", "$dia")
                            onClick { tocarDia(dia, suyos) }
                        }) {
                            Boton("numero", dicho, { tocarDia(dia, suyos) }) { Text("${dia.dayOfMonth}") }
                            for (c in suyos) {
                                val tono = tonoDe(c.sub.aspecto)
                                Boton("ficha-dia ${clase(c)}", "${c.sub.nombre}, ${diaLargo(c.dia)}, ${importe(c, m)}", {
                                    // en el teléfono, con varios en un día, se toca el día y debajo salen todos
                                    if (suyos.size > 1 && window.matchMedia("(max-width: 760px)").matches) tocarDia(dia, suyos) else if (!recorrido.ido) abrir(m, c)
                                }) {
                                    // el color de la marca llena lo que está por pagar; lo pagado lo lleva apagado
                                    Span({ classes("pinta"); style { property("--vivo", tono.fondo); if (c.estado == Estado.PENDIENTE) { property("background", tono.fondo); property("color", tono.tinta) } } }) {
                                        Span({ classes("que") }) { Text(c.sub.nombre) }
                                        Span({ classes("cuanto") }) { Logo(c.sub.aspecto, c.sub.nombre, 13); Span { Text(importe(c, m)) } }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Clave(cobros)
            if (subs.isEmpty()) Div({ classes("vacio") }) {
                Boton("boton negro principal", alTocar = { m.abrir(Abierta.Hoja.BUSCAR) }) { Text("Añade tu primera suscripción") }
                if (!m.ejemplo) VerUnEjemplo(m)
            }
        }
        Section({ classes("margen") }) {
            proximo?.let { c ->
                val tono = tonoDe(c.sub.aspecto)
                Div({ classes("proximo"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
                    Boton("proximo-que", "Ver ${c.sub.nombre}", { abrir(m, c) }) {
                        Span({ classes("fila") }) { Logo(c.sub.aspecto, c.sub.nombre, 20); Text(c.sub.nombre) }
                        Span({ classes("cifra") }) { Text(dinero(c.centimos)) }
                        Span { Text(cuandoSeCobra(c.dia, hoy)) }
                    }
                    Boton("boton pagar", alTocar = { pagar(m, v, c) }) { Span({ style { property("color", tono.fondo) } }) { Text("Ya está pagado") } }
                }
            }
            Div({ classes("tandas") }) {
                if (tramo == null) {
                    val tandas = tandasDelMes(cobros, mes, hoy)
                    if (tandas.isEmpty()) Div({ classes("suave", "nada") }) { Text("Este mes no hay cobros.") }
                    for (t in tandas) Tandita(m, t.titulo, t.cobros)
                } else {
                    val suyos = cobros.filter { it.dia in tramo }
                    val dias = if (tramo.start == tramo.endInclusive) diaYMes(tramo.start) else "${diaCorto(tramo.start)} al ${diaCorto(tramo.endInclusive)}"
                    Tandita(m, if (suyos.isEmpty()) dias else "$dias: ${dinero(suyos.sumOf { it.centimos })}", suyos) { elegidos = null }
                }
            }
        }
    }
}

/** Qué quiere decir cada aspecto de un día. Solo los que salen en el mes. */
@Composable
private fun Clave(cobros: List<Cobro>) {
    val hay = cobros.map { it.estado }.toSet()
    if (hay.isEmpty()) return
    // cada día ya dice su estado al lector de pantalla
    Div({ classes("clave"); attr("aria-hidden", "true") }) {
        for ((estado, nombre) in listOf(Estado.PENDIENTE to "Por pagar", Estado.PAGADO to "Pagado", Estado.FALLIDO to "Falló", Estado.CADUCA to "Caduca")) if (estado in hay) Span({ classes("fila") }) {
            Span({ classes("cuadro", estado.name.lowercase()) })
            Text(nombre)
        }
    }
}

@Composable
private fun Tandita(m: Modelo, titulo: String, cobros: List<Cobro>, alVerElMes: (() -> Unit)? = null) = Div({ classes("bloque") }) {
    Div({ classes("fila", "entre") }) {
        H2 { Text(titulo) }
        if (alVerElMes != null) Boton("boton chico", alTocar = alVerElMes) { Text("Ver el mes") }
    }
    if (cobros.isEmpty()) Div({ classes("suave", "nada") }) { Text("No hay cobros.") }
    for (c in cobros) Boton("renglon ${clase(c)}", "Ver ${c.sub.nombre}", { abrir(m, c) }) {
        Insignia(c.sub.aspecto, c.sub.nombre)
        Span({ classes("renglon-texto") }) {
            Span({ classes("nombre") }) { Text(c.sub.nombre) }
            val cuando = when (c.dia) { m.hoy -> "Hoy"; m.hoy.plusDays(1) -> "Mañana"; else -> diaFila(c.dia).replaceFirstChar(Char::uppercase) }
            Span({ classes("menor", if (c.estado == Estado.FALLIDO) "mal" else "suave") }) { Text(if (c.estado == Estado.FALLIDO) "$cuando, falló" else cuando) }
        }
        Span({ classes("monto") }) { Text(importe(c, m)) }
    }
}
