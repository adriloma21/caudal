package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Pista
import com.suscripciones.calendario.ui.Fallo
import org.jetbrains.compose.web.attributes.type
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.ModeloPatrimonio
import com.suscripciones.calendario.cobros.DIAS_POSIBLES
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.pantallas.patrimonio.cantidadDe
import com.suscripciones.calendario.pantallas.patrimonio.colorNumero
import com.suscripciones.calendario.pantallas.patrimonio.escrita
import com.suscripciones.calendario.pantallas.patrimonio.falloTapado
import com.suscripciones.calendario.pantallas.patrimonio.logoDe
import com.suscripciones.calendario.pantallas.patrimonio.precioDe
import com.suscripciones.calendario.pantallas.patrimonio.selloDe
import com.suscripciones.calendario.pantallas.patrimonio.textoDelPrecio
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.ClaseDeSitio
import com.suscripciones.calendario.patrimonio.CompraDeOrigen
import com.suscripciones.calendario.patrimonio.DECIMALES
import com.suscripciones.calendario.patrimonio.FormularioInversion
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Modo
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.Sitio
import com.suscripciones.calendario.patrimonio.SitioEscrito
import com.suscripciones.calendario.patrimonio.VistaInversion
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.conPrecio
import com.suscripciones.calendario.patrimonio.cuantasSalen
import com.suscripciones.calendario.patrimonio.decimalesDe
import com.suscripciones.calendario.patrimonio.esElImportePedido
import com.suscripciones.calendario.patrimonio.leerDecimal
import com.suscripciones.calendario.patrimonio.posicionDe
import com.suscripciones.calendario.patrimonio.precioQueNoCuadra
import com.suscripciones.calendario.patrimonio.textoCantidad
import com.suscripciones.calendario.patrimonio.textoPrecio
import com.suscripciones.calendario.patrimonio.vistaDe
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.onSubmit
import org.jetbrains.compose.web.attributes.placeholder
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Form
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

private val CLASES = Clase.entries.map { it to it.nombre }
private val TIPOS = listOf(Movimiento.COMPRA to "Compra", Movimiento.VENTA to "Venta")
private val REGALO = Movimiento.REGALO to "Regalo"
private val TRASPASO = Movimiento.ENTRADA to "Traspaso"
private val SITIOS = ClaseDeSitio.entries.map<ClaseDeSitio, Pair<ClaseDeSitio?, String>> { it to it.nombre } + (null to "Sin indicar")
private val MODOS = listOf(Modo.TOTAL to "Cantidad y total", Modo.PRECIO to "Cantidad y precio", Modo.CALCULADA to "Total y precio")
private val CUANTOS = DECIMALES.map { it to "$it" }

/** El primer paso: encontrar el producto o crear uno propio. */
@Composable
fun BuscarInversion(p: ModeloPatrimonio) {
    var texto by remember { mutableStateOf("") }; val nombre = texto.trim(); val hallazgos = p.hallazgos.takeIf { nombre.isNotEmpty() }
    Div({ classes("buscador") }) {
        Div({ classes("filtro", "grande") }) {
            Icono("buscar", 19)
            Input(InputType.Search) {
                value(texto); placeholder("Nombre, sigla o ISIN"); attr("aria-label", "Nombre, sigla o ISIN"); attr("maxlength", "80"); attr("autocomplete", "off"); attr("spellcheck", "false")
                onInput { texto = it.value; p.buscar(it.value) }
                ref { it.focus(); onDispose { } }
            }
        }
        if (nombre.isNotEmpty()) {
            val estado = when { p.buscando -> "Buscando…"; p.sinBusqueda -> "No se ha podido buscar. Revisa la conexión."; hallazgos != null && hallazgos.isEmpty() -> "No se ha encontrado nada. Prueba con la sigla o el ISIN."; else -> null }
            if (estado != null) Div({ classes("suave"); attr("aria-live", "polite") }) { Text(estado) }
            if (p.sinBusqueda && !p.buscando) Div { Boton(alTocar = { p.buscar(texto) }) { Text("Reintentar") } }
        }
        Div({ classes("hallazgos") }) {
            for (h in hallazgos.orEmpty()) key(h.clave) {
                // si ya se tiene, otra compra va a la misma
                val suya = p.patrimonio.activos.find { it.clave == h.clave }
                Boton("renglon", alTocar = { p.elegir(h) }) {
                    InsigniaDe(logoDe(h), selloDe(h.sigla, h.nombre), colorNumero(h), 38)
                    Span({ classes("renglon-texto") }) {
                        Span({ classes("fuerte") }) { Text(h.nombre) }
                        Span({ classes("suave", "menor") }) { Text(listOfNotNull(h.clase.nombre, h.sigla, h.mercado).joinToString(" · ")) }
                        if (suya != null) Span({ classes("suave", "menor") }) { Text(if (p.traspasando && suya.clase == Clase.FONDO) "Ya lo tienes: apunta aquí el traspaso" else "Ya la tienes: apunta otra compra") }
                    }
                    Icono("seguir", 16)
                }
            }
        }
        if (nombre.isEmpty() && !p.traspasando) {
            Ir("banco", "Dinero en un banco", "Su saldo lo escribes tú") { p.abrir(HojaPatrimonio.Bancos) }
            Ir("moneda", "Una deuda", "Hipoteca o préstamo: se resta") { p.abrir(HojaPatrimonio.Deuda()) }
        }
        // la última: con un ISIN escrito, arriba parecería el resultado
        Ir("mas", if (nombre.isEmpty()) "Crear una propia" else "Crear «$nombre»", "Su precio lo pones tú") { p.elegirPropio(texto.trim()) }
        Div({ classes("suave", "menor") }) { Text("Al buscar se envía ese texto a Yahoo Finance (a través del intermediario de Caudal) y a CoinGecko, nunca cuánto tienes.") }
    }
}

/** De qué producto se trata, con su color. */
@Composable
private fun Quien(f: FormularioInversion) {
    val a = f.activo; val h = f.hallazgo; val nombre = a?.nombre ?: h?.nombre ?: f.nombre.ifBlank { "Sin nombre" }
    val color = if (a != null) colorNumero(a) else h?.let { colorNumero(it) }
    val tono = color?.let { tonoDe(it) } ?: Tono("var(--tinta)", "var(--fondo)")
    Div({ classes("muestra"); style { property("background", tono.fondo); property("color", tono.tinta) } }) {
        Div({ classes("fila") }) {
            Sello(if (a != null) logoDe(a) else h?.let { logoDe(it) }, selloDe(a?.sigla ?: h?.sigla, nombre), 38)
            Span({ classes("linea-texto") }) { Span({ classes("fuerte") }) { Text(nombre) }; Span({ classes("menor") }) { Text((a?.clase ?: h?.clase ?: f.clase).nombre) } }
        }
    }
}

/** Una compra, una venta o un traspaso que llega: nuevo o corregido. */
@Composable
fun ApuntarInversion(p: ModeloPatrimonio) {
    val f = p.formulario ?: return
    // lo que llega ya escrito, al corregir o al apuntar la aportación del mes, sale de lo guardado
    val relleno = remember { f.corrige != null || f.importe.isNotBlank() || f.cantidad.isNotBlank() }
    if (relleno && p.tapado) {
        Quien(f)
        ImporteOculto("lo que hay apuntado")
        MostrarImportes(p)
        return
    }
    val v = remember(f, p.hoy) { vistaDe(f, p.hoy, "nueva") }; val probado = f.intentos > 0
    val venta = f.tipo == Movimiento.VENTA; val calculada = f.modo == Modo.CALCULADA; val traspaso = f.tipo == Movimiento.ENTRADA; val regalo = f.tipo == Movimiento.REGALO
    val cripto = f.clase == Clase.CRIPTO
    // sobre lo último escrito: dos pulsaciones seguidas no deben pisarse
    fun cambiar(t: (FormularioInversion) -> FormularioInversion) { p.formulario?.let { p.escribir(t(it)) } }
    fun fallo(texto: String?) = texto.takeIf { probado }

    Form(attrs = { classes("formulario"); attr("novalidate", ""); onSubmit { it.preventDefault(); p.guardarFormulario() } }) {
        Quien(f)
        if (f.activo != null) {
            H3 { Text("Tipo") }
            Opciones(if (f.clase == Clase.FONDO) TIPOS + TRASPASO else if (cripto) TIPOS + REGALO else TIPOS, f.tipo) { x -> cambiar { it.conTipo(x) } }
        } else {
            if (f.hallazgo == null) {
                Campo("Nombre", f.nombre, "Mi fondo", maximo = 80) { x -> cambiar { it.copy(nombre = x) } }
                Fallo(fallo(v.falloNombre))
                H3 { Text("Clase") }
                Opciones(CLASES, f.clase) { x -> cambiar { it.copy(clase = x, decimales = decimalesDe(x), tipo = if (x != it.clase) Movimiento.COMPRA else it.tipo) } }
            }
            if (f.clase == Clase.FONDO || cripto) {
                H3 { Text("Tipo") }
                Opciones(TIPOS.take(1) + if (cripto) REGALO else TRASPASO, f.tipo) { x -> cambiar { it.conTipo(x) } }
            }
        }
        if (regalo) Pista("Para bonos y promociones: criptos que te dieron sin pagarlas. No suman a lo que has puesto; todo lo que valgan cuenta como ganancia.")
        if (traspaso) DeDonde(p, f, v, probado)

        CampoDia(if (traspaso) "Día del traspaso" else "Día", f.dia, DIAS_POSIBLES.start..p.hoy) { x -> cambiar { it.copy(dia = x) } }
        Fallo(fallo(v.falloDia))
        H3 { Text("Lo que sabes") }
        Opciones(MODOS, f.modo) { x -> cambiar { it.con(x) } }
        if (!calculada) {
            Campo(if (venta) "Cuántas vendiste" else if (traspaso) "Cuántas llegaron" else if (regalo) "Cuántas te dieron" else "Cuántas compraste", f.cantidad, "0", fallo(v.falloCantidad) != null, 24, "decimal") { x -> cambiar { it.copy(cantidad = x) } }
            Fallo(fallo(falloTapado(v.falloCantidad, p.tapado && venta)))
        }
        val hay = v.disponible
        if (venta && hay != null) Div({ classes("fila", "entre") }) {
            Span({ classes("suave", "menor") }) { Text("Ese día tenías ${cantidadDe(hay, p.tapado)}") }
            // «todo» escribiría la cantidad que está oculta
            if (hay.signum() > 0 && !calculada && !p.tapado) Boton(alTocar = { cambiar { it.copy(cantidad = escrita(hay)) } }) { Text("Vender todo") }
        }
        val fondo = f.clase == Clase.FONDO && !venta
        Campo(
            if (fondo) when (f.modo) { Modo.PRECIO -> "Valor liquidativo"; Modo.TOTAL -> "Importe neto en euros"; Modo.CALCULADA -> if (traspaso) "Importe del traspaso" else "Lo que pediste invertir" }
            else if (f.modo == Modo.PRECIO) "Precio en euros" else if (regalo) "Lo que valía en euros" else "Total en euros",
            f.importe, "0,00", fallo(v.falloImporte) != null, 24, "decimal",
        ) { x -> cambiar { it.copy(importe = x) } }
        Fallo(fallo(v.falloImporte))
        if (calculada) {
            Campo(if (fondo) "Valor liquidativo" else "Precio de cada una", f.otro, "0,00", fallo(v.falloPrecio) != null, 24, "decimal") { x -> cambiar { it.copy(otro = x) } }
            Fallo(fallo(v.falloPrecio))
        }
        if (!traspaso && !regalo) Campo("Comisión en euros", f.comision, "Opcional", fallo(v.falloComision) != null, 16, "decimal") { x -> cambiar { it.copy(comision = x) } }
        Fallo(fallo(v.falloComision))
        Pista(
            if (traspaso) "Lo que llegó a este fondo, como sale en la orden. Algunos bancos la llaman «Alta switch»."
            else if (fondo) if (calculada) "El valor liquidativo sale en la orden ya ejecutada." else "Sale en la orden ya ejecutada. No es lo que pediste invertir: el banco puede invertir algo menos."
            else if (regalo) "Lo que valía el día que te lo dieron, por ejemplo 50 € en BTC."
            else if (f.modo != Modo.PRECIO) "El total, sin la comisión." else null,
        )
        // lo que costó en el otro fondo no se ha escrito aquí: con los importes tapados, no se enseña
        v.calculo?.takeIf { !(p.tapado && f.desde != null) }?.let { Div({ classes("fuerte"); attr("aria-live", "polite") }) { Text(it) } }
        val o = v.operacion; val real = o?.let { precioQueNoCuadra(it, p.serieDelFormulario) }
        if (o != null && real != null) {
            val valia = "el ${diaCorto(o.dia)} cada una valía unos ${textoPrecio(real)}"
            Fallo(if (f.modo == Modo.TOTAL) "No cuadra: $valia. Con ese total serían unas ${textoCantidad(cuantasSalen(o, real))}, no ${textoCantidad(o.cantidad)}." else "Ese precio no cuadra: $valia.")
            Div { Boton(alTocar = { cambiar { it.conPrecio(real) } }) { Text(if (f.modo == Modo.TOTAL) "Calcular la cantidad" else "Usar ese precio") } }
        } else if (o != null && f.modo == Modo.TOTAL && esElImportePedido(o, f.clase, p.serieDelFormulario)) Fallo("Ese total parece lo que pediste invertir. Pon el importe neto de la orden, que suele ser algo menos.")
        if (calculada) {
            Fallo(fallo(falloTapado(v.falloCantidad, p.tapado && venta)))
            H3 { Text("Decimales") }
            Opciones(CUANTOS, f.decimales) { x -> cambiar { it.copy(decimales = x) } }
            Pista(if (cripto) "Los mismos con los que tu exchange enseña la cantidad, para que cuadre." else "Los mismos con los que tu banco enseña la cantidad, para que cuadre. Lo que no llega para otra más no se invierte.")
        }
        if (cripto) DondeEsta(p, f, fallo(v.falloSitio))
        // con algo mal más arriba, que se note al pulsar
        if (probado && v.operacion == null) Fallo("Falta algo: revisa lo marcado arriba.")
        Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit) }) {
            Text(if (f.corrige != null) "Guardar cambios" else if (venta) "Guardar venta" else if (regalo) "Guardar regalo" else if (traspaso) "Guardar traspaso" else "Guardar compra")
        }
    }
}

/** En qué exchange o en qué wallet está. */
@Composable
private fun DondeEsta(p: ModeloPatrimonio, f: FormularioInversion, fallo: String?) {
    fun cambiar(t: (SitioEscrito) -> SitioEscrito) { p.formulario?.let { p.escribir(it.copy(sitio = t(it.sitio))) } }
    val s = f.sitio; val clase = s.clase
    H3 { Text(if (f.tipo == Movimiento.VENTA) "Desde dónde vendiste" else "Dónde están") }
    Opciones(SITIOS, clase) { x -> if (x != clase) cambiar { SitioEscrito(x) } }
    if (clase != null) {
        val cuales = Sitio.entries.filter { it.clase == clase }.map<Sitio, Pair<String?, String>> { it.clave to it.nombre } + (clase.clave to clase.otro)
        CampoElegir(if (clase == ClaseDeSitio.WALLET) "Wallet" else "Exchange", cuales, s.cual) { x -> cambiar { it.copy(cual = x) } }
        if (s.esOtro) Campo("Nombre", s.nombre, if (clase == ClaseDeSitio.WALLET) "Mi wallet" else "Mi exchange") { x -> cambiar { it.copy(nombre = x) } }
        Fallo(fallo)
    }
    if (f.tipo != Movimiento.VENTA) Pista("Si luego las mueves, apúntalo en «Mover de sitio», en su ficha. No cuenta como venta.")
}

/** El fondo del que viene: uno de los que están, y se descuenta de él, o las compras que se hicieron en otro. */
@Composable
private fun DeDonde(p: ModeloPatrimonio, f: FormularioInversion, v: VistaInversion, probado: Boolean) {
    val suya = f.activo?.id; val clave = f.clave
    fun cambiar(t: (FormularioInversion) -> FormularioInversion) { p.formulario?.let { p.escribir(t(it)) } }
    val fondos = p.patrimonio.activos.filter { it.clase == Clase.FONDO && it.id != suya && (clave == null || it.clave != clave) }
    H3 { Text("De dónde viene") }
    if (fondos.isNotEmpty()) Opciones(fondos.map<Activo, Pair<String?, String>> { it.id to it.nombre } + (null to "Otro que no está aquí"), f.desde?.id) { id ->
        cambiar { it.copy(desde = fondos.find { a -> a.id == id }, salen = if (id == it.desde?.id) it.salen else "") }
    }
    if (f.desde != null) {
        Campo("Cuántas salieron", f.salen, "0", probado && v.falloSalen != null, 24, "decimal") { x -> cambiar { it.copy(salen = x) } }
        Fallo(falloTapado(v.falloSalen, p.tapado).takeIf { probado })
        val hay = v.enOrigen
        if (hay != null) Div({ classes("fila", "entre") }) {
            Span({ classes("suave", "menor") }) { Text("Ese día tenías ${cantidadDe(hay, p.tapado)}") }
            if (hay.signum() > 0 && !p.tapado) Boton(alTocar = { cambiar { it.copy(salen = escrita(hay)) } }) { Text("Todas") }
        }
        Pista("Salen primero las que compraste antes. No cuenta como venta.")
    } else {
        val varias = f.compras.size > 1
        fun poner(i: Int, t: (CompraDeOrigen) -> CompraDeOrigen) = cambiar { x -> x.copy(compras = x.compras.mapIndexed { n, c -> if (n == i) t(c) else c }) }
        Pista("Cuándo compraste el fondo de origen y lo que te costó, con comisión. Tu banco lo guarda aunque lo hayas traspasado.")
        f.compras.forEachIndexed { i, c ->
            val fallos = v.fallosDeOrigen.getOrNull(i).takeIf { probado }
            Div({ classes("pareja") }) {
                CampoDia(if (varias) "Día de la compra ${i + 1}" else "Día de la compra", c.dia, DIAS_POSIBLES.start..p.hoy) { x -> poner(i) { it.copy(dia = x) } }
                Campo("Lo que te costó en euros", c.coste, "0,00", fallos?.coste != null, 24, "decimal") { x -> poner(i) { it.copy(coste = x) } }
            }
            Fallo(fallos?.dia); Fallo(fallos?.coste)
            if (varias) {
                Campo("Participaciones de aquel fondo", c.cantidad, "0", fallos?.cantidad != null, 24, "decimal") { x -> poner(i) { it.copy(cantidad = x) } }
                Fallo(fallos?.cantidad)
                Div { Boton("enlace", alTocar = { cambiar { x -> x.copy(compras = x.compras.filterIndexed { n, _ -> n != i }) } }) { Text("Quitar esta compra") } }
            }
        }
        Div { Boton(alTocar = { cambiar { it.copy(compras = it.compras + CompraDeOrigen()) } }) { Text("Añadir otra compra") } }
    }
}

/** A qué fondo llegó un traspaso: uno de los que están u otro. */
@Composable
fun ElegirDestino(p: ModeloPatrimonio) {
    Pista("Un traspaso conserva la fecha y el coste de lo que compraste. Elige el fondo que tienes ahora.")
    for (a in p.patrimonio.activos.filter { it.clase == Clase.FONDO }) key(a.id) {
        Boton("renglon", alTocar = { p.traspasarA(a) }) { InsigniaActivo(a, 38); Span({ classes("renglon-texto", "fuerte") }) { Text(a.nombre) }; Icono("seguir", 16) }
    }
    Ir("buscar", "Otro fondo", "Búscalo por su nombre o ISIN") { p.traspasarA(null) }
}

/** El precio que escribe la persona. */
@Composable
fun PonerPrecio(p: ModeloPatrimonio, a: Activo) {
    var escrito by remember(a.id) { mutableStateOf("") }; var probado by remember(a.id) { mutableStateOf(false) }
    val mal = probado && leerDecimal(escrito) == null
    val actual = remember(a, p.mercado, p.cambios, p.hoy) { posicionDe(a, p.mercado, p.cambios, p.hoy).precio }
    if (actual != null && p.tapado) {
        Div({ classes("fuerte") }) { Text(a.nombre) }
        ImporteOculto("lo que vale cada una")
        MostrarImportes(p)
        return
    }
    Form(attrs = {
        classes("formulario")
        onSubmit { it.preventDefault(); probado = true; leerDecimal(escrito)?.let { precio -> p.ponerPrecio(a, precio); p.cerrar() } }
    }) {
        Div({ classes("fuerte") }) { Text(a.nombre) }
        ImporteGrande(escrito, "Precio de cada una en euros", mal, { escrito = it }, foco = true)
        Div({ classes("suave") }) { Text("lo que vale hoy cada una") }
        if (mal) Fallo("Escribe un precio, por ejemplo 12,50")
        actual?.let { Pista("Ahora se usa ${precioDe(it.precio, p.tapado)}. ${textoDelPrecio(it, p.hoy)}.") }
        Button({ classes("boton", "negro", "guardar"); type(ButtonType.Submit) }) { Text("Guardar precio") }
    }
}
