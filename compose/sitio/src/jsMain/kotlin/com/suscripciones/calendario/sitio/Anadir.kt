package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.AVISOS
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Comparte
import com.suscripciones.calendario.cobros.DIAS_POSIBLES
import com.suscripciones.calendario.cobros.EURO
import com.suscripciones.calendario.cobros.Fallo
import com.suscripciones.calendario.cobros.Formulario
import com.suscripciones.calendario.cobros.Habitual
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.cobros.MONEDAS
import com.suscripciones.calendario.cobros.TIPOS
import com.suscripciones.calendario.cobros.Tipo
import com.suscripciones.calendario.cobros.Unidad
import com.suscripciones.calendario.cobros.vistaDe
import com.suscripciones.calendario.ui.COLORES
import com.suscripciones.calendario.ui.DIBUJOS
import com.suscripciones.calendario.ui.buscarServicios
import java.time.LocalDate
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.onSubmit
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Option
import org.jetbrains.compose.web.dom.Select
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.TextArea

/** El primer paso de una nueva: elegir el servicio o crear una propia. */
@Composable
fun Buscador(alElegir: (Inicio) -> Unit) {
    var texto by remember { mutableStateOf("") }
    val hallados = remember(texto) { buscarServicios(texto) }
    val propia = { alElegir(Inicio(texto.trim(), Categoria.OTROS, Aspecto(dibujo = "card", color = COLORES[0]))) }
    Form(attrs = { classes("buscador"); onSubmit { e -> e.preventDefault(); if (texto.isNotBlank()) buscarServicios(texto).firstOrNull()?.let(alElegir) ?: propia() } }) {
        Div({ classes("filtro", "grande") }) {
            Icono("buscar", 18)
            Input(InputType.Text) { value(texto); placeholder("Busca un servicio"); attr("aria-label", "Busca un servicio"); onInput { texto = it.value }; ref { it.focus(); onDispose { } } }
        }
        Boton("propia", alTocar = propia) {
            Span({ classes("insignia", "negra") }) { Icono("mas", 20, 2.5) }
            Span { Text(if (texto.isBlank()) "Crear una propia" else "Crear «${texto.trim()}»") }
        }
        Div({ classes("servicios") }) {
            for (s in hallados) key(s.nombre) {
                val tono = tonoDe(s.aspecto)
                Button({ classes("servicio"); type(ButtonType.Button); style { property("background", tono.fondo); property("color", tono.tinta) }; onClick { alElegir(s) } }) {
                    Logo(s.aspecto, s.nombre, 28); Span { Text(s.nombre) }
                }
            }
        }
    }
}

@Composable
private fun <T> Opciones(opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) = Div({ classes("chips") }) {
    for ((valor, nombre) in opciones) Button({
        classes("chip"); if (valor == elegida) classes("si"); type(ButtonType.Button); attr("aria-pressed", "${valor == elegida}")
        onClick { alElegir(valor) }
    }) { Text(nombre) }
}

@Composable
private fun <T> Elegir(nombre: String, opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) = key(elegida) {
    Select({ attr("aria-label", nombre); onChange { e -> e.value?.toIntOrNull()?.let { alElegir(opciones[it].first) } } }) {
        opciones.forEachIndexed { i, (valor, texto) -> Option("$i", { if (valor == elegida) attr("selected", "") }) { Text(texto) } }
    }
}

@Composable
private fun Campo(nombre: String, valor: String, ejemplo: String = "", mal: Boolean = false, maximo: Int = 60, teclado: String? = null, alEscribir: (String) -> Unit) = Label(attrs = { classes("campo") }) {
    Span { Text(nombre) }
    Input(InputType.Text) {
        value(valor); placeholder(ejemplo); attr("maxlength", "$maximo"); attr("autocomplete", "off"); if (teclado != null) attr("inputmode", teclado)
        if (mal) attr("aria-invalid", "true"); onInput { alEscribir(it.value) }
    }
}

@Composable
private fun Error(texto: String?) { if (texto != null) Div({ classes("mal", "menor"); attr("role", "alert") }) { Text(texto) } }
@Composable
private fun Pista(texto: String?) { if (texto != null) Div({ classes("suave", "menor") }) { Text(texto) } }

@Composable
fun Rellenar(m: Modelo) {
    val f = m.formulario ?: return
    val subs = m.datos.subs; val hoy = m.hoy
    val v = remember(f, subs, m.datos.tope, m.cambios, hoy) { vistaDe(f, subs, m.datos.tope, m.cambios, hoy) }
    fun error(que: Fallo) = v.fallos[que]?.takeIf { f.intentos > 0 }
    // sobre lo último escrito: dos pulsaciones seguidas no deben pisarse
    fun cambiar(t: (Formulario) -> Formulario) { m.formulario?.let { m.escribir(t(it)) } }
    val tono = tonoDe(f.aspecto)

    Form(attrs = { classes("formulario"); attr("novalidate", ""); onSubmit { it.preventDefault(); m.guardarFormulario() } }) {
        Div({ classes("muestra"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
            Span({ classes("fila") }) { Logo(f.aspecto, f.nombre, 24); Text(f.nombre.ifBlank { "Sin nombre" }) }
            Div({ classes("importe") }) {
                Input(InputType.Text) {
                    value(f.importe); placeholder("0,00"); attr("inputmode", "decimal"); attr("maxlength", "16"); attr("autocomplete", "off")
                    attr("aria-label", if (f.comparte == Comparte.NO) "Importe" else "Precio completo"); if (error(Fallo.IMPORTE) != null) attr("aria-invalid", "true")
                    onInput { e -> cambiar { it.copy(importe = e.value) } }
                    ref { if (f.sub == null) it.focus(); onDispose { } }
                }
                val monedas = listOf(EURO to "€") + MONEDAS.map { (k, x) -> k to "${x.second} ${x.first}" } + if (f.moneda == EURO || f.moneda in MONEDAS) emptyList() else listOf(f.moneda to f.moneda)
                Elegir("Moneda", monedas, f.moneda) { x -> cambiar { it.copy(moneda = x) } }
            }
            if (f.comparte != Comparte.NO) Div { Text("Precio completo") }
            v.cambio?.let { Div { Text(it) } }
            if (v.faltaCambio && !m.sinCambios) Div { Text("Buscando el cambio…") }
        }
        if (v.faltaCambio && m.sinCambios) { Error("No se ha podido consultar el cambio. Revisa la conexión."); Boton(alTocar = m::pedirCambios) { Text("Reintentar") } }
        Error(error(Fallo.IMPORTE))

        Campo("Nombre", f.nombre, "Mi gimnasio", error(Fallo.NOMBRE) != null) { x -> cambiar { it.copy(nombre = x) } }
        Error(error(Fallo.NOMBRE))

        H3 { Text("Tipo") }
        Opciones(TIPOS, f.tipo) { x -> cambiar { it.con(x, hoy) } }
        H3 { Text(v.etiquetaPeriodo) }
        Opciones<Habitual?>(Habitual.entries.map { it to it.nombre.replaceFirstChar(Char::uppercase) } + (null to "Personalizado"), f.habitual) { x -> cambiar { it.copy(habitual = x) } }
        if (f.habitual == null) Div({ classes("fila", "corta") }) {
            Span({ classes("suave") }) { Text(if (f.tipo == Tipo.UNICO) "Durante" else "Cada") }
            Input(InputType.Text) { value(f.cantidad); attr("inputmode", "numeric"); attr("maxlength", "2"); attr("aria-label", "Cantidad"); onInput { e -> cambiar { it.copy(cantidad = e.value.filter { c -> c in '0'..'9' }) } } }
            Elegir("Unidad", Unidad.entries.map { it to it.plural }, f.unidad) { x -> cambiar { it.copy(unidad = x) } }
        }
        Error(error(Fallo.PERIODO))

        H3 { Text("¿La compartes?") }
        Opciones(Comparte.entries.map { it to it.nombre }, f.comparte) { x -> cambiar { it.copy(comparte = x) } }
        if (f.comparte == Comparte.OTRA) Div({ classes("fila", "corta") }) {
            Span({ classes("suave") }) { Text("Yo pago") }
            Input(InputType.Text) { value(f.parte); placeholder("0,00"); attr("inputmode", "decimal"); attr("maxlength", "16"); attr("aria-label", "Tu parte"); onInput { e -> cambiar { it.copy(parte = e.value) } } }
            Span({ classes("suave") }) { Text(v.signo) }
        }
        Error(error(Fallo.PARTE)); Pista(v.tuParte)

        Div({ classes("pareja") }) {
            Label(attrs = { classes("campo") }) {
                Span { Text(v.etiquetaDia) }
                Input(InputType.Date) {
                    value(f.dia.toString()); attr("min", DIAS_POSIBLES.start.toString()); attr("max", DIAS_POSIBLES.endInclusive.toString()); attr("required", "")
                    onInput { e -> runCatching { LocalDate.parse(e.value) }.getOrNull()?.takeIf { it in DIAS_POSIBLES }?.let { dia -> cambiar { it.copy(dia = dia, diaTocado = true) } } }
                }
            }
            Label(attrs = { classes("campo") }) { Span { Text("Aviso") }; Elegir("Aviso", AVISOS, f.aviso) { x -> cambiar { it.copy(aviso = x, avisoTocado = true) } } }
        }
        Error(error(Fallo.DIA)); Pista(v.pistaDia)
        Label(attrs = { classes("campo") }) { Span { Text("Categoría") }; Elegir("Categoría", Categoria.entries.map { it to it.nombre }, f.categoria) { x -> cambiar { it.copy(categoria = x) } } }

        Div({ classes("pareja") }) {
            Campo("Cuenta", f.cuenta, "Correo o usuario", maximo = 80, teclado = "email") { x -> cambiar { it.copy(cuenta = x) } }
            Campo("Web para cancelar", f.web, "Opcional", error(Fallo.WEB) != null, 500, "url") { x -> cambiar { it.copy(web = x) } }
        }
        Error(error(Fallo.WEB))
        Label(attrs = { classes("campo") }) {
            Span { Text("Notas") }
            TextArea(f.notas) { placeholder("Permanencia, número de socio…"); attr("maxlength", "500"); attr("rows", "2"); onInput { e -> cambiar { it.copy(notas = e.value) } } }
        }
        Pista("No guardes aquí contraseñas ni datos de tarjetas.")

        if (f.aspecto.marca == null) {
            H3 { Text("Icono") }
            Div({ classes("iconos") }) {
                for ((dibujo, nombre) in DIBUJOS) Boton(if (f.aspecto.dibujo == dibujo) "icono-opcion si" else "icono-opcion", nombre, { cambiar { it.copy(aspecto = it.aspecto.copy(dibujo = dibujo)) } }) { Icono(dibujo, 20) }
            }
            H3 { Text("Color") }
            Div({ classes("iconos") }) {
                COLORES.forEachIndexed { i, c ->
                    Button({
                        classes("color"); if (f.aspecto.color == c) classes("si"); type(ButtonType.Button); attr("aria-label", "Color ${i + 1}"); style { property("background", c) }
                        onClick { cambiar { it.copy(aspecto = it.aspecto.copy(color = c)) } }
                    })
                }
            }
        }
        Pista(v.nota)
        v.exceso?.let { Div({ classes("mal") }) { Text(it) } }
        Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit) }) { Text(v.boton) }
    }
}
