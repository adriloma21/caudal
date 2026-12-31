package com.suscripciones.calendario.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.comun.Emblema
import com.suscripciones.calendario.comun.Teclado
import com.suscripciones.calendario.comun.TipoCasilla
import com.suscripciones.calendario.pantallas.patrimonio.TAPADO
import com.suscripciones.calendario.pantallas.patrimonio.dentroDe
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.pantallas.patrimonio.momentoDe
import com.suscripciones.calendario.pantallas.patrimonio.sentido
import com.suscripciones.calendario.pantallas.patrimonio.textoVariacion
import com.suscripciones.calendario.pantallas.patrimonio.variacionLeida
import com.suscripciones.calendario.patrimonio.Futuro
import com.suscripciones.calendario.sitio.Boton
import com.suscripciones.calendario.sitio.Donde
import com.suscripciones.calendario.sitio.Icono
import com.suscripciones.calendario.sitio.Leyenda
import com.suscripciones.calendario.sitio.Lienzo
import com.suscripciones.calendario.sitio.Medidor
import com.suscripciones.calendario.sitio.Tono
import com.suscripciones.calendario.sitio.Trazo
import com.suscripciones.calendario.sitio.area
import com.suscripciones.calendario.sitio.linea
import com.suscripciones.calendario.sitio.tonoDe
import java.time.LocalDate
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.disabled
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.attributes.selected
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Option
import org.jetbrains.compose.web.dom.Select
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/*
 * Las piezas de Patrimonio. El móvil tiene este mismo archivo, con las mismas firmas y su propio aspecto.
 */

@Composable
private fun Trozo(texto: String, vararg clases: String) = Span({ classes(*clases) }) { Text(texto) }

/* ── logos ── */

fun tonoDe(e: Emblema): Tono = when (e) {
    is Emblema.Accion -> DEL_TEXTO
    is Emblema.Logo -> e.color?.let { tonoDe(it) }?.let { if (e.blanca) Tono(it.fondo, "#ffffff") else it } ?: DEL_TEXTO
}
private val DEL_TEXTO = Tono("var(--tinta)", "var(--fondo)")

/** El logo o, si no se conoce, la sigla, del tamaño que quepa. */
@Composable
fun Sello(e: Emblema, lado: Int) = when (e) {
    is Emblema.Accion -> Icono(e.icono, lado * 2 / 3)
    is Emblema.Logo -> if (e.trazo != null) Trazo(e.trazo, e.ocupa, lado) else {
        val letra = lado * when (e.sigla.length) { 1 -> 80; 2 -> 55; 3 -> 40; 4 -> 31; else -> 25 } / 100
        Span({ classes("sigla"); attr("aria-hidden", "true"); style { property("width", "${lado}px"); property("font-size", "${letra}px") } }) { Text(e.sigla) }
    }
}
@Composable
fun Insignia(e: Emblema, lado: Int = 34) = tonoDe(e).let { tono ->
    Span({
        classes("insignia"); attr("aria-hidden", "true")
        style { property("width", "${lado}px"); property("height", "${lado}px"); property("border-radius", "${lado * 3 / 10}px"); property("background", tono.fondo); property("color", tono.tinta) }
    }) { Sello(e, lado * 76 / 100) }
}

/* ── huecos ── */

/** Campos seguidos: los separa el formulario. */
@Composable
fun Campos(contenido: @Composable () -> Unit) = contenido()
/** Dos campos que en ancho van uno al lado del otro. */
@Composable
fun Pareja(contenido: @Composable () -> Unit) = Div({ classes("pareja") }) { contenido() }
@Composable
fun Bloque(contenido: @Composable () -> Unit) = Div({ classes("bloque") }) { contenido() }
@Composable
fun Seccion(titulo: String, valor: String? = null, contenido: @Composable () -> Unit) = Bloque {
    if (valor == null) H3 { Text(titulo) } else Div({ classes("fila", "entre") }) { H3 { Text(titulo) }; Trozo(valor, "monto") }
    contenido()
}
/** Para elegir entre muchos. */
@Composable
fun Rejilla(contenido: @Composable () -> Unit) = Div({ classes("rejilla") }) { contenido() }
/** Lo que el tour señala: lo busca por su clase. */
@Composable
fun Hito(clave: String, contenido: @Composable () -> Unit) = Div({ classes("hito", clave) }) { contenido() }
@Composable
fun Tocable(etiqueta: String, alTocar: () -> Unit, contenido: @Composable () -> Unit) = Boton("meta", etiqueta, alTocar) { contenido() }

/** Lo que se busca, arriba, y lo encontrado. */
@Composable
fun ConBuscador(texto: String, ejemplo: String, alEscribir: (String) -> Unit, contenido: @Composable () -> Unit) = Div({ classes("buscador") }) {
    Div({ classes("filtro", "grande") }) {
        Icono("buscar", 19)
        Input(InputType.Search) {
            value(texto); placeholder(ejemplo); attr("aria-label", ejemplo); attr("maxlength", "80"); attr("autocomplete", "off"); attr("spellcheck", "false")
            onInput { alEscribir(it.value) }
            ref { it.focus(); onDispose { } }
        }
    }
    Div({ classes("hallazgos") }) { contenido() }
}

/* ── textos ── */

/** Una explicación de lo que tiene encima. */
@Composable
fun Nota(texto: String?, vivo: Boolean = false) = Pista(texto, vivo)
@Composable
fun Normal(texto: String) = Div { Text(texto) }
@Composable
fun Fuerte(texto: String, vivo: Boolean = false, mal: Boolean = false) = Div({ classes("fuerte"); if (mal) classes("mal"); if (vivo) attr("aria-live", "polite") }) { Text(texto) }
/** Un texto y, si lo hay, el botón que hace algo con él. */
@Composable
fun ConBoton(texto: String, boton: String?, alTocar: () -> Unit) = Div({ classes("fila", "entre") }) {
    Trozo(texto, "suave", "menor")
    if (boton != null) Boton(boton, alTocar = alTocar)
}

/* ── cifras ── */

/** La cifra grande que contesta a lo que se ha venido a preguntar. */
@Composable
fun Respuesta(cifra: String, debajo: String, mal: Boolean = false, encima: String? = null) = Div({ classes("respuesta"); attr("aria-live", "polite") }) {
    if (encima != null) Trozo(encima, "suave")
    Span({ classes("cifra", "grande"); if (mal) classes("mal") }) { Text(cifra) }
    Span({ classes("suave"); if (encima != null) classes("menor") }) { Text(debajo) }
}
/** Lo que se gana o se pierde, con su flecha y su signo: el color solo no basta. */
@Composable
fun Variacion(centimos: Long?, parte: Double?, tapado: Boolean, cuando: String = "", clase: String = "fuerte") {
    val s = sentido(centimos, parte)
    Span({ classes("variacion", clase); if (s < 0) classes("mal"); attr("aria-label", "${variacionLeida(centimos, parte, tapado)} $cuando".trim()) }) {
        if (s != 0) Icono(if (s > 0) "sube" else "cae", 16, 2.5)
        Span { Text("${textoVariacion(centimos, parte, tapado)} $cuando".trim()) }
    }
}
@Composable
fun Dato(nombre: String, valor: String, detalle: String? = null) = Div({ classes("dato") }) {
    Span({ classes("linea-texto") }) { Trozo(nombre, "suave"); if (detalle != null) Trozo(detalle, "suave", "menor", "lineas") }
    Trozo(valor, "fuerte", "monto")
}
/** Lo que va en el sitio de un importe oculto. */
@Composable
fun Puntos() = Span({ classes("fuerte"); attr("role", "img"); attr("aria-label", "Importe oculto") }) { Text(TAPADO) }
@Composable
fun ImporteOculto(debajo: String) = Div({ classes("importe-oculto") }) {
    Span({ classes("puntos"); attr("role", "img"); attr("aria-label", "Importe oculto") }) { Text(TAPADO) }
    Trozo(debajo, "suave")
}

/* ── lo que se escribe ── */

/** Donde se escribe una línea. `teclado`: el que saca el móvil. */
@Composable
private fun Linea(valor: String, ejemplo: String, maximo: Int, teclado: String, mal: Boolean, etiqueta: String? = null, marcarTodo: Boolean = false, alEscribir: (String) -> Unit) = Input(InputType.Text) {
    value(valor); placeholder(ejemplo); attr("maxlength", "$maximo"); attr("autocomplete", "off"); attr("inputmode", teclado)
    if (etiqueta != null) attr("aria-label", etiqueta)
    if (mal) attr("aria-invalid", "true")
    if (marcarTodo) onFocus { it.target.asDynamic().select(); Unit }
    onInput { alEscribir(it.value) }
}
/** La cantidad que se viene a escribir, en grande. */
@Composable
fun Importe(valor: String, etiqueta: String, debajo: String?, fallo: String?, alEscribir: (String) -> Unit) = Div {
    Div({ classes("importe", "suelto") }) { Linea(valor, "0,00", 16, "decimal", fallo != null, etiqueta, alEscribir = alEscribir); Trozo("€", "signo") }
    if (debajo != null) Div({ classes("suave", "bajo-importe") }) { Text(debajo) }
    Fallo(fallo)
}
@Composable
fun Campo(nombre: String, valor: String, ejemplo: String = "", fallo: String? = null, maximo: Int = 40, teclado: Teclado = Teclado.FRASE, alEscribir: (String) -> Unit) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    Linea(valor, ejemplo, maximo, when (teclado) { Teclado.FRASE -> "text"; Teclado.DECIMAL -> "decimal"; Teclado.CORREO -> "email"; Teclado.ENLACE -> "url" }, fallo != null, alEscribir = alEscribir)
    Fallo(fallo)
}
@Composable
fun CampoDia(nombre: String, dia: LocalDate?, @Suppress("UNUSED_PARAMETER") hoy: LocalDate, posibles: ClosedRange<LocalDate>, fallo: String? = null, alElegir: (LocalDate) -> Unit) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    Input(InputType.Date) {
        value(dia?.toString().orEmpty()); attr("min", posibles.start.toString()); attr("max", posibles.endInclusive.toString())
        if (fallo != null) attr("aria-invalid", "true")
        onInput { e -> runCatching { LocalDate.parse(e.value) }.getOrNull()?.takeIf { it in posibles }?.let(alElegir) }
    }
    Fallo(fallo)
}
@Composable
fun <T> Elegir(nombre: String, opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) = key(elegida, opciones.size) {
    Select({ attr("aria-label", nombre); onChange { e -> e.value?.toIntOrNull()?.let { alElegir(opciones[it].first) } } }) {
        // sin nada elegido, que no parezca elegida la primera
        if (opciones.none { it.first == elegida }) Option("-1", { selected(); disabled() }) { Text("Elegir") }
        opciones.forEachIndexed { i, (valor, texto) -> Option("$i", { if (valor == elegida) selected() }) { Text(texto) } }
    }
}
@Composable
fun <T> CampoElegir(nombre: String, opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) = Label(attrs = { classes("campo") }) { Span { Text(nombre) }; Elegir(nombre, opciones, elegida, alElegir) }
/** Donde se escribe un número al lado de algo. `ultima` solo lo usa el teclado del móvil. */
@Composable
fun Casilla(valor: String, etiqueta: String, ejemplo: String, unidad: String, tipo: TipoCasilla, mal: Boolean = false, @Suppress("UNUSED_PARAMETER") ultima: Boolean = false, alEscribir: (String) -> Unit) = when (tipo) {
    TipoCasilla.IMPORTE -> Span({ classes("saldo-caja") }) { Linea(valor, ejemplo, 16, "decimal", mal, etiqueta, true, alEscribir); Trozo(unidad, "suave") }
    TipoCasilla.PORCENTAJE -> Span({ classes("fila", "corta") }) { Linea(valor, ejemplo, 3, "numeric", mal, etiqueta, true) { t -> alEscribir(t.filter { it in '0'..'9' }) }; Text(unidad) }
}

/* ── filas ── */

/** Un título y las líneas que lo explican. */
@Composable
private fun Letras(titulo: String, detalles: List<String>) { Trozo(titulo, "fuerte"); for (d in detalles) Trozo(d, "suave", "menor") }

/** Una línea que lleva a otro sitio: con `valor`, lo que vale; sin él, una flecha. */
@Composable
fun Renglon(emblema: Emblema, titulo: String, detalles: List<String> = emptyList(), valor: String? = null, alTocar: () -> Unit) = Boton("renglon", alTocar = alTocar) {
    Insignia(emblema)
    Span({ classes("renglon-texto") }) { Letras(titulo, detalles) }
    if (valor == null) Icono("seguir", 16) else Trozo(valor, "monto")
}
@Composable
fun Ir(icono: String, titulo: String, detalle: String, alTocar: () -> Unit) = Boton("ir", alTocar = alTocar) {
    Insignia(Emblema.Accion(icono))
    Span({ classes("linea-texto") }) { Letras(titulo, listOf(detalle)) }
    Icono("seguir", 16)
}
/** Algo y, a su lado, donde se escribe lo suyo. */
@Composable
fun Dentro(emblema: Emblema?, titulo: String, detalles: List<String>, debajo: @Composable () -> Unit, contenido: @Composable () -> Unit) = Div({ classes("objetivo") }) {
    Div({ classes("fila", "entre") }) {
        if (emblema != null) Insignia(emblema)
        Span({ classes("linea-texto") }) { Letras(titulo, detalles) }
        contenido()
    }
    debajo()
}
/** Algo apuntado: se toca para corregirlo. `cual`: cómo se dice en voz alta. `aviso`: lo que hay que revisar. */
@Composable
fun Apunte(titulo: String, detalles: List<String>, cual: String = "", corregir: (() -> Unit)? = null, borrar: (() -> Unit)? = null, aviso: String? = null, extra: @Composable () -> Unit = {}) {
    val letras = @Composable { Letras(titulo, detalles); if (aviso != null) Trozo(aviso, "mal", "menor"); extra() }
    if (corregir != null && borrar == null) return Boton("linea", "Corregir $cual", corregir) { Span({ classes("linea-texto") }) { letras() }; Icono("seguir", 16) }
    Div({ classes("linea", "operacion") }) {
        if (corregir == null) Span({ classes("linea-texto") }) { letras() } else Boton("linea-texto", "Corregir $cual", corregir) { letras() }
        if (borrar != null) Boton("icono-boton", "Borrar $cual", borrar) { Icono("borrar", 17) }
    }
}

/* ── tarjetas y botones ── */

/** De qué se trata, con su color. */
@Composable
fun Cartel(emblema: Emblema, nombre: String, detalle: String? = null) = tonoDe(emblema).let { tono ->
    Div({ classes("muestra"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
        Div({ classes("fila") }) { Sello(emblema, 38); Span({ classes("linea-texto") }) { Trozo(nombre, "fuerte"); if (detalle != null) Trozo(detalle, "menor") } }
    }
}
/** Algo que toca hacer, con sus dos respuestas. */
@Composable
fun Aviso(emblema: Emblema?, titulo: String, detalle: String, si: String, alSi: () -> Unit, no: String, alNo: () -> Unit, nota: String? = null) = Div({ classes("aviso-aporte") }) {
    Div({ classes("fila") }) { if (emblema != null) Insignia(emblema, 38); Span({ classes("linea-texto") }) { Letras(titulo, listOf(detalle)) } }
    Div({ classes("fila") }) { BotonFuerte(si, alTocar = alSi); Boton("boton claro", alTocar = alNo) { Text(no) } }
    Pista(nota)
}
@Composable
fun Peligro(texto: String, alTocar: () -> Unit) = Boton("enlace mal centro-boton", alTocar = alTocar) { Icono("borrar", 16); Text(texto) }
/** El botón que borra algo, con su pregunta. */
@Composable
fun Borrable(texto: String, pregunta: String, si: String = texto, alBorrar: () -> Unit) {
    var seguro by remember { mutableStateOf(false) }
    if (seguro) Confirmar(pregunta, si, alNo = { seguro = false }, alSi = alBorrar) else Peligro(texto) { seguro = true }
}

/* ── barras ── */

private fun tanto(parte: Float) = "${(parte.coerceIn(0f, 1f) * 100).toInt()}%"

@Composable
fun BarraDeAvance(nombre: String, parte: Float, tanto: String) { Span({ classes("fila", "entre") }) { H2 { Text(nombre) }; Trozo(tanto, "fuerte") }; Medidor(parte) }
/** Lo que pesa, como barra, y lo que se quiere, como marca. */
@Composable
fun BarraDeReparto(peso: Double, quiere: Int?) = Div({ classes("barra-objetivo") }) {
    Span({ classes("tiene"); style { property("width", tanto(peso.toFloat())) } })
    if (quiere != null) Span({ classes("quiere"); style { property("left", tanto(quiere / 100f)) } })
}
/** Un lado de una comparación, con una barra según lo que vale. */
@Composable
fun BarraComparada(nombre: String, valor: String, rentabilidad: Double, ancho: Float, principal: Boolean) = Div({ classes("barra") }) {
    Span({ classes("fila", "entre") }) { Span { Text(nombre) }; Trozo(valor, "fuerte") }
    Variacion(null, rentabilidad, false, "sobre lo metido", "menor")
    Span({ classes("raya"); if (!principal) classes("floja"); style { property("width", tanto(ancho)) } })
}
/** El año que se mira y las flechas para cambiarlo. */
@Composable
fun PasarAno(ano: Int, anos: IntRange, alCambiar: (Int) -> Unit) = Div({ classes("fila") }) {
    Trozo("$ano", "cifra", "media", "ano")
    for ((icono, nombre, otro) in listOf(Triple("volver", "Año anterior", ano - 1), Triple("seguir", "Año siguiente", ano + 1)))
        Boton("boton cuadrado", nombre, { if (otro in anos) alCambiar(otro) }) { Span({ if (otro !in anos) classes("apagado") }) { Icono(icono) } }
}

/* ── una gráfica ── */

/** Año a año: lo que habría y, a trazos, lo que se habría puesto. Empieza en cero, para que se vea cuánto es cada cosa. */
@Composable
fun CurvaDeFuturo(anos: List<Futuro>, hoy: LocalDate, tapado: Boolean) = Div {
    var elegido by remember(anos) { mutableStateOf<Int?>(null) }; val fin = anos.last(); val visto = elegido?.let(anos::getOrNull) ?: fin
    val tope = maxOf(fin.total, fin.puesto, 1L).toDouble()
    fun y(centimos: Long) = (1 - centimos / tope).toFloat()
    val xs = remember(anos) { anos.indices.map { it.toFloat() / anos.lastIndex } }
    val trazos = remember(anos) {
        val total = anos.mapIndexed { i, a -> Donde(xs[i], y(a.total)) }
        area(total) + linea(anos.mapIndexed { i, a -> Donde(xs[i], y(a.puesto)) }, "g-puesto") + linea(total, "g-vale")
    }
    Div({ classes("lectura") }) { Pista(momentoDe(visto.anos, hoy)); Fuerte("Tendrías ${euros(visto.total, tapado)}"); Normal("Habrías puesto ${euros(visto.puesto, tapado)}") }
    Lienzo(
        180, trazos, xs, { i -> listOf(y(anos[i].total), y(anos[i].puesto)) }, elegido,
        "Gráfica de cómo crecería ${dentroDe(fin.anos)}" + if (tapado) "" else ": de ${euros(anos.first().total)} hoy a ${euros(fin.total)}, de los que habrías puesto ${euros(fin.puesto)}",
        momentoDe(visto.anos, hoy) + if (tapado) "" else ": tendrías ${euros(visto.total)}, habrías puesto ${euros(visto.puesto)}",
    ) { elegido = it }
    Div({ classes("fila", "entre", "suave", "menor") }) { Span { Text("Hoy") }; Span { Text("En ${fin.anos} años") } }
    Leyenda("Lo que tendrías" to "entera", "Lo que habrías puesto" to "trazos")
    Pista("Pasa el ratón o el dedo por la gráfica para ver cada año.")
}
