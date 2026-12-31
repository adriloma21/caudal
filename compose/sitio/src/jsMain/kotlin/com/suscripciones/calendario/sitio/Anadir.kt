package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Pista
import com.suscripciones.calendario.ui.Fallo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.ui.SERVICIOS
import com.suscripciones.calendario.cobros.borradorDe
import com.suscripciones.calendario.cobros.Rapida
import com.suscripciones.calendario.cobros.AVISOS
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Comparte
import com.suscripciones.calendario.cobros.QuienPaga
import com.suscripciones.calendario.cobros.camposDeNombre
import com.suscripciones.calendario.cobros.conNombre
import com.suscripciones.calendario.cobros.formasDePago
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
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.TextArea
import org.w3c.dom.HTMLElement

/** El primer paso de una nueva: elegir el servicio o crear una propia. Con `marcadas` (no es null) se marcan varias. */
@Composable
fun Buscador(m: Modelo) {
    var texto by remember { mutableStateOf("") }
    val hallados = remember(texto) { buscarServicios(texto) }
    val marcadas = m.marcadas; val varias = marcadas != null
    fun propia() = Inicio(texto.trim(), Categoria.OTROS, Aspecto(dibujo = "card", color = COLORES[0]))
    // marcada o elegida, según lo que se esté haciendo
    fun tocar(s: Inicio) { if (m.marcadas != null) m.marcar(s) else m.nueva(s) }
    // «Crear» añade la escrita a las marcadas; para quitarla está su casilla
    fun tocarPropia() { if (m.marcadas == null) m.nueva(propia()) else if (texto.isNotBlank()) { val p = propia(); if (p !in m.marcadas.orEmpty()) m.marcar(p); texto = "" } }
    Form(attrs = { classes("buscador"); onSubmit { e -> e.preventDefault(); if (texto.isNotBlank()) buscarServicios(texto).firstOrNull()?.let { tocar(it); if (m.marcadas != null) texto = "" } ?: tocarPropia() } }) {
        Div({ classes("filtro", "grande") }) {
            Icono("buscar", 18)
            Input(InputType.Text) { value(texto); placeholder("Busca un servicio"); attr("aria-label", "Busca un servicio"); onInput { texto = it.value }; ref { it.focus(); onDispose { } } }
        }
        Boton("propia pide-varias", alTocar = { m.elegirVarias(!varias) }) {
            Span({ classes("insignia", "de-varias") }) { Icono(if (varias) "cerrar" else "lista", 20) }
            Span { Text(if (varias) "Volver a elegir de una en una" else "Añadir varias de golpe") }
        }
        Button({
            classes("propia"); type(ButtonType.Button); onClick { tocarPropia() }
            // sin nombre no se puede marcar: en la lista de varias no habría dónde ponérselo
            if (varias && texto.isBlank()) attr("disabled", "")
        }) {
            Span({ classes("insignia", "negra") }) { Icono("mas", 20, 2.5) }
            Span { Text(if (texto.isNotBlank()) "Crear «${texto.trim()}»" else if (varias) "Para una propia, escribe su nombre arriba" else "Crear una propia") }
        }
        Div({ classes("servicios") }) {
            // las propias ya marcadas no están entre los servicios: van delante, para verlas y poder quitarlas
            for (s in marcadas.orEmpty().filter { it !in SERVICIOS }) key("propia:${s.nombre}") { Servicio(s, true) { tocar(s) } }
            for (s in hallados) key(s.nombre) { Servicio(s, marcadas?.contains(s)) { tocar(s) } }
        }
        if (marcadas != null) Button({ classes("boton", "negro", "seguir-varias"); type(ButtonType.Button); if (marcadas.isEmpty()) attr("disabled", ""); onClick { m.seguirConLasMarcadas() } }) {
            Text(if (marcadas.isEmpty()) "Toca las que tengas" else "Seguir con ${marcadas.size}")
        }
    }
}

/** Un servicio. `marcada`: null si no se están marcando. */
@Composable
private fun Servicio(s: Inicio, marcada: Boolean?, alTocar: () -> Unit) {
    val tono = tonoDe(s.aspecto)
    Button({
        classes("servicio"); type(ButtonType.Button); style { property("background", tono.fondo); property("color", tono.tinta) }; onClick { alTocar() }
        if (marcada != null) { attr("role", "checkbox"); attr("aria-checked", "$marcada") }
    }) {
        Logo(s.aspecto, s.nombre, 28); Span { Text(s.nombre) }
        if (marcada == true) Span({ classes("elegida"); attr("aria-hidden", "true") }) { Icono("elegido", 16, 2.5) }
    }
}

private val CADAS = Habitual.entries.map { it to "Cada ${it.nombre}" }

/** Las marcadas en el buscador, con lo único que no se puede adivinar de cada una. */
@Composable
fun Varias(m: Modelo) {
    val hoy = m.hoy; val intentos = m.intentosVarias
    var hoja by remember { mutableStateOf<HTMLElement?>(null) }
    // al guardar con algo sin poner, lleva hasta lo primero que falta
    LaunchedEffect(intentos) { if (intentos > 0) hoja?.querySelector("[role=alert]")?.asDynamic()?.scrollIntoView(js("({ block: 'center' })")) }
    Form(attrs = { classes("formulario"); attr("novalidate", ""); onSubmit { it.preventDefault(); m.guardarVarias() }; ref { e -> hoja = e; onDispose { hoja = null } } }) {
        Pista("Pon lo que pagas y el día del cobro. Si ya lo pagaste, el día en que lo pagaste. Lo demás lo cambias después tocando cada una.")
        m.varias.forEachIndexed { i, r ->
            key(r.inicio) {
                val mal = intentos > 0 && borradorDe(r, hoy) == null
                // sobre lo último escrito: dos pulsaciones seguidas no deben pisarse
                fun cambiar(t: (Rapida) -> Rapida) { m.varias.getOrNull(i)?.let { m.escribirRapida(i, t(it)) } }
                Div({ classes("rapida") }) {
                    Div({ classes("fila") }) {
                        Logo(r.inicio.aspecto, r.inicio.nombre, 28)
                        Span({ classes("fuerte", "nombre-rapida") }) { Text(r.inicio.nombre) }
                        Boton("icono-boton", "Quitar ${r.inicio.nombre}", { m.quitarRapida(i) }) { Icono("cerrar", 18, 2.25) }
                    }
                    Div({ classes("fila", "corta", "importe-rapido") }) {
                        Input(InputType.Text) {
                            value(r.importe); placeholder("0,00"); attr("inputmode", "decimal"); attr("maxlength", "16"); attr("autocomplete", "off")
                            attr("aria-label", "Importe de ${r.inicio.nombre}"); if (mal) attr("aria-invalid", "true")
                            onInput { e -> cambiar { it.copy(importe = e.value) } }
                        }
                        Span({ classes("suave") }) { Text("€") }
                        Elegir("Cada cuánto se cobra ${r.inicio.nombre}", CADAS, r.cada) { x -> cambiar { it.copy(cada = x) } }
                    }
                    if (mal) Fallo("Escribe un importe, por ejemplo 12,99")
                    CampoDia("Fecha de pago", r.dia, DIAS_POSIBLES) { x -> cambiar { it.copy(dia = x) } }
                }
            }
        }
        Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit) }) { Text(if (m.varias.size == 1) "Añadir suscripción" else "Añadir ${m.varias.size} suscripciones") }
    }
}

@Composable
fun Rellenar(m: Modelo) {
    val f = m.formulario ?: return
    val subs = m.datos.subs; val hoy = m.hoy
    val v = remember(f, subs, m.datos.ajustes.tope, m.cambios, hoy) { vistaDe(f, subs, m.datos.ajustes.tope, m.cambios, hoy) }
    fun error(que: Fallo) = v.fallos[que]?.takeIf { f.intentos > 0 }
    // sobre lo último escrito: dos pulsaciones seguidas no deben pisarse
    fun cambiar(t: (Formulario) -> Formulario) { m.formulario?.let { m.escribir(t(it)) } }
    val tono = tonoDe(f.aspecto)
    var hoja by remember { mutableStateOf<HTMLElement?>(null) }
    // al guardar con algo mal, lleva hasta lo primero que haya que corregir
    LaunchedEffect(f.intentos) { if (f.intentos > 0 && v.borrador == null) hoja?.querySelector("[role=alert]")?.asDynamic()?.scrollIntoView(js("({ block: 'center' })")) }

    Form(attrs = { classes("formulario"); attr("novalidate", ""); onSubmit { it.preventDefault(); m.guardarFormulario() }; ref { e -> hoja = e; onDispose { hoja = null } } }) {
        Div({ classes("muestra"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
            Span({ classes("fila") }) { Logo(f.aspecto, f.nombre, 24); Text(f.nombre.ifBlank { "Sin nombre" }) }
            Div({ classes("importe") }) {
                Input(InputType.Text) {
                    value(f.importe); placeholder("0,00"); attr("inputmode", "decimal"); attr("maxlength", "16"); attr("autocomplete", "off")
                    attr("aria-label", if (f.comparte == Comparte.NO) "Importe" else "Precio completo"); if (error(Fallo.IMPORTE) != null) attr("aria-invalid", "true")
                    onInput { e -> cambiar { it.copy(importe = e.value) } }
                    ref { if (f.sub == null) it.focus(); onDispose { } }
                }
                val monedas = listOf(EURO to "Euros (€)") + MONEDAS.map { (k, x) -> k to "${x.first} (${x.second})" } + if (f.moneda == EURO || f.moneda in MONEDAS) emptyList() else listOf(f.moneda to f.moneda)
                Elegir("Moneda", monedas, f.moneda) { x -> cambiar { it.copy(moneda = x) } }
            }
            if (f.comparte != Comparte.NO) Div { Text("Precio completo") }
            v.cambio?.let { Div { Text(it) } }
            if (v.faltaCambio && !m.sinCambios) Div { Text("Buscando el cambio…") }
        }
        if (v.faltaCambio && m.sinCambios) { Fallo("No se ha podido consultar el cambio. Revisa la conexión."); Boton(alTocar = m::pedirCambios) { Text("Reintentar") } }
        Fallo(error(Fallo.IMPORTE))

        H3 { Text("Tipo") }
        Opciones(TIPOS, f.tipo) { x -> cambiar { it.con(x, hoy) } }
        H3 { Text(v.etiquetaPeriodo) }
        Opciones<Habitual?>(Habitual.entries.map { it to it.nombre.replaceFirstChar(Char::uppercase) } + (null to "Personalizado"), f.habitual) { x -> cambiar { it.copy(habitual = x) } }
        if (f.habitual == null) Div({ classes("fila", "corta") }) {
            Span({ classes("suave") }) { Text(if (f.tipo == Tipo.UNICO) "Durante" else "Cada") }
            Input(InputType.Text) { value(f.cantidad); attr("inputmode", "numeric"); attr("maxlength", "2"); attr("aria-label", "Cantidad"); onInput { e -> cambiar { it.copy(cantidad = e.value.filter { c -> c in '0'..'9' }) } } }
            Elegir("Unidad", Unidad.entries.map { it to it.plural }, f.unidad) { x -> cambiar { it.copy(unidad = x) } }
        }
        Fallo(error(Fallo.PERIODO))

        H3 { Text("¿La compartes?") }
        Opciones(Comparte.entries.map { it to it.nombre }, f.comparte) { x -> cambiar { it.copy(comparte = x) } }
        if (f.comparte == Comparte.OTRA) Div({ classes("fila", "corta") }) {
            Span({ classes("suave") }) { Text("Mi parte") }
            Input(InputType.Text) { value(f.parte); placeholder("0,00"); attr("inputmode", "decimal"); attr("maxlength", "16"); attr("aria-label", "Tu parte"); onInput { e -> cambiar { it.copy(parte = e.value) } } }
            Span({ classes("suave") }) { Text(v.signo) }
        }
        Fallo(error(Fallo.PARTE)); Pista(v.tuParte)

        if (f.comparte != Comparte.NO) {
            H3 { Text("¿Quién la paga?") }
            Opciones<QuienPaga?>(QuienPaga.entries.map { it to it.nombre }, f.paga) { x -> cambiar { it.copy(paga = x) } }
            val casillas = camposDeNombre(f)
            if (casillas.isNotEmpty()) Div({ classes("los-nombres") }) {
                Pista("¿Quién te devuelve su parte? Es opcional: con nombres, apuntas quién te ha pagado.")
                casillas.forEachIndexed { i, nombre -> Campo("Persona ${i + 1}", nombre, "Nombre", maximo = 30) { x -> cambiar { it.conNombre(i, x) } } }
                if (f.comparte == Comparte.OTRA) Pista("Lo que no pagas tú se reparte a partes iguales entre quienes apuntes.")
            }
            if (f.paga == QuienPaga.OTRO && f.sub?.gente?.isNotEmpty() == true) Pista("Al guardar se borran los nombres apuntados y lo que te debían.")
        }

        Campo("Nombre", f.nombre, "Mi gimnasio", error(Fallo.NOMBRE) != null) { x -> cambiar { it.copy(nombre = x) } }
        Fallo(error(Fallo.NOMBRE))

        Div({ classes("pareja", "los-detalles") }) {
            Label(attrs = { classes("campo") }) {
                Span { Text(v.etiquetaDia) }
                Input(InputType.Date) {
                    value(f.dia.toString()); attr("min", DIAS_POSIBLES.start.toString()); attr("max", DIAS_POSIBLES.endInclusive.toString()); attr("required", "")
                    onInput { e -> runCatching { LocalDate.parse(e.value) }.getOrNull()?.takeIf { it in DIAS_POSIBLES }?.let { dia -> cambiar { it.copy(dia = dia, diaTocado = true) } } }
                }
            }
            Label(attrs = { classes("campo") }) { Span { Text("Aviso") }; Elegir("Aviso", AVISOS, f.aviso) { x -> cambiar { it.copy(aviso = x, avisoTocado = true) } } }
        }
        Fallo(error(Fallo.DIA)); Pista(v.pistaDia)
        Label(attrs = { classes("campo", "la-categoria") }) { Span { Text("Categoría") }; Elegir("Categoría", Categoria.entries.map { it to it.nombre }, f.categoria) { x -> cambiar { it.copy(categoria = x) } } }

        Div({ classes("se-paga") }) {
            Campo("Se paga con", f.pago, "Visa, nómina…", maximo = 30) { x -> cambiar { it.copy(pago = x) } }
            val usadas = remember(subs, hoy) { formasDePago(subs, hoy) }
            // otro toque sobre la elegida la quita
            if (usadas.isNotEmpty()) Opciones(usadas.map { it to it }, usadas.find { it.equals(f.pago.trim(), ignoreCase = true) }.orEmpty()) { x -> cambiar { it.copy(pago = if (it.pago.trim().equals(x, ignoreCase = true)) "" else x) } }
        }

        Div({ classes("pareja") }) {
            Campo("Cuenta", f.cuenta, "Correo o usuario", maximo = 80, teclado = "email") { x -> cambiar { it.copy(cuenta = x) } }
            Campo("Web para cancelar", f.web, "Opcional", error(Fallo.WEB) != null, 500, "url") { x -> cambiar { it.copy(web = x) } }
        }
        Fallo(error(Fallo.WEB))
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
