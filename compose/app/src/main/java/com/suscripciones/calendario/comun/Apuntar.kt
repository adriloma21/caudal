package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.DIAS_POSIBLES
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.pantallas.patrimonio.*
import com.suscripciones.calendario.patrimonio.*
import com.suscripciones.calendario.patrimonio.Dato
import com.suscripciones.calendario.patrimonio.Fallos
import com.suscripciones.calendario.patrimonio.Sitio
import com.suscripciones.calendario.ui.*
import java.math.BigDecimal
import kotlin.random.Random

/* Lo que se apunta de una inversión: compras, ventas, traspasos, regalos, su precio, dividendos y cambios de sitio. */

private val CLASES = Clase.entries.map { it to it.nombre }
private val SITIOS = ClaseDeSitio.entries.map { it to it.nombre }
private val MODOS = listOf(Modo.TOTAL to "Cantidad y total", Modo.PRECIO to "Cantidad y precio", Modo.CALCULADA to "Total y precio")
private val CUANTOS = DECIMALES.map { it to "$it" }

/** Cómo se dice cada movimiento. */
internal class Palabras(val nombre: String, val cual: String, val este: String, val cuantas: String)
internal val Movimiento.palabras get() = when (this) {
    Movimiento.COMPRA -> Palabras("compra", "la compra", "esta compra", "Cuántas compraste")
    Movimiento.VENTA -> Palabras("venta", "la venta", "esta venta", "Cuántas vendiste")
    Movimiento.REGALO -> Palabras("regalo", "el regalo", "este regalo", "Cuántas te dieron")
    Movimiento.ENTRADA, Movimiento.SALIDA -> Palabras("traspaso", "el traspaso", "este traspaso", "Cuántas llegaron")
}

private fun nuevoId(letra: Char) = "$letra${Random.nextLong().toULong().toString(36)}"

/* ── buscar ── */

/** El primer paso: encontrar el producto o crear uno propio. */
@Composable
internal fun Buscar(m: Mesa) {
    var texto by rememberSaveable { mutableStateOf("") }; val nombre = texto.trim(); val hallazgos = m.hallazgos?.takeIf { nombre.isNotEmpty() }
    ConBuscador(texto, "Nombre, sigla o ISIN", { texto = it; m.buscar(it) }) {
        if (nombre.isNotEmpty()) {
            val fallo = m.sinBusqueda && !m.buscando
            Pista(if (m.buscando) "Buscando…" else if (fallo) "No se ha podido buscar. Revisa la conexión." else if (hallazgos?.isEmpty() == true) "No se ha encontrado nada. Prueba con la sigla o el ISIN." else null, vivo = true)
            if (fallo) Botones { Boton("Reintentar") { m.buscar(texto) } }
        }
        for (h in hallazgos.orEmpty()) key(h.clave) {
            // si ya se tiene, otra compra va a la misma
            val suya = m.patrimonio.activos.find { it.clave == h.clave }
            Renglon(emblemaDe(h), h.nombre, listOfNotNull(
                listOfNotNull(h.clase.nombre, h.sigla, h.mercado).joinToString(" · "),
                suya?.let { if (m.traspasando && it.clase == Clase.FONDO) "Ya lo tienes: apunta aquí el traspaso" else "Ya la tienes: apunta otra compra" },
            )) { m.elegir(h) }
        }
        if (nombre.isEmpty() && !m.traspasando) {
            Ir("banco", "Dinero en un banco", "Su saldo lo escribes tú") { m.abrir(HojaPatrimonio.Bancos) }
            Ir("moneda", "Una deuda", "Hipoteca o préstamo: se resta") { m.abrir(HojaPatrimonio.Deuda()) }
        }
        // la última: con un ISIN escrito, arriba parecería el resultado
        Ir("mas", if (nombre.isEmpty()) "Crear una propia" else "Crear «$nombre»", "Su precio lo pones tú") { m.elegirPropio(texto.trim()) }
        Nota(AL_BUSCAR)
    }
}

/* ── una compra, una venta, un regalo o un traspaso ── */

@Composable
internal fun Apuntar(f: FormularioInversion, m: Mesa) {
    val nombre = f.activo?.nombre ?: f.hallazgo?.nombre ?: f.nombre.ifBlank { "Sin nombre" }
    Cartel(f.activo?.let(::emblemaDe) ?: f.hallazgo?.let(::emblemaDe) ?: Emblema.Logo(selloDe(null, nombre)), nombre, (f.activo?.clase ?: f.hallazgo?.clase ?: f.clase).nombre)
    // lo que llega ya escrito, al corregir o al apuntar la aportación del mes, sale de lo guardado
    val relleno = rememberSaveable { f.corrige != null || f.importe.isNotBlank() || f.cantidad.isNotBlank() }
    if (relleno && m.tapado) return Tapado("lo que hay apuntado", m)
    val v = remember(f, m.hoy) { vistaDe(f, m.hoy, "nueva") }; val palabras = f.tipo.palabras
    val venta = f.tipo == Movimiento.VENTA; val calculada = f.modo == Modo.CALCULADA; val traspaso = f.tipo == Movimiento.ENTRADA
    // sobre lo último escrito: dos pulsaciones seguidas no deben pisarse
    fun cambiar(t: (FormularioInversion) -> FormularioInversion) { m.formulario?.let { m.escribir(t(it)) } }
    val fallos = v.fallos.si(f.intentos > 0); val falloCantidad = falloTapado(fallos[Dato.CANTIDAD], m.tapado && venta)

    Formulario("Guardar ${if (f.corrige != null) "cambios" else palabras.nombre}", alMandar = m::guardarFormulario) {
        QueEs(f, fallos, ::cambiar)
        if (f.tipo == Movimiento.REGALO) Pista("Para bonos y promociones: criptos que te dieron sin pagarlas. No suman a lo que has puesto; todo lo que valgan cuenta como ganancia.")
        if (traspaso) DeDonde(f, v, m, ::cambiar)
        CampoDia(if (traspaso) "Día del traspaso" else "Día", f.dia, m.hoy, DIAS_POSIBLES.start..m.hoy, fallos[Dato.DIA]) { x -> cambiar { it.copy(dia = x) } }
        Seccion("Lo que sabes") { Opciones(MODOS, f.modo) { x -> cambiar { it.con(x) } } }
        Cifras(f, v, fallos, falloCantidad, m, ::cambiar)
        if (calculada) Decimales(f, falloCantidad, ::cambiar)
        if (f.clase == Clase.CRIPTO) Seccion(if (venta) "Desde dónde vendiste" else "Dónde están") {
            ElegirSitio(f.sitio, true, fallos[Dato.SITIO]) { t -> cambiar { it.copy(sitio = t(it.sitio)) } }
            if (!venta) Nota("Si luego las mueves, apúntalo en «Mover de sitio», en su ficha. No cuenta como venta.")
        }
    }
}

/** Cómo se llama y qué es, si aún no está en la app, y qué se apunta. */
@Composable
private fun QueEs(f: FormularioInversion, fallos: Fallos, cambiar: ((FormularioInversion) -> FormularioInversion) -> Unit) {
    if (f.activo == null && f.hallazgo == null) {
        Campo("Nombre", f.nombre, "Mi fondo", fallos[Dato.NOMBRE], 80) { x -> cambiar { it.copy(nombre = x) } }
        Seccion("Clase") { Opciones(CLASES, f.clase) { x -> cambiar { it.copy(clase = x, decimales = decimalesDe(x), tipo = if (x != it.clase) Movimiento.COMPRA else it.tipo) } } }
    }
    val tipos = listOfNotNull(
        Movimiento.COMPRA to "Compra", (Movimiento.VENTA to "Venta").takeIf { f.activo != null },
        when (f.clase) { Clase.FONDO -> Movimiento.ENTRADA to "Traspaso"; Clase.CRIPTO -> Movimiento.REGALO to "Regalo"; Clase.ETF, Clase.ACCION, Clase.OTRO -> null },
    )
    if (tipos.size > 1) Seccion("Tipo") { Opciones(tipos, f.tipo) { x -> cambiar { it.conTipo(x) } } }
}

@Composable
private fun Cifras(f: FormularioInversion, v: VistaInversion, fallos: Fallos, falloCantidad: String?, m: Mesa, cambiar: ((FormularioInversion) -> FormularioInversion) -> Unit) = Campos {
    val calculada = f.modo == Modo.CALCULADA
    if (!calculada) Campo(f.tipo.palabras.cuantas, f.cantidad, "0", falloCantidad, 24, teclado = Teclado.DECIMAL) { x -> cambiar { it.copy(cantidad = x) } }
    // «todo» escribiría la cantidad que está oculta
    v.disponible?.let { hay -> Tenias(hay, "", "Vender todo".takeUnless { calculada }, m) { x -> cambiar { it.copy(cantidad = x) } } }
    Campo(nombreDelImporte(f), f.importe, "0,00", fallos[Dato.IMPORTE], 24, teclado = Teclado.DECIMAL) { x -> cambiar { it.copy(importe = x) } }
    if (calculada) Campo(if (f.deBanco) "Valor liquidativo" else "Precio de cada una", f.otro, "0,00", fallos[Dato.PRECIO], 24, teclado = Teclado.DECIMAL) { x -> cambiar { it.copy(otro = x) } }
    if (f.tipo == Movimiento.COMPRA || f.tipo == Movimiento.VENTA) Campo("Comisión en euros", f.comision, "Opcional", fallos[Dato.COMISION], 16, teclado = Teclado.DECIMAL) { x -> cambiar { it.copy(comision = x) } }
    Nota(notaDelImporte(f))
    // lo que costó en el otro fondo no se ha escrito aquí: con los importes tapados, no se enseña
    v.calculo?.takeUnless { m.tapado && f.desde != null }?.let { Fuerte(it, vivo = true) }
    v.operacion?.let { NoCuadra(it, f, m, cambiar) }
}

@Composable
private fun Decimales(f: FormularioInversion, fallo: String?, cambiar: ((FormularioInversion) -> FormularioInversion) -> Unit) = Seccion("Decimales") {
    Fallo(fallo)
    Opciones(CUANTOS, f.decimales) { x -> cambiar { it.copy(decimales = x) } }
    Nota(if (f.clase == Clase.CRIPTO) "Los mismos con los que tu exchange enseña la cantidad, para que cuadre." else "Los mismos con los que tu banco enseña la cantidad, para que cuadre. Lo que no llega para otra más no se invierte.")
}

/** Lo que llega a un fondo: se escribe con las palabras de la orden del banco. */
private val FormularioInversion.deBanco get() = clase == Clase.FONDO && tipo != Movimiento.VENTA
private fun nombreDelImporte(f: FormularioInversion) = when (f.modo) {
    Modo.PRECIO -> if (f.deBanco) "Valor liquidativo" else "Precio en euros"
    Modo.TOTAL -> if (f.deBanco) "Importe neto en euros" else if (f.tipo == Movimiento.REGALO) "Lo que valía en euros" else "Total en euros"
    Modo.CALCULADA -> if (f.deBanco) { if (f.tipo == Movimiento.ENTRADA) "Importe del traspaso" else "Lo que pediste invertir" } else if (f.tipo == Movimiento.REGALO) "Lo que valía en euros" else "Total en euros"
}
private fun notaDelImporte(f: FormularioInversion) = when {
    f.tipo == Movimiento.ENTRADA -> "Lo que llegó a este fondo, como sale en la orden. Algunos bancos la llaman «Alta switch»."
    f.deBanco -> if (f.modo == Modo.CALCULADA) "El valor liquidativo sale en la orden ya ejecutada." else "Sale en la orden ya ejecutada. No es lo que pediste invertir: el banco puede invertir algo menos."
    f.tipo == Movimiento.REGALO -> "Lo que valía el día que te lo dieron, por ejemplo 50 € en BTC."
    else -> "El total, sin la comisión.".takeIf { f.modo != Modo.PRECIO }
}

/** Lo escrito no casa con lo que valía ese día. */
@Composable
private fun NoCuadra(o: Operacion, f: FormularioInversion, m: Mesa, cambiar: ((FormularioInversion) -> FormularioInversion) -> Unit) {
    val total = f.modo == Modo.TOTAL; val real = remember(o, m.serieDelFormulario) { precioQueNoCuadra(o, m.serieDelFormulario) }
    if (real != null) {
        val valia = "el ${diaCorto(o.dia)} cada una valía unos ${textoPrecio(real)}"
        Fallo(if (total) "No cuadra: $valia. Con ese total serían unas ${textoCantidad(cuantasSalen(o, real))}, no ${textoCantidad(o.cantidad)}." else "Ese precio no cuadra: $valia.")
        Botones { Boton(if (total) "Calcular la cantidad" else "Usar ese precio") { cambiar { it.conPrecio(real) } } }
    } else if (total && esElImportePedido(o, f.clase, m.serieDelFormulario)) Fallo("Ese total parece lo que pediste invertir. Pon el importe neto de la orden, que suele ser algo menos.")
}

/** Los fallos no se enseñan hasta que se intenta guardar. */
private fun Fallos.si(verlos: Boolean): Fallos = if (verlos) this else emptyMap()

/** Cuántas había ese día y el botón que las escribe todas. */
@Composable
private fun Tenias(hay: BigDecimal, donde: String, boton: String?, m: Mesa, poner: (String) -> Unit) =
    ConBoton("Ese día tenías ${cantidadDe(hay, m.tapado)}$donde", boton.takeIf { hay.signum() > 0 && !m.tapado }) { poner(escrita(hay)) }

/** En qué exchange o en qué wallet. `sinIndicar`: también se puede no decir. */
@Composable
private fun ElegirSitio(s: SitioEscrito, sinIndicar: Boolean, fallo: String?, cambiar: ((SitioEscrito) -> SitioEscrito) -> Unit) {
    val clase = s.clase; val wallet = clase == ClaseDeSitio.WALLET
    Opciones<ClaseDeSitio?>(if (sinIndicar) SITIOS + (null to "Sin indicar") else SITIOS, clase) { x -> if (x != clase) cambiar { SitioEscrito(x) } }
    if (clase != null) {
        CampoElegir(if (wallet) "Wallet" else "Exchange", Sitio.entries.filter { it.clase == clase }.map { it.clave to it.nombre } + (clase.clave to clase.otro), s.cual) { x -> cambiar { it.copy(cual = x) } }
        if (s.esOtro) Campo("Nombre", s.nombre, if (wallet) "Mi wallet" else "Mi exchange") { x -> cambiar { it.copy(nombre = x) } }
    }
    Fallo(fallo)
}

/** El fondo del que viene: uno de los que están, y se descuenta de él, o las compras que se hicieron en otro. */
@Composable
private fun DeDonde(f: FormularioInversion, v: VistaInversion, m: Mesa, cambiar: ((FormularioInversion) -> FormularioInversion) -> Unit) = Seccion("De dónde viene") {
    val fallos = v.fallos.si(f.intentos > 0)
    val fondos = m.patrimonio.activos.filter { it.clase == Clase.FONDO && it.id != f.activo?.id && (f.clave == null || it.clave != f.clave) }
    if (fondos.isNotEmpty()) Opciones(fondos.map { it.id to it.nombre } + (null to "Otro que no está aquí"), f.desde?.id) { id ->
        cambiar { it.copy(desde = fondos.find { a -> a.id == id }, salen = if (id == it.desde?.id) it.salen else "") }
    }
    if (f.desde != null) {
        Campo("Cuántas salieron", f.salen, "0", falloTapado(fallos[Dato.SALEN], m.tapado), 24, teclado = Teclado.DECIMAL) { x -> cambiar { it.copy(salen = x) } }
        v.enOrigen?.let { hay -> Tenias(hay, "", "Todas", m) { x -> cambiar { it.copy(salen = x) } } }
        return@Seccion Pista("Salen primero las que compraste antes. No cuenta como venta.")
    }
    val varias = f.compras.size > 1
    fun poner(i: Int, t: (CompraDeOrigen) -> CompraDeOrigen) = cambiar { x -> x.copy(compras = x.compras.mapIndexed { n, c -> if (n == i) t(c) else c }) }
    Nota("Cuándo compraste el fondo de origen y lo que te costó, con comisión. Tu banco lo guarda aunque lo hayas traspasado.")
    f.compras.forEachIndexed { i, c ->
        val suyos = v.fallosDeOrigen.getOrNull(i).orEmpty().si(f.intentos > 0)
        Pareja {
            CampoDia(if (varias) "Día de la compra ${i + 1}" else "Día de la compra", c.dia, m.hoy, DIAS_POSIBLES.start..m.hoy, suyos[Dato.DIA]) { x -> poner(i) { it.copy(dia = x) } }
            Campo("Lo que te costó en euros", c.coste, "0,00", suyos[Dato.IMPORTE], 24, teclado = Teclado.DECIMAL) { x -> poner(i) { it.copy(coste = x) } }
        }
        if (varias) {
            Campo("Participaciones de aquel fondo", c.cantidad, "0", suyos[Dato.CANTIDAD], 24, teclado = Teclado.DECIMAL) { x -> poner(i) { it.copy(cantidad = x) } }
            Botones { Boton("Quitar esta compra") { cambiar { x -> x.copy(compras = x.compras.filterIndexed { n, _ -> n != i }) } } }
        }
    }
    Botones { Boton("Añadir otra compra") { cambiar { it.copy(compras = it.compras + CompraDeOrigen()) } } }
}

/** A qué fondo llegó un traspaso: uno de los que están u otro. */
@Composable
internal fun ElegirDestino(m: Mesa) {
    Pista("Un traspaso conserva la fecha y el coste de lo que compraste. Elige el fondo que tienes ahora.")
    Filas {
        for (a in m.patrimonio.activos) if (a.clase == Clase.FONDO) key(a.id) { Renglon(emblemaDe(a), a.nombre) { m.traspasarA(a) } }
        Ir("buscar", "Otro fondo", "Búscalo por su nombre o ISIN") { m.traspasarA(null) }
    }
}

/* ── su precio ── */

@Composable
fun posicionDe(a: Activo, m: Mesa): Posicion = remember(a, m.mercado, m.cambios, m.hoy) { posicionDe(a, m.mercado, m.cambios, m.hoy) }

/** El precio que escribe la persona. */
@Composable
internal fun PonerPrecio(a: Activo, m: Mesa) {
    var escrito by rememberSaveable(a.id) { mutableStateOf("") }; var probado by rememberSaveable(a.id) { mutableStateOf(false) }
    val actual = posicionDe(a, m).precio
    Fuerte(a.nombre)
    if (actual != null && m.tapado) return Tapado("lo que vale cada una", m)
    Formulario("Guardar precio", alMandar = { probado = true; leerDecimal(escrito)?.let { m.ponerPrecio(a, it); m.cerrar() } }) {
        Importe(escrito, "Precio de cada una en euros", "lo que vale hoy cada una", "Escribe un precio, por ejemplo 12,50".takeIf { probado && leerDecimal(escrito) == null }) { escrito = it }
        Pista(actual?.let { "Ahora se usa ${precioDe(it.precio, m.tapado)}. ${textoDelPrecio(it, m.hoy)}." })
    }
}

/* ── un dividendo ── */

/** Apuntar un dividendo de `a` o corregir el que tiene ese `id`. */
@Composable
internal fun HojaDividendo(a: Activo, id: String?, m: Mesa) {
    val antes = a.dividendos.find { it.id == id }
    Fuerte(a.nombre)
    if (antes != null && m.tapado) return Tapado("lo que te llegó el ${fechaCompleta(antes.dia)}", m)
    val suyo = rememberSaveable(a.id, id) { id ?: nuevoId('d') }
    var neto by rememberSaveable(a.id, id) { mutableStateOf(antes?.let { comoSeEscribe(it.neto) }.orEmpty()) }
    var retencion by rememberSaveable(a.id, id) { mutableStateOf(antes?.takeIf { it.retencion > 0 }?.let { comoSeEscribe(it.retencion) }.orEmpty()) }
    var dia by rememberSaveable(a.id, id) { mutableStateOf(antes?.dia ?: m.hoy) }
    var probado by rememberSaveable(a.id, id) { mutableStateOf(false) }
    fun vista() = vistaDividendo(a, dia, neto, retencion, m.hoy, suyo, antes)
    Formulario(if (antes == null) "Guardar dividendo" else "Guardar cambios", alMandar = { probado = true; vista().dividendo?.let { d -> m.guardar { conDividendo(it, a.id, d) }; m.cerrar() } }) {
        val v = vista(); val fallos = v.fallos.si(probado)
        Campos {
            CampoDia("Día en que llegó", dia, m.hoy, DIAS_POSIBLES.start..m.hoy, v.fallos[Dato.DIA]) { dia = it }
            Campo("Lo que te llegó en euros", neto, "0,00", fallos[Dato.IMPORTE], 16, teclado = Teclado.DECIMAL) { neto = it }
            Campo("Retención en euros", retencion, "Opcional", fallos[Dato.RETENCION], 16, teclado = Teclado.DECIMAL) { retencion = it }
            v.dividendo?.takeIf { it.retencion > 0 && !m.tapado }?.let { Fuerte("Antes de la retención eran ${euros(it.neto + it.retencion)}") }
            Nota("La retención es lo que Hacienda se quedó antes de que te llegara el dinero. Si no la sabes, déjala en blanco.")
        }
    }
    if (antes != null) Borrable("Borrar", "¿Borrar este dividendo del ${fechaCompleta(antes.dia)}?") { m.guardar { sinDividendo(it, a.id, antes.id) }; m.cerrar() }
}

/* ── mover criptos de sitio ── */

/** Pasar criptos de un sitio a otro: nueva o, con `id`, corregida. */
@Composable
internal fun HojaMudanza(a: Activo, id: String?, m: Mesa) {
    val antes = a.mudanzas.find { it.id == id }
    Fuerte(a.nombre)
    if (antes != null && m.tapado) return Tapado("las que moviste", m)
    var f by rememberSaveable(a.id, id) { mutableStateOf(formularioDeMudanza(a, m.hoy, antes)) }
    var probado by rememberSaveable(a.id, id) { mutableStateOf(false) }
    val suyo = rememberSaveable(a.id, id) { id ?: nuevoId('m') }
    fun vista() = vistaDeMudanza(a, f, m.hoy, suyo)
    Pista("Para cuando pasas criptos de un exchange a tu wallet, o al revés. No es una venta: no ganas ni pierdes nada.")
    Formulario(if (id == null) "Guardar cambio de sitio" else "Guardar cambios", alMandar = { probado = true; vista().mudanza?.let { nueva -> m.guardar { conMudanza(it, a.id, nueva) }; m.cerrar() } }) {
        val v = vista(); val fallos = v.fallos.si(probado); val mudanza = v.mudanza; val llegan = v.llegan
        Campos {
            CampoDia("Día", f.dia, m.hoy, DIAS_POSIBLES.start..m.hoy, fallos[Dato.DIA]) { f = f.copy(dia = it) }
            CampoElegir("Salen de", (porLugar(a.copy(mudanzas = a.mudanzas.filter { it.id != suyo })).partes.map { it.first } + f.de).distinct().map { it to comoSeLlama(it) }, f.de) { f = f.copy(de = it) }
            Campo("Cuántas salen", f.cantidad, "0", falloTapado(fallos[Dato.CANTIDAD], m.tapado), 24, teclado = Teclado.DECIMAL) { f = f.copy(cantidad = it) }
            Tenias(v.disponible, " allí", "Todas", m) { f = f.copy(cantidad = it) }
        }
        Seccion("Van a") { ElegirSitio(f.a, false, fallos[Dato.DESTINO]) { t -> f = f.copy(a = t(f.a)) } }
        Campos {
            Campo("Comisión de red", f.comision, "Opcional", fallos[Dato.COMISION], 24, teclado = Teclado.DECIMAL) { f = f.copy(comision = it) }
            Nota("Lo que se queda por el camino, en ${a.sigla ?: "la propia cripto"} y contado dentro de las que salen.")
            if (mudanza != null && llegan != null) Fuerte("Llegan ${textoCantidad(llegan)} a ${comoSeLlama(mudanza.a)}", vivo = true)
        }
    }
}
