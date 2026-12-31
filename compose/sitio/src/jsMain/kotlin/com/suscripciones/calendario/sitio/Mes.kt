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
import com.suscripciones.calendario.cobros.cuandoEs
import com.suscripciones.calendario.cobros.cuandoSeCobra
import com.suscripciones.calendario.cobros.desmarcar
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.diaLargo
import com.suscripciones.calendario.cobros.diaYMes
import com.suscripciones.calendario.cobros.dichoDe
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.importeDe
import com.suscripciones.calendario.cobros.marcar
import com.suscripciones.calendario.cobros.proximoDeTodas
import com.suscripciones.calendario.cobros.semanasDe
import com.suscripciones.calendario.cobros.tandasDelMes
import com.suscripciones.calendario.cobros.tituloDe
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

private fun abrir(m: Modelo, c: Cobro) = m.abrir(Abierta.Detalle(c.sub.id, c.dia))
private fun clase(c: Cobro) = c.estado.name.lowercase()

private fun diaDe(donde: Any?) = (donde as? Element)?.closest("[data-dia]")?.getAttribute("data-dia")?.let(LocalDate::parse)

/** Los días elegidos, tocando uno o recorriendo varios con el ratón o el dedo. */
private class Eleccion {
    var dias by mutableStateOf<ClosedRange<LocalDate>?>(null)
    private var desde: LocalDate? = null
    /** Se están recorriendo: el clic que llega al soltar no cuenta. */
    var recorriendo = false; private set

    fun tocar(dia: LocalDate) { dias = if (dias == dia..dia) null else dia..dia }
    private fun baja(e: MouseEvent) { recorriendo = false; desde = if (e.button.toInt() == 0) diaDe(e.target) else null }
    /** En horizontal se recorren varios días; en vertical, el dedo desplaza la pantalla. */
    private fun mueve(e: MouseEvent) {
        val desde = desde ?: return
        if (e.buttons.toInt() and 1 == 0) { this.desde = null; return }
        val hasta = diaDe(document.elementFromPoint(e.clientX.toDouble(), e.clientY.toDouble())) ?: return
        if (hasta != desde) recorriendo = true
        if (recorriendo) dias = minOf(desde, hasta)..maxOf(desde, hasta)
    }
    // el clic llega justo después de soltar, y ahí aún tiene que saber que se venía recorriendo
    private fun suelta() { desde = null; window.setTimeout({ recorriendo = false }, 0) }

    /** Lo escucha todo en `e` y devuelve cómo dejar de hacerlo. */
    fun escuchar(e: Element): () -> Unit {
        val escuchas = listOf<Pair<String, (Event) -> Unit>>("pointerdown" to { baja(it as MouseEvent) }, "pointermove" to { mueve(it as MouseEvent) }, "pointerup" to { suelta() }, "pointercancel" to { suelta() })
        for ((que, f) in escuchas) e.addEventListener(que, f)
        return { for ((que, f) in escuchas) e.removeEventListener(que, f) }
    }
}

@Composable
fun Mes(m: Modelo, v: Vista) {
    val subs = m.datos.subs; val mes = v.mes; val hoy = m.hoy
    val cobros = remember(subs, mes, hoy) { cobrosDelMes(subs, mes, hoy) }
    val proximo = remember(subs, hoy) { proximoDeTodas(subs, hoy) }
    // como en el móvil: al pasar de mes se sueltan
    val eleccion = remember { Eleccion() }
    LaunchedEffect(mes) { eleccion.dias = null }
    val tramo = eleccion.dias?.takeIf { YearMonth.from(it.start) == mes }
    Div({ classes("mes") }) {
        Section({ classes("hoja") }) {
            Div({ classes("cabecera") }) {
                H1 { Text(tituloDe(mes, hoy)) }
                Boton("boton cuadrado", "Mes anterior", { v.mes = mes.plusMonths(-1) }) { Icono("volver") }
                Boton("boton cuadrado", "Mes siguiente", { v.mes = mes.plusMonths(1) }) { Icono("seguir") }
                if (mes != YearMonth.from(hoy)) Boton(alTocar = { v.mes = YearMonth.from(hoy) }) { Text("Hoy") }
            }
            Div({ classes("semana", "nombres") }) { for (d in DIAS) Div { Span({ classes("largo") }) { Text(d) }; Span({ classes("corto") }) { Text(if (d == "Miércoles") "X" else d.take(1)) } } }
            Div({
                classes("calendario"); if (tramo != null) classes("eligiendo")
                ref { val dejar = eleccion.escuchar(it); onDispose { dejar() } }
            }) {
                for (dia in semanasDe(mes).flatten())
                    if (YearMonth.from(dia) != mes) Div({ classes("dia", "fuera") }) else Dia(dia, cobros.filter { it.dia == dia }, tramo != null && dia in tramo, m, eleccion)
            }
            Clave(cobros)
            if (subs.isEmpty()) Div({ classes("vacio") }) {
                Boton("boton negro principal", alTocar = { m.abrir(Abierta.Hoja.BUSCAR) }) { Text("Añade tu primera suscripción") }
                if (!m.ejemplo) VerUnEjemplo(m)
            }
        }
        Section({ classes("margen") }) {
            if (proximo != null) Proximo(proximo, m, v)
            Div({ classes("tandas") }) { if (tramo == null) DelMes(cobros, m, mes) else DeUnosDias(cobros.filter { it.dia in tramo }, tramo, m) { eleccion.dias = null } }
        }
    }
}

@Composable
private fun DelMes(cobros: List<Cobro>, m: Modelo, mes: YearMonth) {
    val tandas = tandasDelMes(cobros, mes, m.hoy)
    if (tandas.isEmpty()) Div({ classes("suave", "nada") }) { Text("Este mes no hay cobros.") }
    for (t in tandas) Tandita(m, t.titulo, t.cobros)
}
@Composable
private fun DeUnosDias(cobros: List<Cobro>, dias: ClosedRange<LocalDate>, m: Modelo, alVerElMes: () -> Unit) {
    val cuales = if (dias.start == dias.endInclusive) diaYMes(dias.start) else "${diaCorto(dias.start)} al ${diaCorto(dias.endInclusive)}"
    Tandita(m, if (cobros.isEmpty()) cuales else "$cuales: ${dinero(cobros.sumOf { it.centimos })}", cobros, alVerElMes)
}

@Composable
private fun Dia(dia: LocalDate, suyos: List<Cobro>, elegido: Boolean, m: Modelo, eleccion: Eleccion) {
    fun tocar() { if (eleccion.recorriendo) return; if (suyos.size == 1) abrir(m, suyos[0]) else eleccion.tocar(dia) }
    Div({
        classes("dia"); if (dia == m.hoy) classes("hoy"); if (suyos.size > 2) classes("varios"); if (elegido) classes("elegido")
        attr("data-dia", "$dia")
        onClick { tocar() }
    }) {
        Boton("numero", dichoDe(dia, suyos, m.hoy), ::tocar) { Text("${dia.dayOfMonth}") }
        for (c in suyos) {
            val tono = tonoDe(c.sub.aspecto); val importe = importeDe(c, m.hoy)
            Boton("ficha-dia ${clase(c)}", "${c.sub.nombre}, ${diaLargo(c.dia)}, $importe", {
                // en el teléfono, con varios en un día, se toca el día y debajo salen todos
                if (suyos.size > 1 && window.matchMedia("(max-width: 760px)").matches) tocar() else if (!eleccion.recorriendo) abrir(m, c)
            }) {
                // el color de la marca llena lo que está por pagar; lo pagado lo lleva apagado
                Span({ classes("pinta"); style { property("--vivo", tono.fondo); if (c.estado == Estado.PENDIENTE) { property("background", tono.fondo); property("color", tono.tinta) } } }) {
                    Span({ classes("que") }) { Text(c.sub.nombre) }
                    Span({ classes("cuanto") }) { Logo(c.sub.aspecto, c.sub.nombre, 13); Span { Text(importe) } }
                }
            }
        }
    }
}

@Composable
private fun Proximo(c: Cobro, m: Modelo, v: Vista) {
    val tono = tonoDe(c.sub.aspecto)
    Div({ classes("proximo"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
        Boton("proximo-que", "Ver ${c.sub.nombre}", { abrir(m, c) }) {
            Span({ classes("fila") }) { Logo(c.sub.aspecto, c.sub.nombre, 20); Text(c.sub.nombre) }
            Span({ classes("cifra") }) { Text(dinero(c.centimos)) }
            Span { Text(cuandoSeCobra(c.dia, m.hoy)) }
        }
        Boton("boton pagar", alTocar = { pagar(m, v, c) }) { Span({ style { property("color", tono.fondo) } }) { Text("Ya está pagado") } }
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
            Span({ classes("menor", if (c.estado == Estado.FALLIDO) "mal" else "suave") }) { Text(cuandoEs(c, m.hoy)) }
        }
        Span({ classes("monto") }) { Text(importeDe(c, m.hoy)) }
    }
}
