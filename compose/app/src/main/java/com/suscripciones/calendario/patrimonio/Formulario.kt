package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.cobros.dinero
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

/** Lo escrito al apuntar una compra o una venta. `activo`: uno que ya se tiene; si es null, `hallazgo` o uno propio. */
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
) {
    /** Cada importe se queda en su sitio: un precio no pasa a ser un total. Si ya se sabe la cantidad, el que falta se calcula. */
    fun con(m: Modo): FormularioInversion {
        if (modo == m || modo == Modo.TOTAL && m == Modo.CALCULADA) return copy(modo = m)
        val n = leerDecimal(cantidad); val i = leerDecimal(importe)
        // la cantidad calculada sigue a la vista al dejar de calcularla
        if (modo == Modo.CALCULADA) {
            val unitario = leerDecimal(otro); val sale = calculada(i, unitario, decimales)
            // del total queda lo que se invierte de verdad
            val total = if (sale == null) importe else escrito((sale * unitario!!).setScale(2, RoundingMode.HALF_UP))
            return copy(modo = m, cantidad = sale?.let(::escrito) ?: cantidad, importe = if (m == Modo.PRECIO) otro else total, otro = if (m == Modo.PRECIO) total else otro)
        }
        if (n == null || i == null || m == Modo.CALCULADA) return copy(modo = m, importe = otro, otro = importe)
        val antes = leerDecimal(otro)
        // el que ya estaba vale mientras siga cuadrando con lo escrito; si no, sería de antes de cambiarlo
        val cuadra = antes != null && if (m == Modo.TOTAL) precioQueCuadra(antes, n).compareTo(i) == 0 || enCentimos(antes) == enCentimos(n * i) else enCentimos(n * antes) == enCentimos(i)
        return copy(modo = m, importe = if (cuadra) otro else if (m == Modo.PRECIO) escrito(precioQueCuadra(i, n)) else escrito((n * i).setScale(2, RoundingMode.HALF_UP)).takeIf { it != "0" }.orEmpty(), otro = importe)
    }
}
/** `operacion` es null mientras algo no valga; entonces los fallos dicen qué, en una frase para la persona. */
data class VistaInversion(
    val operacion: Operacion?, val falloNombre: String? = null, val falloCantidad: String? = null, val falloImporte: String? = null, val falloComision: String? = null, val falloDia: String? = null,
    /** Lo que sale de lo escrito: «Total: 1.234,50 € con comisión» o «Sale a 12,3456 € cada una». */
    val calculo: String? = null,
    /** Para una venta: lo que se tiene ese día. */
    val disponible: BigDecimal? = null,
    val falloPrecio: String? = null,
)

/** Con todos sus decimales y sin puntos de miles, para que corregir una cifra no la descoloque. */
private fun escrito(n: BigDecimal) = (if (n.signum() == 0) "0" else n.stripTrailingZeros().toPlainString()).replace('.', ',')
private fun escrita(comision: Long) = if (comision == 0L) "" else enEuros(comision).toPlainString().replace('.', ',')

fun formularioDe(a: Activo, tipo: Movimiento, hoy: LocalDate, corrige: Operacion? = null): FormularioInversion {
    val f = FormularioInversion(a, corrige = corrige, nombre = a.nombre, clase = a.clase, tipo = tipo, dia = hoy, modo = modoDe(a.clase))
    if (corrige == null) return f
    val total = totalEscrito(corrige)
    // el de un fondo, siempre por el total, que es lo que da el banco; de lo demás, si el precio salió de dividirlo: con sus dieciséis cifras no hay quien lo corrija
    val porTotal = total != null && (a.clase == Clase.FONDO || corrige.precio.stripTrailingZeros().precision() >= 12)
    // las de la 3.6, con el total pedido y el precio del banco: así, al guardarla, queda lo que se invirtió
    if (total != null && corrige.cotizado != null) DECIMALES.firstOrNull { it >= corrige.cantidad.stripTrailingZeros().scale() }?.let { d ->
        return f.copy(tipo = corrige.tipo, dia = corrige.dia, cantidad = escrito(corrige.cantidad), importe = total, otro = escrito(corrige.cotizado), decimales = d, comision = escrita(corrige.comision), modo = Modo.CALCULADA)
    }
    val precio = if (porTotal) escrito(precioQueCuadra(corrige.cantidad * corrige.precio, corrige.cantidad)) else escrito(corrige.precio)
    return f.copy(tipo = corrige.tipo, dia = corrige.dia, cantidad = escrito(corrige.cantidad), importe = if (porTotal) total!! else precio, otro = if (porTotal) precio else total.orEmpty(), comision = escrita(corrige.comision), modo = if (porTotal) Modo.TOTAL else Modo.PRECIO)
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
private val CERO = Regex("""0+([.,]0{1,2})?""")

/** Un saldo en céntimos; puede ser cero. null si no se entiende. */
fun leerSaldo(texto: String): Long? = if (CERO.matches(texto.trim())) 0L else leerImporte(texto)

/** Lo que se va teniendo después de cada operación; por debajo de cero es que se ha vendido de más. */
private fun saldos(ops: List<Operacion>): List<Pair<LocalDate, BigDecimal>> {
    var n = BigDecimal.ZERO
    return enOrden(ops).map { n += if (it.tipo == Movimiento.COMPRA) it.cantidad else -it.cantidad; it.dia to n }
}

fun vistaDe(f: FormularioInversion, hoy: LocalDate, nuevoId: String): VistaInversion {
    val c = f.corrige; val venta = f.tipo == Movimiento.VENTA
    // lo que no se ha tocado se queda como estaba, hasta el último decimal
    val calculada = f.modo == Modo.CALCULADA; val unitario = if (calculada) leerDecimal(f.otro) else null
    val importe = if (c != null && f.modo == Modo.PRECIO && f.importe == escrito(c.precio)) c.precio else leerDecimal(f.importe)
    val escrita = (if (c != null && f.cantidad == escrito(c.cantidad)) c.cantidad else leerDecimal(f.cantidad))?.takeIf { it.signum() > 0 }
    val cantidad = if (!calculada) escrita else calculada(importe, unitario, f.decimales)?.let { if (c != null && it.compareTo(c.cantidad) == 0) c.cantidad else it }
    val comision = if (c != null && f.comision == escrita(c.comision)) c.comision else if (f.comision.isBlank() || CERO.matches(f.comision.trim())) 0L else leerImporte(f.comision)
    val total = if (importe == null) null else if (calculada && cantidad != null) cantidad * unitario!! else if (f.modo != Modo.PRECIO) importe else cantidad?.times(importe)
    val excesivo = total != null && total > DEMASIADO
    val precio = if (importe == null || cantidad == null) null else if (f.modo == Modo.PRECIO) importe else if (calculada) unitario
        else if (c != null && cantidad == c.cantidad && f.importe == totalEscrito(c)) c.precio
        // el que se sabía de antes, si da ese total: es el del banco, sin dividir
        else leerDecimal(f.otro)?.takeIf { enCentimos(it * cantidad) == enCentimos(importe) } ?: importe.divide(cantidad, AL_DIVIDIR)
    // solo lo tienen las de la 3.6: se queda mientras no se toque el importe
    val cotizado = c?.cotizado?.takeIf { f.modo == Modo.TOTAL && cantidad == c.cantidad && f.importe == totalEscrito(c) }
    val neto = if (total == null || comision == null || excesivo) null else enCentimos(total) + if (venta) -comision else comision

    val saldos = saldos(f.activo?.operaciones.orEmpty().filter { it.id != c?.id })
    val eseDia = saldos.lastOrNull { it.first <= f.dia }?.second ?: BigDecimal.ZERO
    /** Lo menos que se tiene desde ese día en adelante, sin contar esta. */
    val minimo = saldos.filter { it.first > f.dia }.minOfOrNull { it.second }?.min(eseDia) ?: eseDia
    var falloDia = if (f.dia > hoy) "Elige hoy o un día anterior" else null
    var falloCantidad = if (cantidad != null) null else if (!calculada) "Escribe una cantidad, por ejemplo 2,5"
        else if (importe == null || unitario == null) null else "No sale una cantidad que valga: revisa el total, el precio y los decimales"
    if (cantidad != null && falloDia == null) {
        if (venta) {
            if (cantidad > minimo) falloCantidad = when {
                eseDia.signum() <= 0 -> "Ese día no tenías nada: cambia la fecha o apunta antes la compra"
                minimo.signum() <= 0 -> "Lo que tenías lo vendiste después: corrige antes esa venta"
                minimo < eseDia -> "Después vendiste más: pon ${textoCantidad(minimo)} o menos"
                else -> "Ese día tenías ${textoCantidad(eseDia)}: pon ${textoCantidad(eseDia)} o menos"
            }
        } else if (c != null) { // una compra nueva nunca estorba; una que se corrige puede dejar sin nada a una venta
            if (saldos.any { it.first < f.dia && it.second.signum() < 0 }) falloDia = "Vendiste antes de ese día: elige una fecha anterior"
            else if (cantidad < -minimo) falloCantidad = "Después vendiste más: pon ${textoCantidad(-minimo)} o más"
        }
    }
    val falloNombre = if (f.activo == null && f.hallazgo == null && f.nombre.isBlank()) "Ponle un nombre" else null
    val falloImporte = when {
        importe == null -> if (f.modo != Modo.PRECIO) "Escribe el total, por ejemplo 150" else "Escribe el precio de cada una, por ejemplo 12,99"
        excesivo -> "Sale un total enorme: revisa la cantidad y el importe"
        else -> null
    }
    val falloPrecio = if (calculada && unitario == null) "Escribe el precio de cada una, por ejemplo 12,99" else null
    val falloComision = when {
        comision == null -> "Escribe la comisión, por ejemplo 1,50, o déjala vacía"
        venta && neto != null && neto < 0 -> "La comisión no puede ser mayor que lo que cobras"
        else -> null
    }
    val vale = listOf(falloNombre, falloCantidad, falloImporte, falloPrecio, falloComision, falloDia).all { it == null }
    return VistaInversion(
        if (vale) Operacion(c?.id ?: nuevoId, f.dia, f.tipo, cantidad!!, precio!!, comision!!, cotizado) else null, falloNombre, falloCantidad, falloImporte, falloComision, falloDia,
        calculo = when {
            precio == null || excesivo -> null
            calculada -> "${if (f.clase == Clase.FONDO) "Participaciones" else "Cantidad"}: ${textoCantidad(cantidad!!)}, por ${dinero(enCentimos(total!!))}"
            f.modo == Modo.TOTAL -> "Sale a ${textoPrecio(precio)} cada una"
            neto == null || neto < 0 -> null
            else -> "Total: ${dinero(neto)}${if (comision == 0L) "" else if (venta) " sin la comisión" else " con comisión"}"
        },
        disponible = if (venta) eseDia.max(BigDecimal.ZERO) else null, falloPrecio = falloPrecio,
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
    val o = vistaDe(f.copy(activo = activo), hoy, f.corrige?.id ?: nuevoId()).operacion ?: return p
    if (activo != null) {
        val ops = if (f.corrige != null) activo.operaciones.map { if (it.id == o.id) o else it } else activo.operaciones + o
        return p.copy(activos = p.activos.map { if (it.id == activo.id) it.copy(operaciones = ops) else it })
    }
    val nuevo = f.hallazgo?.let { Activo(nuevoId(), it.nombre, it.clase, it.clave.fuente, it.clave.codigo, it.isin, it.sigla) } ?: Activo(nuevoId(), f.nombre.trim(), f.clase, Fuente.A_MANO)
    return p.copy(activos = p.activos + nuevo.copy(operaciones = listOf(o)))
}
/** Sin esa operación. null si entonces se habría vendido más de lo que se tenía. */
fun sinOperacion(a: Activo, operacion: String): Activo? {
    val (fuera, quedan) = a.operaciones.partition { it.id == operacion }
    // quitar una venta nunca deja a otra sin nada
    return if (fuera.any { it.tipo == Movimiento.COMPRA } && saldos(quedan).any { it.second.signum() < 0 }) null else a.copy(operaciones = quedan)
}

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
