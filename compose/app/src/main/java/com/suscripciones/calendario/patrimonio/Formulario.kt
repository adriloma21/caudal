package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.cobros.leerImporte
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.LocalDate

/** Qué se escribe: la cantidad y lo que cuesta cada una, la cantidad y lo que se pagó en total, o el total y el precio, y la cantidad se calcula. */
enum class Modo { PRECIO, TOTAL, CALCULADA }
/** Con cuántos decimales puede salir una cantidad calculada. */
val DECIMALES = listOf(2, 3, 4, 6, 8)
/** Los que suele dar quien lo vende; si ya se apuntó algo con más, esos. */
fun decimalesDe(clase: Clase, a: Activo? = null): Int {
    val normal = when (clase) { Clase.FONDO -> 2; Clase.ETF, Clase.OTRO -> 4; Clase.ACCION -> 6; Clase.CRIPTO -> 8 }
    val usados = a?.operaciones.orEmpty().maxOfOrNull { it.cantidad.stripTrailingZeros().scale() } ?: 0
    return DECIMALES.firstOrNull { it >= maxOf(normal, usados) } ?: DECIMALES.last()
}
/** De un fondo, el banco enseña participaciones redondeadas y el total exacto: así cuadra al céntimo. */
fun modoDe(clase: Clase) = if (clase == Clase.FONDO) Modo.TOTAL else Modo.PRECIO

/** Una compra del fondo de origen, escrita a mano. `cantidad`: solo hace falta si hay varias, para repartir. `era`: la guardada, si se corrige. */
data class CompraDeOrigen(val dia: LocalDate? = null, val coste: String = "", val cantidad: String = "", val era: Origen? = null)
/** De qué es cada fallo de un formulario del patrimonio. */
enum class Dato { NOMBRE, CANTIDAD, IMPORTE, PRECIO, COMISION, DIA, SALEN, SITIO, DESTINO, RETENCION }
/** Lo que está mal, en una frase para la persona. Vacío: todo vale. */
typealias Fallos = Map<Dato, String>
internal fun fallosDe(vararg de: Pair<Dato, String?>): Fallos = buildMap { for ((dato, fallo) in de) if (fallo != null) put(dato, fallo) }

/** Lo escrito al apuntar una compra, una venta o un traspaso que llega (ENTRADA). `activo`: uno que ya se tiene; si es null, `hallazgo` o uno propio. */
data class FormularioInversion(
    val activo: Activo? = null, val hallazgo: Hallazgo? = null,
    /** La que se corrige; null si es nueva. */
    val corrige: Operacion? = null,
    val nombre: String = "", val clase: Clase = Clase.FONDO,
    val tipo: Movimiento = Movimiento.COMPRA, val dia: LocalDate, val cantidad: String = "", val modo: Modo = Modo.PRECIO,
    /** El precio por unidad o el total sin comisión, según `modo`, en euros. */
    val importe: String = "", val comision: String = "",
    /** El importe que no toca según `modo`: el precio si se escribe el total, y al revés. Al calcular la cantidad hacen falta los dos. */
    val otro: String = "", val decimales: Int = decimalesDe(clase, activo),
    /** Cuántas veces se ha intentado guardar: los fallos se enseñan a partir de la primera. */
    val intentos: Int = 0,
    /** De un traspaso: el fondo de origen si está en la app; si es null, se escriben sus compras. */
    val desde: Activo? = null, val compras: List<CompraDeOrigen> = listOf(CompraDeOrigen()),
    /** Las participaciones que salieron de `desde`. */
    val salen: String = "",
    /** De una cripto: dónde está. */
    val sitio: SitioEscrito = SitioEscrito(),
) {
    /** Al pasar a un regalo se suele saber cuánto dieron en total; lo ya escrito se queda como está. */
    fun conTipo(t: Movimiento) = copy(tipo = t).let { if (t == Movimiento.REGALO && corrige == null && importe.isBlank() && otro.isBlank()) it.con(Modo.TOTAL) else it }
    /** Cada importe se queda en su sitio: un precio no pasa a ser un total. Si ya se sabe la cantidad, el que falta se calcula. */
    fun con(m: Modo): FormularioInversion {
        if (modo == m || modo == Modo.TOTAL && m == Modo.CALCULADA) return copy(modo = m)
        val n = leerDecimal(cantidad); val i = leerDecimal(importe)
        // la cantidad calculada sigue a la vista al dejar de calcularla
        if (modo == Modo.CALCULADA) {
            val unitario = leerDecimal(otro); val sale = calculada(i, unitario, decimales)
            // del total queda lo que se invierte de verdad
            val total = if (sale == null || unitario == null) importe else escrito((sale * unitario).setScale(2, RoundingMode.HALF_UP))
            return copy(modo = m, cantidad = sale?.let(::escrito) ?: cantidad, importe = if (m == Modo.PRECIO) otro else total, otro = if (m == Modo.PRECIO) total else otro)
        }
        if (n == null || i == null || m == Modo.CALCULADA) return copy(modo = m, importe = otro, otro = importe)
        val antes = leerDecimal(otro)
        // el que ya estaba vale mientras siga cuadrando con lo escrito; si no, sería de antes de cambiarlo
        val cuadra = antes != null && if (m == Modo.TOTAL) precioQueCuadra(antes, n).compareTo(i) == 0 || enCentimos(antes) == enCentimos(n * i) else enCentimos(n * antes) == enCentimos(i)
        return copy(modo = m, importe = if (cuadra) otro else if (m == Modo.PRECIO) escrito(precioQueCuadra(i, n)) else escrito((n * i).setScale(2, RoundingMode.HALF_UP)).takeIf { it != "0" }.orEmpty(), otro = importe)
    }
}
/** `operacion` es null mientras algo no valga; entonces los fallos dicen qué. */
data class VistaInversion(
    val operacion: Operacion?, val fallos: Fallos,
    /** Lo que sale de lo escrito: «Total: 1.234,50 € con comisión» o «Sale a 12,3456 € cada una». */
    val calculo: String?,
    /** Para una venta: lo que se tiene ese día. */
    val disponible: BigDecimal?,
    /** De un traspaso: lo que sale de `desde` y lo que había allí ese día, o qué falla en cada compra escrita. */
    val salida: Operacion? = null, val enOrigen: BigDecimal? = null, val fallosDeOrigen: List<Fallos> = emptyList(),
)

/** Con todos sus decimales y sin puntos de miles, para que corregir una cifra no la descoloque. */
private fun escrito(n: BigDecimal) = (if (n.signum() == 0) "0" else n.stripTrailingZeros().toPlainString()).replace('.', ',')
private fun escritoEnCentimos(n: BigDecimal) = escrito(n.setScale(2, RoundingMode.HALF_UP))
private fun escrita(comision: Long) = if (comision == 0L) "" else enEuros(comision).toPlainString().replace('.', ',')

/** `p`: para encontrar el fondo del que vino un traspaso. */
fun formularioDe(a: Activo, tipo: Movimiento, hoy: LocalDate, corrige: Operacion? = null, p: Patrimonio = Patrimonio()): FormularioInversion {
    val salida = corrige?.takeIf { it.tipo == Movimiento.ENTRADA }?.let { o -> p.activos.firstNotNullOfOrNull { b -> b.operaciones.find { it.id == o.id && it.tipo == Movimiento.SALIDA }?.let { b to it } } }
    val compras = if (salida != null || corrige == null || corrige.origen.isEmpty()) listOf(CompraDeOrigen()) else corrige.origen.map { CompraDeOrigen(it.dia, escritoEnCentimos(it.coste), escrito(it.cantidad), it) }
    val f = FormularioInversion(a, corrige = corrige, nombre = a.nombre, clase = a.clase, tipo = tipo, dia = hoy, modo = modoDe(a.clase), desde = salida?.first, salen = salida?.let { escrito(it.second.cantidad) }.orEmpty(), compras = compras,
        sitio = escritoDe(if (a.clase != Clase.CRIPTO) null else if (corrige != null) corrige.lugar else lugarProbable(p, a, tipo)))
    if (corrige == null) return f.conTipo(tipo)
    val total = totalEscrito(corrige)
    // el de un fondo, siempre por el total, que es lo que da el banco; de lo demás, si el precio salió de dividirlo: con sus dieciséis cifras no hay quien lo corrija
    val porTotal = total?.takeIf { a.clase == Clase.FONDO || corrige.precio.stripTrailingZeros().precision() >= 12 }
    // las de la 3.6, con el total pedido y el precio del banco: así, al guardarla, queda lo que se invirtió
    if (total != null && corrige.cotizado != null) DECIMALES.firstOrNull { it >= corrige.cantidad.stripTrailingZeros().scale() }?.let { d ->
        return f.copy(tipo = corrige.tipo, dia = corrige.dia, cantidad = escrito(corrige.cantidad), importe = total, otro = escrito(corrige.cotizado), decimales = d, comision = escrita(corrige.comision), modo = Modo.CALCULADA)
    }
    val precio = if (porTotal != null) escrito(precioQueCuadra(corrige.cantidad * corrige.precio, corrige.cantidad)) else escrito(corrige.precio)
    return f.copy(tipo = corrige.tipo, dia = corrige.dia, cantidad = escrito(corrige.cantidad), importe = porTotal ?: precio, otro = if (porTotal != null) precio else total.orEmpty(), comision = escrita(corrige.comision), modo = if (porTotal != null) Modo.TOTAL else Modo.PRECIO)
}
/** Cuántas da el banco por ese total: con dos decimales, 20 € a 260,44 son 0,07, y lo que sobra no se invierte. Si el total ya es el de esas participaciones, las justas. */
private fun calculada(total: BigDecimal?, precio: BigDecimal?, decimales: Int): BigDecimal? {
    if (total == null || precio == null) return null
    val cerca = total.divide(precio, decimales, RoundingMode.HALF_UP)
    return (if (enCentimos(cerca * precio) == enCentimos(total)) cerca else total.divide(precio, decimales, RoundingMode.DOWN)).stripTrailingZeros().takeIf { it.signum() > 0 && it < MUCHISIMAS }
}
/** El precio con los menos decimales que, multiplicados, dan ese total al céntimo. */
private fun precioQueCuadra(total: BigDecimal, cantidad: BigDecimal): BigDecimal {
    for (d in 4..12) total.divide(cantidad, d, RoundingMode.HALF_UP).let { if (it.signum() > 0 && enCentimos(it * cantidad) == enCentimos(total)) return it }
    return total.divide(cantidad, AL_DIVIDIR)
}
/** El total al céntimo; null si no llega a uno. */
private fun totalEscrito(o: Operacion) = escrito((o.cantidad * o.precio).setScale(2, RoundingMode.HALF_UP)).takeIf { it != "0" }

/** Al dividir un total: de sobra para que multiplicando vuelva a salir al céntimo. */
private val AL_DIVIDIR = MathContext(16, RoundingMode.HALF_UP)
/** Un billón de euros: más es que se ha escrito mal. */
private val DEMASIADO = BigDecimal(1_000_000_000_000)
private val MUCHISIMAS = BigDecimal(1_000_000_000_000_000)
private val CERO = Regex("0+([.,]0+)?")

/** Un saldo en céntimos; puede ser cero. null si no se entiende. */
fun leerSaldo(texto: String): Long? = if (CERO.matches(texto.trim())) 0L else leerImporte(texto)

/** Lo que se va teniendo después de cada operación; por debajo de cero es que se ha vendido de más. */
private fun saldos(ops: List<Operacion>, mudanzas: List<Mudanza>): List<Pair<LocalDate, BigDecimal>> {
    var n = BigDecimal.ZERO
    // el mismo día: lo que llega, lo que se queda por el camino al moverlo y lo que sale
    val pasos = enOrden(ops).map { Triple(it.dia, if (it.tipo.suma) 0 else 2, if (it.tipo.suma) it.cantidad else -it.cantidad) } + mudanzas.map { Triple(it.dia, 1, -it.comision) }
    return pasos.sortedWith(compareBy({ it.first }, { it.second })).map { n += it.third; it.first to n }
}

/** Lo que se tiene un día y lo menos que se tiene desde ese día en adelante: más no puede salir. */
internal class LoQueHay(val eseDia: BigDecimal, val luego: BigDecimal) {
    /** Por qué no pueden salir `n`. null: pueden. `sinNada`: ese día no había; `salio`: lo que había salió después; `despues`: salió una parte. */
    fun fallo(n: BigDecimal, sinNada: String, salio: String?, despues: String, donde: String = "") = when {
        n <= luego -> null
        eseDia.signum() <= 0 -> sinNada
        luego.signum() <= 0 && salio != null -> salio
        luego < eseDia -> "$despues: pon ${textoCantidad(luego.max(BigDecimal.ZERO))} o menos"
        else -> "Ese día tenías ${textoCantidad(eseDia)}$donde: pon ${textoCantidad(eseDia)} o menos"
    }
}
/** `sin`: la operación o la mudanza que se está corrigiendo. */
internal fun loQueHay(a: Activo?, dia: LocalDate, sin: String?): LoQueHay {
    val saldos = saldos(a?.operaciones.orEmpty().filter { it.id != sin }, a?.mudanzas.orEmpty().filter { it.id != sin })
    val eseDia = saldos.lastOrNull { it.first <= dia }?.second ?: BigDecimal.ZERO
    return LoQueHay(eseDia, saldos.filter { it.first > dia }.minOfOrNull { it.second }?.min(eseDia) ?: eseDia)
}
/** Una comisión se puede dejar vacía o a cero. */
internal fun <T> comisionDe(texto: String, cero: T, leer: (String) -> T?): T? = if (texto.isBlank() || CERO.matches(texto.trim())) cero else leer(texto)
internal fun falloDelDia(dia: LocalDate, hoy: LocalDate) = if (dia > hoy) "Elige hoy o un día anterior" else null

/** Las cifras de lo escrito; null: falta o no se entiende. `importe`: lo del campo grande, sea precio o total. */
private class Cifras(val importe: BigDecimal?, val cantidad: BigDecimal?, val total: BigDecimal?, precio: BigDecimal?, val comision: Long?, venta: Boolean) {
    val precio = precio.takeIf { cantidad != null }
    val excesivo = total != null && total > DEMASIADO
    /** Lo que se paga o se cobra, con la comisión. */
    val neto = if (total == null || comision == null || excesivo) null else enCentimos(total) + if (venta) -comision else comision
}
/** Lo que no se ha tocado se queda como estaba, hasta el último decimal. */
private fun cifrasDe(f: FormularioInversion): Cifras {
    val c = f.corrige; val importe = leerDecimal(f.importe)
    val cantidad = (c?.cantidad?.takeIf { f.cantidad == escrito(it) } ?: leerDecimal(f.cantidad))?.takeIf { it.signum() > 0 }
    val comision = when (f.tipo) {
        Movimiento.ENTRADA, Movimiento.SALIDA, Movimiento.REGALO -> 0L
        Movimiento.COMPRA, Movimiento.VENTA -> c?.comision?.takeIf { f.comision == escrita(it) } ?: comisionDe(f.comision, 0L, ::leerImporte)
    }
    fun cifras(importe: BigDecimal?, cantidad: BigDecimal?, total: BigDecimal?, precio: BigDecimal?) = Cifras(importe, cantidad, total, precio, comision, f.tipo == Movimiento.VENTA)
    return when (f.modo) {
        Modo.PRECIO -> { val precio = c?.precio?.takeIf { f.importe == escrito(it) } ?: importe; cifras(precio, cantidad, if (cantidad == null || precio == null) null else cantidad * precio, precio) }
        Modo.TOTAL -> cifras(importe, cantidad, importe, if (importe == null || cantidad == null) null else c?.precio?.takeIf { sinTocarElTotal(f, cantidad) }
            // el que se sabía de antes, si da ese total: es el del banco, sin dividir
            ?: leerDecimal(f.otro)?.takeIf { enCentimos(it * cantidad) == enCentimos(importe) } ?: importe.divide(cantidad, AL_DIVIDIR))
        Modo.CALCULADA -> {
            val precio = leerDecimal(f.otro); val sale = calculada(importe, precio, f.decimales)?.let { n -> c?.cantidad?.takeIf { it.compareTo(n) == 0 } ?: n }
            cifras(importe, sale, if (sale == null || precio == null) importe else sale * precio, precio)
        }
    }
}
private fun sinTocarElTotal(f: FormularioInversion, cantidad: BigDecimal?) = f.corrige != null && cantidad == f.corrige.cantidad && f.importe == totalEscrito(f.corrige)

private const val FALTA_PRECIO = "Escribe el precio de cada una, por ejemplo 12,99"
private fun fallosDeInversion(f: FormularioInversion, x: Cifras, hay: LoQueHay, hoy: LocalDate): Fallos {
    val calculada = f.modo == Modo.CALCULADA; val unitario = if (calculada) leerDecimal(f.otro) else null
    return fallosDe(
        Dato.NOMBRE to if (f.activo == null && f.hallazgo == null && f.nombre.isBlank()) "Ponle un nombre" else null,
        Dato.CANTIDAD to when {
            x.cantidad != null -> null
            !calculada -> "Escribe una cantidad, por ejemplo 2,5"
            x.importe == null || unitario == null -> null
            else -> "No sale una cantidad que valga: revisa el total, el precio y los decimales"
        },
        Dato.IMPORTE to when {
            x.excesivo -> "Sale un total enorme: revisa la cantidad y el importe"
            x.importe != null -> null
            f.modo == Modo.PRECIO -> FALTA_PRECIO
            f.tipo == Movimiento.REGALO -> "Escribe lo que valía el regalo, por ejemplo 50"
            else -> "Escribe el total, por ejemplo 150"
        },
        Dato.PRECIO to if (calculada && unitario == null) FALTA_PRECIO else null,
        Dato.COMISION to if (x.comision == null) "Escribe la comisión, por ejemplo 1,50, o déjala vacía" else if (x.neto != null && x.neto < 0) "La comisión no puede ser mayor que lo que cobras" else null,
        Dato.DIA to falloDelDia(f.dia, hoy),
        Dato.SITIO to if (f.clase == Clase.CRIPTO) f.sitio.fallo else null,
    ).let { if (x.cantidad == null || Dato.DIA in it) it else it + fallosConLoQueHay(f, x.cantidad, hay) }
}
/** Una compra nueva nunca estorba; una que se corrige puede dejar sin nada a una venta. */
private fun fallosConLoQueHay(f: FormularioInversion, cantidad: BigDecimal, hay: LoQueHay): Fallos = when {
    f.tipo == Movimiento.VENTA -> fallosDe(Dato.CANTIDAD to hay.fallo(cantidad, "Ese día no tenías nada: cambia la fecha o apunta antes la compra", "Lo que tenías lo vendiste después: corrige antes esa venta", "Después vendiste más"))
    f.corrige == null -> emptyMap()
    saldos(f.activo?.operaciones.orEmpty().filter { it.id != f.corrige.id }, f.activo?.mudanzas.orEmpty()).any { it.first < f.dia && it.second.signum() < 0 } -> mapOf(Dato.DIA to "Vendiste antes de ese día: elige una fecha anterior")
    cantidad < -hay.luego -> mapOf(Dato.CANTIDAD to "Después vendiste más: pon ${textoCantidad(-hay.luego)} o más")
    else -> emptyMap()
}

/* De un traspaso: lo que sale del otro fondo, si está en la app, o las compras escritas a mano. */
private fun salenDe(f: FormularioInversion, desde: Activo) =
    desde.operaciones.find { it.id == f.corrige?.id && it.tipo == Movimiento.SALIDA }?.cantidad?.takeIf { escrito(it) == f.salen } ?: leerDecimal(f.salen)
private fun falloDeSalida(f: FormularioInversion, desde: Activo, salen: BigDecimal?, hay: LoQueHay): String? {
    val sinNada = "Ese día no tenías nada en ese fondo. Si lo apuntaste como venta, borra antes esa venta"
    return if (desde.id == f.activo?.id) "Elige otro fondo: es el mismo al que llega"
        else if (hay.eseDia.signum() <= 0) sinNada
        else if (salen == null) "Escribe cuántas participaciones salieron"
        else hay.fallo(salen, sinNada, null, "Después salieron más de ese fondo")
}
private fun costeDe(o: CompraDeOrigen) = o.era?.coste?.takeIf { escritoEnCentimos(it) == o.coste } ?: leerDecimal(o.coste)
private fun cuantasDe(o: CompraDeOrigen) = o.era?.cantidad?.takeIf { escrito(it) == o.cantidad } ?: leerDecimal(o.cantidad)
private fun fallosDeCompra(o: CompraDeOrigen, traspaso: LocalDate, varias: Boolean): Fallos {
    val coste = costeDe(o)
    return fallosDe(
        Dato.DIA to if (o.dia == null) "Elige el día en que compraste el fondo de origen" else if (o.dia > traspaso) "Tiene que ser antes del traspaso" else null,
        Dato.IMPORTE to if (coste == null) "Escribe lo que te costó, por ejemplo 1000" else if (coste > DEMASIADO) "Es un importe enorme: revísalo" else null,
        Dato.CANTIDAD to if (varias && cuantasDe(o) == null) "Escribe cuántas participaciones compraste" else null,
    )
}
/** `llegan`: de una sola compra es todo, da igual cuántas fueran. */
private fun origenEscrito(compras: List<CompraDeOrigen>, llegan: BigDecimal): List<Origen> = compras.mapNotNull { o ->
    val cuantas = if (compras.size > 1) cuantasDe(o) else o.era?.cantidad ?: llegan; val coste = costeDe(o)
    if (o.dia == null || cuantas == null || coste == null) null else Origen(o.dia, cuantas, coste)
}.sortedBy { it.dia }

private fun calculoDe(f: FormularioInversion, x: Cifras, origen: List<Origen>): String? {
    if (x.cantidad == null || x.total == null || x.precio == null || x.excesivo) return null
    val valen = dinero(enCentimos(x.total)); val cuantas = textoCantidad(x.cantidad); val calculada = f.modo == Modo.CALCULADA
    return when {
        origen.isNotEmpty() -> "Conserva su coste, ${dinero(enCentimos(origen.fold(BigDecimal.ZERO) { s, o -> s + o.coste }))}, y su fecha, ${fechaCompleta(origen.minOf { it.dia })}" + if (calculada) ". Llegan $cuantas participaciones, por $valen" else ""
        f.tipo == Movimiento.REGALO -> (if (calculada) "Son $cuantas. " else "") + "Te regalaron $valen"
        calculada -> "${if (f.clase == Clase.FONDO) "Participaciones" else "Cantidad"}: $cuantas, por $valen"
        f.modo == Modo.TOTAL -> "Sale a ${textoPrecio(x.precio)} cada una"
        x.neto == null || x.neto < 0 -> null
        else -> "Total: ${dinero(x.neto)}" + if (x.comision == 0L) "" else if (f.tipo == Movimiento.VENTA) " sin la comisión" else " con comisión"
    }
}

fun vistaDe(f: FormularioInversion, hoy: LocalDate, nuevoId: String): VistaInversion {
    val x = cifrasDe(f); val id = f.corrige?.id ?: nuevoId; val hay = loQueHay(f.activo, f.dia, f.corrige?.id); val suyos = fallosDeInversion(f, x, hay, hoy)
    val traspaso = f.tipo == Movimiento.ENTRADA; val desde = f.desde.takeIf { traspaso }
    val salen = desde?.let { salenDe(f, it) }; val alli = desde?.let { loQueHay(it, f.dia, id) }
    val fallos = if (desde == null || alli == null || Dato.DIA in suyos) suyos else suyos + fallosDe(Dato.SALEN to falloDeSalida(f, desde, salen, alli))
    val fallosDeOrigen = if (traspaso && desde == null) f.compras.map { fallosDeCompra(it, f.dia, f.compras.size > 1) } else emptyList()
    val vale = fallos.isEmpty() && fallosDeOrigen.all { it.isEmpty() }
    // lo que salió vale lo que llegó: el importe neto de la orden
    val salida = if (vale && salen != null && x.total != null) Operacion(id, f.dia, Movimiento.SALIDA, salen, x.total.divide(salen, AL_DIVIDIR)) else null
    val origen = if (!vale || !traspaso || x.cantidad == null) emptyList() else if (desde != null && salida != null) origenDe(desde, salida) else origenEscrito(f.compras, x.cantidad)
    return VistaInversion(
        if (!vale || x.cantidad == null || x.precio == null || x.comision == null) null
        // el precio del banco solo lo tienen las de la 3.6: se queda mientras no se toque el importe
        else Operacion(id, f.dia, f.tipo, x.cantidad, x.precio, x.comision, f.corrige?.cotizado?.takeIf { f.modo == Modo.TOTAL && sinTocarElTotal(f, x.cantidad) }, origen, if (f.clase == Clase.CRIPTO) f.sitio.lugar else null),
        fallos, calculoDe(f, x, origen), if (f.tipo == Movimiento.VENTA) hay.eseDia.max(BigDecimal.ZERO) else null, salida, alli?.eseDia?.max(BigDecimal.ZERO), fallosDeOrigen,
    )
}

/** Lo que valía ese día, o el último anterior. Solo en euros: de otra moneda no se sabe el cambio que había. */
internal fun precioDelDia(s: Serie?, dia: LocalDate): BigDecimal? =
    s?.takeIf { it.divisa == "EUR" }?.puntos?.lastOrNull { it.dia <= dia }?.takeIf { it.dia >= dia.minusDays(6) && it.precio.signum() > 0 }?.precio?.let { if (it >= BigDecimal.ONE) it.setScale(4, RoundingMode.HALF_UP) else it }
/** Lo que valía ese día, si lo apuntado se aleja más de un 10 % y no es por redondear la cantidad. null: cuadra, o no se sabe. */
fun precioQueNoCuadra(o: Operacion, s: Serie?): BigDecimal? {
    val real = precioDelDia(s, o.dia) ?: return null
    if ((o.visto - real).abs() <= real.movePointLeft(1)) return null
    val justa = (o.cantidad * o.precio).divide(real, AL_DIVIDIR); val decimales = o.cantidad.stripTrailingZeros().scale()
    // hasta uno entero del último decimal: hay bancos que no redondean, cortan
    return real.takeUnless { decimales >= 2 && (o.cantidad - justa).abs() < BigDecimal.ONE.movePointLeft(decimales) }
}
/** Una compra de un fondo con lo que se pidió invertir en vez de lo que se invirtió: euros justos que no dan esas participaciones a ningún precio de esos días. */
fun esElImportePedido(o: Operacion, clase: Clase, s: Serie?): Boolean {
    if (clase != Clase.FONDO || o.tipo != Movimiento.COMPRA || s?.divisa != "EUR" || o.cantidad.stripTrailingZeros().scale() !in 1..2) return false
    val total = enCentimos(o.cantidad * o.precio); if (total % 100 != 0L) return false
    // el banco tarda unos días en ejecutar la orden
    val dias = s.puntos.filter { it.dia in o.dia..o.dia.plusDays(7) }
    return dias.isNotEmpty() && dias.none { enCentimos(o.cantidad * it.precio) == total }
}
/** El producto del formulario, para saber lo que valía. */
val FormularioInversion.clave: Clave? get() = if (activo != null) activo.clave else hallazgo?.clave
/** Con el precio de verdad: si se escribió el total, la cantidad se calcula; si no, se cambia el precio. */
fun FormularioInversion.conPrecio(real: BigDecimal) = when (modo) { Modo.TOTAL -> copy(modo = Modo.CALCULADA, otro = escrito(real)); Modo.PRECIO -> copy(importe = escrito(real)); Modo.CALCULADA -> copy(otro = escrito(real)) }
/** Cuántas salen con ese total a ese precio, para decirlo. */
fun cuantasSalen(o: Operacion, real: BigDecimal): BigDecimal = (o.cantidad * o.precio).divide(real, 4, RoundingMode.HALF_UP).let { if (it.signum() > 0) it else (o.cantidad * o.precio).divide(real, MathContext(3)) }

/** El patrimonio con lo del formulario ya apuntado; el mismo si no vale. */
fun apuntar(p: Patrimonio, f: FormularioInversion, hoy: LocalDate, nuevoId: () -> String): Patrimonio {
    // lo que hay ahora, no lo que había al abrir el formulario; y si lo encontrado ya se tiene, se suma a ello
    val activo = if (f.activo != null) p.activos.find { it.id == f.activo.id } ?: return p else f.hallazgo?.let { h -> p.activos.find { it.clave == h.clave } }
    if (f.corrige != null && activo?.operaciones.orEmpty().none { it.id == f.corrige.id }) return p
    val desde = if (f.tipo != Movimiento.ENTRADA || f.desde == null) null else p.activos.find { it.id == f.desde.id } ?: return p
    val v = vistaDe(f.copy(activo = activo, desde = desde), hoy, f.corrige?.id ?: nuevoId()); val o = v.operacion ?: return p
    /** La salida del fondo de origen va con su entrada: se pone, se cambia de sitio o se quita. */
    fun conSalida(q: Patrimonio) = cuadrarTraspasos(q.copy(activos = q.activos.map { a ->
        val esLaSuya = { x: Operacion -> x.id == o.id && x.tipo == Movimiento.SALIDA }
        a.copy(operaciones = if (v.salida != null && a.id == desde?.id) a.operaciones.con(v.salida, esLaSuya) else a.operaciones.filterNot(esLaSuya))
    }))
    if (activo != null) return conSalida(p.copy(activos = p.activos.map { a -> if (a.id == activo.id) a.copy(operaciones = a.operaciones.con(o) { it.id == o.id }) else a }))
    val nuevo = f.hallazgo?.let { Activo(nuevoId(), it.nombre, it.clase, it.clave.fuente, it.clave.codigo, it.isin, it.sigla) } ?: Activo(nuevoId(), f.nombre.trim(), f.clase, Fuente.A_MANO)
    return conSalida(p.copy(activos = p.activos + nuevo.copy(operaciones = listOf(o))))
}
/** Con `nuevo` en el sitio del que ya hubiera, o al final. */
internal fun <T> List<T>.con(nuevo: T, esEl: (T) -> Boolean): List<T> = if (any(esEl)) map { if (esEl(it)) nuevo else it } else this + nuevo
/** Sin esa operación. null si entonces se habría vendido más de lo que se tenía. */
fun sinOperacion(a: Activo, operacion: String): Activo? {
    val (fuera, quedan) = a.operaciones.partition { it.id == operacion }
    // quitar algo que sale nunca deja a lo demás sin nada
    return if (fuera.any { it.tipo.suma } && saldos(quedan, a.mudanzas).any { it.second.signum() < 0 }) null else a.copy(operaciones = quedan)
}

/** Sin esa operación y, si es un traspaso, sin la otra mitad. Un fondo que se queda sin operaciones se quita. null si entonces se habría vendido más de lo que se tenía. */
fun sinOperacion(p: Patrimonio, a: Activo, operacion: String): Patrimonio? {
    val traspaso = p.activos.find { it.id == a.id }?.operaciones.orEmpty().any { it.id == operacion && (it.tipo == Movimiento.ENTRADA || it.tipo == Movimiento.SALIDA) }
    val quedan = p.activos.mapNotNull { b ->
        if (b.id != a.id && !(traspaso && b.operaciones.any { it.id == operacion })) b else (sinOperacion(b, operacion) ?: return null).takeIf { it.operaciones.isNotEmpty() }
    }
    return cuadrarTraspasos(p.copy(activos = quedan))
}
/** El otro fondo de un traspaso, si está en la app. */
fun otroLado(p: Patrimonio, a: Activo, o: Operacion): Activo? = if (o.tipo != Movimiento.ENTRADA && o.tipo != Movimiento.SALIDA) null
    else p.activos.find { b -> b.id != a.id && b.operaciones.any { it.id == o.id && it.tipo != o.tipo && (it.tipo == Movimiento.ENTRADA || it.tipo == Movimiento.SALIDA) } }

private val SOBRA = Regex("[\\s\u00a0\u202f€]"); private val MILES = Regex("""[1-9]\d{0,2}(\.\d{3})+(,\d{1,40})?"""); private val DECIMAL = Regex("""\d{1,15}([.,]\d{1,40})?""")
/**
 * «1.234,5678» o «0.00012»: una cantidad o un precio mayor que cero; null si no se entiende.
 * «1.234» son mil doscientos treinta y cuatro, como en `leerImporte`; con un cero delante, «0.123», el punto solo puede ser de decimales.
 */
fun leerDecimal(texto: String): BigDecimal? {
    var t = texto.replace(SOBRA, "")
    if (MILES.matches(t)) t = t.replace(".", "")
    return if (DECIMAL.matches(t)) BigDecimal(t.replace(',', '.')).takeIf { it.signum() > 0 } else null
}
/** Como en `dinero`: el punto de los miles sale a partir de cinco cifras. */
private fun conMiles(llano: String): String {
    val enteros = llano.substringBefore('.'); val resto = llano.substringAfter('.', "")
    return (if (enteros.length < 5) enteros else enteros.reversed().chunked(3).joinToString(".").reversed()) + if (resto.isEmpty()) "" else ",$resto"
}
/** Una cantidad, sin ceros de más y con coma: «12,3456». */
fun textoCantidad(n: BigDecimal): String = if (n.signum() == 0) "0" else conMiles(n.stripTrailingZeros().toPlainString())
/** Un precio por unidad, con los decimales que haga falta: «45.170,00 €», «14,5568 €», «0,00001234 €». */
fun textoPrecio(n: BigDecimal): String {
    val corto = when {
        n >= BigDecimal(1_000) -> n.setScale(2, RoundingMode.HALF_UP)
        n >= BigDecimal.ONE -> n.setScale(4, RoundingMode.HALF_UP)
        else -> n.round(MathContext(4, RoundingMode.HALF_UP))
    }
    val justo = if (corto.signum() == 0) BigDecimal.ZERO else corto.stripTrailingZeros()
    return "${conMiles(justo.setScale(maxOf(2, justo.scale())).toPlainString())}\u00a0€"
}
