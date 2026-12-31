package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.ui.CampoElegir
import com.suscripciones.calendario.patrimonio.SitioEscrito
import com.suscripciones.calendario.patrimonio.Sitio
import com.suscripciones.calendario.patrimonio.ClaseDeSitio
import com.suscripciones.calendario.patrimonio.esElImportePedido
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.patrimonio.textoCantidad
import com.suscripciones.calendario.patrimonio.textoPrecio
import com.suscripciones.calendario.patrimonio.conPrecio
import com.suscripciones.calendario.patrimonio.cuantasSalen
import com.suscripciones.calendario.patrimonio.precioQueNoCuadra
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.DIAS_POSIBLES
import com.suscripciones.calendario.pantallas.ImporteGrande
import com.suscripciones.calendario.pantallas.Signo
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.DECIMALES
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.CompraDeOrigen
import com.suscripciones.calendario.patrimonio.FormularioInversion
import com.suscripciones.calendario.patrimonio.VistaInversion
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Modo
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.decimalesDe
import com.suscripciones.calendario.patrimonio.leerDecimal
import com.suscripciones.calendario.patrimonio.posicionDe
import com.suscripciones.calendario.patrimonio.vistaDe
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CampoDia
import com.suscripciones.calendario.ui.CampoTexto
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.tintaSobre

private val CLASES = Clase.entries.map { it to it.nombre }
private val TIPOS = listOf(Movimiento.COMPRA to "Compra", Movimiento.VENTA to "Venta")
private val REGALO = Movimiento.REGALO to "Regalo"
private val TRASPASO = Movimiento.ENTRADA to "Traspaso"
private val SITIOS = ClaseDeSitio.entries.map<ClaseDeSitio, Pair<ClaseDeSitio?, String>> { it to it.nombre } + (null to "Sin indicar")
private val MODOS = listOf(Modo.TOTAL to "Cantidad y total", Modo.PRECIO to "Cantidad y precio", Modo.CALCULADA to "Total y precio")
private val CUANTOS = DECIMALES.map { it to "$it" }

/** Una compra, una venta o un traspaso que llega: nuevo o corregido. */
@Composable
internal fun Apuntar(f: FormularioInversion, m: Mesa) {
    // lo que llega ya escrito, al corregir o al apuntar la aportación del mes, sale de lo guardado
    val relleno = rememberSaveable { f.corrige != null || f.importe.isNotBlank() || f.cantidad.isNotBlank() }
    if (relleno && m.tapado) {
        Quien(f)
        ImporteOculto("lo que hay apuntado")
        MostrarImportes(m)
        return
    }
    val v = remember(f, m.hoy) { vistaDe(f, m.hoy, "nueva") }; val probado = f.intentos > 0; val alCambiar = m::escribir; val venta = f.tipo == Movimiento.VENTA; val calculada = f.modo == Modo.CALCULADA; val traspaso = f.tipo == Movimiento.ENTRADA; val regalo = f.tipo == Movimiento.REGALO; val cripto = f.clase == Clase.CRIPTO
    val fallos = listOf(v.falloNombre, v.falloDia, falloTapado(v.falloCantidad, m.tapado && venta), v.falloImporte, v.falloComision, v.falloPrecio, falloTapado(v.falloSalen, m.tapado), v.fallosDeOrigen.firstNotNullOfOrNull { it.dia ?: it.coste ?: it.cantidad }, v.falloSitio)
    // al guardar con algo mal, lleva hasta lo primero que haya que corregir
    val sitios = remember { List(fallos.size) { BringIntoViewRequester() } }
    LaunchedEffect(f.intentos) { if (probado) fallos.indexOfFirst { it != null }.takeIf { it >= 0 }?.let { sitios[it].bringIntoView() } }
    @Composable fun fallo(i: Int) = Fallo(fallos[i].takeIf { probado })

    Quien(f)
    if (f.activo != null) Column { Titulo("Tipo", Modifier.padding(bottom = 8.dp)); Opciones(if (f.clase == Clase.FONDO) TIPOS + TRASPASO else if (cripto) TIPOS + REGALO else TIPOS, f.tipo) { alCambiar(f.conTipo(it)) } }
    else { if (f.hallazgo == null) {
        Column { CampoTexto("Nombre", f.nombre, Modifier.bringIntoViewRequester(sitios[0]), "Mi fondo", maximo = 80) { alCambiar(f.copy(nombre = it)) }; fallo(0) }
        Column { Titulo("Clase", Modifier.padding(bottom = 8.dp)); Opciones(CLASES, f.clase) { alCambiar(f.copy(clase = it, decimales = decimalesDe(it), tipo = Movimiento.COMPRA.takeIf { _ -> it != f.clase } ?: f.tipo)) } }
    }
    if (f.clase == Clase.FONDO || cripto) Column { Titulo("Tipo", Modifier.padding(bottom = 8.dp)); Opciones(TIPOS.take(1) + if (cripto) REGALO else TRASPASO, f.tipo) { alCambiar(f.conTipo(it)) } } }
    if (regalo) Suave("Para bonos y promociones: criptos que te dieron sin pagarlas. No suman a lo que has puesto; todo lo que valgan cuenta como ganancia.", tamano = 14.sp)
    if (traspaso) DeDonde(f, v, m, probado, sitios[6], sitios[7])
    Column {
        CampoDia(if (traspaso) "Día del traspaso" else "Día", f.dia, m.hoy, DIAS_POSIBLES.start..m.hoy, Modifier.bringIntoViewRequester(sitios[1])) { alCambiar(f.copy(dia = it)) }
        fallo(1)
        Titulo("Lo que sabes", Modifier.padding(top = 16.dp, bottom = 8.dp)); Opciones(MODOS, f.modo) { alCambiar(f.con(it)) }
        if (!calculada) {
            CampoTexto(if (venta) "Cuántas vendiste" else if (traspaso) "Cuántas llegaron" else if (regalo) "Cuántas te dieron" else "Cuántas compraste", f.cantidad, Modifier.padding(top = 8.dp).bringIntoViewRequester(sitios[2]), "0", DECIMAL, 24) { alCambiar(f.copy(cantidad = it)) }
            fallo(2)
        }
        val hay = v.disponible
        if (venta && hay != null) Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Suave("Ese día tenías ${cantidadDe(hay, m.tapado)}", Modifier.weight(1f), 14.sp, cifras = true)
            // «todo» escribiría la cantidad que está oculta
            if (hay.signum() > 0 && !calculada && !m.tapado) Boton("Vender todo") { alCambiar(f.copy(cantidad = escrita(hay))) }
        }
    }
    val fondo = f.clase == Clase.FONDO && !venta
    Column {
        CampoTexto(if (fondo) when (f.modo) { Modo.PRECIO -> "Valor liquidativo"; Modo.TOTAL -> "Importe neto en euros"; Modo.CALCULADA -> if (traspaso) "Importe del traspaso" else "Lo que pediste invertir" } else if (f.modo == Modo.PRECIO) "Precio en euros" else if (regalo) "Lo que valía en euros" else "Total en euros", f.importe, Modifier.bringIntoViewRequester(sitios[3]), "0,00", DECIMAL, 24) { alCambiar(f.copy(importe = it)) }
        fallo(3)
        if (calculada) { CampoTexto(if (fondo) "Valor liquidativo" else "Precio de cada una", f.otro, Modifier.bringIntoViewRequester(sitios[5]), "0,00", DECIMAL, 24) { alCambiar(f.copy(otro = it)) }; fallo(5) }
        if (!traspaso && !regalo) CampoTexto("Comisión en euros", f.comision, Modifier.bringIntoViewRequester(sitios[4]), "Opcional", DECIMAL, 16) { alCambiar(f.copy(comision = it)) }
        fallo(4)
        if (traspaso) Suave("Lo que llegó a este fondo, como sale en la orden. Algunos bancos la llaman «Alta switch».", Modifier.padding(top = 8.dp), 14.sp)
        else if (fondo) Suave(if (calculada) "El valor liquidativo sale en la orden ya ejecutada." else "Sale en la orden ya ejecutada. No es lo que pediste invertir: el banco puede invertir algo menos.", Modifier.padding(top = 8.dp), 14.sp)
        else if (regalo) Suave("Lo que valía el día que te lo dieron, por ejemplo 50 € en BTC.", Modifier.padding(top = 8.dp), 14.sp)
        else if (f.modo != Modo.PRECIO) Suave("El total, sin la comisión.", Modifier.padding(top = 8.dp), 14.sp)
        // lo que costó en el otro fondo no se ha escrito aquí: con los importes tapados, no se enseña
        v.calculo?.takeIf { !(m.tapado && f.desde != null) }?.let { Texto(it, Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }, peso = 600, cifras = true) }
        val o = v.operacion; val real = remember(o, m.serieDelFormulario) { o?.let { precioQueNoCuadra(it, m.serieDelFormulario) } }
        if (o != null && real != null) Column(Modifier.padding(top = 12.dp), Arrangement.spacedBy(10.dp)) {
            val valia = "el ${diaCorto(o.dia)} cada una valía unos ${textoPrecio(real)}"
            Fallo(if (f.modo == Modo.TOTAL) "No cuadra: $valia. Con ese total serían unas ${textoCantidad(cuantasSalen(o, real))}, no ${textoCantidad(o.cantidad)}." else "Ese precio no cuadra: $valia.")
            Boton(if (f.modo == Modo.TOTAL) "Calcular la cantidad" else "Usar ese precio") { alCambiar(f.conPrecio(real)) }
        }
        else if (o != null && f.modo == Modo.TOTAL && esElImportePedido(o, f.clase, m.serieDelFormulario)) Fallo("Ese total parece lo que pediste invertir. Pon el importe neto de la orden, que suele ser algo menos.")
        if (calculada) {
            Column(Modifier.bringIntoViewRequester(sitios[2])) { fallo(2) }
            Titulo("Decimales", Modifier.padding(top = 16.dp, bottom = 8.dp)); Opciones(CUANTOS, f.decimales) { alCambiar(f.copy(decimales = it)) }
            Suave(if (cripto) "Los mismos con los que tu exchange enseña la cantidad, para que cuadre." else "Los mismos con los que tu banco enseña la cantidad, para que cuadre. Lo que no llega para otra más no se invierte.", Modifier.padding(top = 8.dp), 14.sp)
        }
    }
    if (cripto) DondeEsta(f, m, sitios[8]) { fallo(8) }
    Principal(if (f.corrige != null) "Guardar cambios" else if (venta) "Guardar venta" else if (regalo) "Guardar regalo" else if (traspaso) "Guardar traspaso" else "Guardar compra", Modifier.fillMaxWidth(), alTocar = m::guardarFormulario)
}

/** En qué exchange o en qué wallet está. */
@Composable
private fun DondeEsta(f: FormularioInversion, m: Mesa, alSitio: BringIntoViewRequester, fallo: @Composable () -> Unit) = Column(Modifier.bringIntoViewRequester(alSitio)) {
    val s = f.sitio; val clase = s.clase
    Titulo(if (f.tipo == Movimiento.VENTA) "Desde dónde vendiste" else "Dónde están", Modifier.padding(bottom = 8.dp))
    Opciones(SITIOS, clase) { if (it != clase) m.escribir(f.copy(sitio = SitioEscrito(it))) }
    if (clase != null) {
        val cuales = remember(clase) { Sitio.entries.filter { it.clase == clase }.map<Sitio, Pair<String?, String>> { it.clave to it.nombre } + (clase.clave to clase.otro) }
        CampoElegir(if (clase == ClaseDeSitio.WALLET) "Wallet" else "Exchange", cuales, s.cual, Modifier.padding(top = 8.dp), "Elegir") { m.escribir(f.copy(sitio = s.copy(cual = it))) }
        if (s.esOtro) CampoTexto("Nombre", s.nombre, ejemplo = if (clase == ClaseDeSitio.WALLET) "Mi wallet" else "Mi exchange") { m.escribir(f.copy(sitio = s.copy(nombre = it))) }
        fallo()
    }
    if (f.tipo != Movimiento.VENTA) Suave("Si luego las mueves, apúntalo en «Mover de sitio», en su ficha. No cuenta como venta.", Modifier.padding(top = 8.dp), 14.sp)
}

/** El fondo del que viene: uno de los que están, y se descuenta de él, o las compras que se hicieron en otro. */
@Composable
private fun DeDonde(f: FormularioInversion, v: VistaInversion, m: Mesa, probado: Boolean, alSalir: BringIntoViewRequester, alComprar: BringIntoViewRequester) {
    val suya = f.activo?.id; val clave = f.clave; val alCambiar = m::escribir
    val fondos = remember(m.patrimonio, suya, clave) { m.patrimonio.activos.filter { it.clase == Clase.FONDO && it.id != suya && (clave == null || it.clave != clave) } }
    Column {
        Titulo("De dónde viene", Modifier.padding(bottom = 8.dp))
        if (fondos.isNotEmpty()) Opciones(fondos.map { it.id to it.nombre } + (null to "Otro que no está aquí"), f.desde?.id) { id -> alCambiar(f.copy(desde = fondos.find { it.id == id }, salen = if (id == f.desde?.id) f.salen else "")) }
        if (f.desde != null) {
            CampoTexto("Cuántas salieron", f.salen, Modifier.padding(top = 8.dp).bringIntoViewRequester(alSalir), "0", DECIMAL, 24) { alCambiar(f.copy(salen = it)) }
            Fallo(falloTapado(v.falloSalen, m.tapado).takeIf { probado })
            val hay = v.enOrigen
            if (hay != null) Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Suave("Ese día tenías ${cantidadDe(hay, m.tapado)}", Modifier.weight(1f), 14.sp, cifras = true)
                if (hay.signum() > 0 && !m.tapado) Boton("Todas") { alCambiar(f.copy(salen = escrita(hay))) }
            }
            Suave("Salen primero las que compraste antes. No cuenta como venta.", tamano = 14.sp)
        } else Column(Modifier.bringIntoViewRequester(alComprar)) {
            val varias = f.compras.size > 1
            fun poner(i: Int, c: CompraDeOrigen) = alCambiar(f.copy(compras = f.compras.mapIndexed { n, x -> if (n == i) c else x }))
            Suave("Cuándo compraste el fondo de origen y lo que te costó, con comisión. Tu banco lo guarda aunque lo hayas traspasado.", Modifier.padding(top = if (fondos.isEmpty()) 0.dp else 12.dp), 14.sp)
            f.compras.forEachIndexed { i, c ->
                val fallos = v.fallosDeOrigen.getOrNull(i).takeIf { probado }
                Column(Modifier.padding(top = if (i == 0) 0.dp else 16.dp)) {
                    CampoDia(if (varias) "Día de la compra ${i + 1}" else "Día de la compra", c.dia, m.hoy, DIAS_POSIBLES.start..m.hoy) { poner(i, c.copy(dia = it)) }; Fallo(fallos?.dia)
                    CampoTexto("Lo que te costó en euros", c.coste, Modifier, "0,00", DECIMAL, 24) { poner(i, c.copy(coste = it)) }; Fallo(fallos?.coste)
                    if (varias) {
                        CampoTexto("Participaciones de aquel fondo", c.cantidad, Modifier, "0", DECIMAL, 24) { poner(i, c.copy(cantidad = it)) }; Fallo(fallos?.cantidad)
                        Boton("Quitar esta compra", Modifier.padding(top = 8.dp)) { alCambiar(f.copy(compras = f.compras.filterIndexed { n, _ -> n != i })) }
                    }
                }
            }
            Boton("Añadir otra compra", Modifier.padding(top = 12.dp)) { alCambiar(f.copy(compras = f.compras + CompraDeOrigen())) }
        }
    }
}

/** A qué fondo llegó un traspaso: uno de los que están u otro. */
@Composable
internal fun ElegirDestino(m: Mesa) = Column {
    Suave("Un traspaso conserva la fecha y el coste de lo que compraste. Elige el fondo que tienes ahora.", Modifier.padding(bottom = 8.dp), 14.sp)
    for (a in m.patrimonio.activos.filter { it.clase == Clase.FONDO }) Row(Modifier.fillMaxWidth().tocable { m.traspasarA(a) }.heightIn(min = 68.dp).padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Insignia(logoDe(a)?.dibujado, selloDe(a.sigla, a.nombre), colorDe(a)); Texto(a.nombre, Modifier.weight(1f), peso = 600, lineas = 4, alto = 1.3f); Icono("seguir", LocalPaleta.current.textoSuave)
    }
    Ir("buscar", "Otro fondo", "Búscalo por su nombre o ISIN") { m.traspasarA(null) }
}

/** De qué producto se trata, con su color. */
@Composable
private fun Quien(f: FormularioInversion) {
    val a = f.activo; val h = f.hallazgo; val nombre = a?.nombre ?: h?.nombre ?: f.nombre.ifBlank { "Sin nombre" }
    val fondo = if (a != null) colorDe(a) else if (h != null) colorDe(h) else LocalPaleta.current.texto; val tinta = tintaSobre(fondo)
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(fondo).padding(20.dp).semantics(mergeDescendants = true) { }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Sello((if (a != null) logoDe(a) else h?.let(::logoDe))?.dibujado, selloDe(a?.sigla ?: h?.sigla, nombre), 42.dp, tinta)
        Column(Modifier.weight(1f)) { Texto(nombre, tamano = 20.sp, color = tinta, peso = 700, familia = Ancha, lineas = 5, alto = 1.2f); Texto((a?.clase ?: h?.clase ?: f.clase).nombre, tamano = 14.sp, color = tinta) }
    }
}

/** El precio que escribe la persona. */
@Composable
internal fun PonerPrecio(a: Activo, m: Mesa) {
    var escrito by rememberSaveable(a.id) { mutableStateOf("") }; var probado by rememberSaveable(a.id) { mutableStateOf(false) }
    val precio = remember(escrito) { leerDecimal(escrito) }; val mal = probado && precio == null
    val actual = remember(a, m.mercado, m.cambios, m.hoy) { posicionDe(a, m.mercado, m.cambios, m.hoy).precio }
    Texto(a.nombre, tamano = 17.sp, peso = 600)
    if (actual != null && m.tapado) {
        ImporteOculto("lo que vale cada una")
        MostrarImportes(m)
        return
    }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        ImporteGrande(escrito, "Precio de cada una en euros", mal, { escrito = it }) { Signo("€") }
        Suave("lo que vale hoy cada una", tamano = 16.sp)
        if (mal) Fallo("Escribe un precio, por ejemplo 12,50")
    }
    actual?.let { Suave("Ahora se usa ${precioDe(it.precio, m.tapado)}. ${textoDelPrecio(it, m.hoy)}.", tamano = 14.sp, cifras = true) }
    Principal("Guardar precio", Modifier.fillMaxWidth()) { probado = true; if (precio != null) { m.ponerPrecio(a, precio); m.cerrar() } }
}
