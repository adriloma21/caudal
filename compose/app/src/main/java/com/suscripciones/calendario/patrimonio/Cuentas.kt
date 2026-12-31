package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.cobros.Cambios
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.exp

/** Un precio ya en euros. `aMano`: lo escribió la persona. */
data class EnEuros(val precio: BigDecimal, val dia: LocalDate, val aMano: Boolean)

/** Cómo va una inversión. Lo que depende del precio es null si no se sabe. Los importes, en céntimos. */
data class Posicion(
    val activo: Activo,
    /** Lo que queda sin vender. */
    val cantidad: BigDecimal,
    /** Lo que costó cada unidad de las que quedan, con su comisión de compra. */
    val medio: BigDecimal?,
    /** Lo que costaron las que quedan, con comisión. */
    val puesto: Long,
    val precio: EnEuros?, val valor: Long?,
    /** De lo que queda: valor menos puesto, y en tanto por uno. */
    val ganancia: Long?, val rentabilidad: Double?,
    /** Lo que ha cambiado el valor desde el cierre anterior. */
    val hoy: Long?,
    /** Lo ganado o perdido en lo ya vendido, con sus comisiones, vendiendo primero lo más antiguo. */
    val realizado: Long,
    val comisiones: Long, val primera: LocalDate?,
    /** Al año, contando cuándo entró y salió cada euro (TIR). null con menos de un año o si no se puede saber. */
    val alAno: Double?,
) { val cerrada get() = cantidad.signum() == 0 }

data class Parte(val clase: Clase, val valor: Long, /** De 0 a 1. */ val peso: Double)
data class Resumen(
    /** Las que aún se tienen, de más a menos valor; las que no tienen precio, al final. */
    val abiertas: List<Posicion>, val cerradas: List<Posicion>,
    /** Solo de las que tienen precio, para que valor, puesto y ganancia cuadren. */
    val valor: Long, val puesto: Long, val ganancia: Long, val rentabilidad: Double?, val hoy: Long?,
    val realizado: Long, val comisiones: Long, val alAno: Double?, val reparto: List<Parte>,
    val sinPrecio: List<Posicion>,
    /** El precio más antiguo de los que se usan. */
    val precioMasViejo: LocalDate?,
)

/** Lo vendido con ganancia o pérdida en un año, para la declaración. Orientativo. */
data class Venta(val activo: Activo, val dia: LocalDate, val cantidad: BigDecimal, val cobrado: Long, val coste: Long) { val ganancia get() = cobrado - coste }

/** Un día de la evolución: lo que valía y lo que se había puesto, en céntimos. */
data class Dia(val dia: LocalDate, val valor: Long, val puesto: Long)
enum class Plazo(val nombre: String, val meses: Long?) { MES("1 mes", 1), MEDIO("6 meses", 6), ANO("1 año", 12), TODO("Todo", null) }

private val PRECISION = MathContext.DECIMAL128
/** Un tope para que una cantidad disparatada no dé la vuelta a un Long, ni sumando muchas. */
private val TOPE = BigDecimal(1_000_000_000_000_000)
internal fun enCentimos(euros: BigDecimal): Long = euros.movePointRight(2).setScale(0, RoundingMode.HALF_UP).max(-TOPE).min(TOPE).toLong()
internal fun enEuros(centimos: Long): BigDecimal = BigDecimal.valueOf(centimos, 2)
private fun BigDecimal.entre(n: BigDecimal) = divide(n, PRECISION)

/** Por día; el mismo día, antes lo que entra que lo que sale y luego como se apuntaron. */
internal fun enOrden(ops: List<Operacion>) = ops.sortedWith(compareBy({ it.dia }, { !it.tipo.suma }))

/** Lo que se cobró o se pagó por una operación, con su comisión. Por un regalo, nada: todo lo que valga es ganancia. */
private val Operacion.importe: BigDecimal get() = if (tipo == Movimiento.REGALO) BigDecimal.ZERO else cantidad * precio + if (tipo.suma) enEuros(comision) else -enEuros(comision)

/** `dia`: el de la compra, aunque llegara después por un traspaso. */
private class Lote(val dia: LocalDate, val cantidad: BigDecimal, val coste: BigDecimal) {
    var queda = cantidad
    // se multiplica antes de dividir: un lote entero cuesta justo lo que costó, sin decimales perdidos
    fun coste(parte: BigDecimal): BigDecimal = if (parte.compareTo(cantidad) == 0) coste else (coste * parte).entre(cantidad)
}
private class Vendida(val op: Operacion, val coste: BigDecimal) { val cobrado get() = op.importe }
/** Lo que se tenía después de una operación. */
/** `apuntado`: el día de la operación de la que es `precio`. */
private class Foto(val dia: LocalDate, val cantidad: BigDecimal, val puesto: BigDecimal, val precio: BigDecimal, val apuntado: LocalDate = dia)

/** Lo que llega se reparte entre sus compras como estaban repartidas en el fondo de origen, sin que se pierda ni un decimal. */
private fun lotesDe(o: Operacion): List<Lote> {
    val total = o.origen.fold(BigDecimal.ZERO) { s, c -> s + c.cantidad }
    if (total.signum() <= 0) return listOf(Lote(o.dia, o.cantidad, o.origen.fold(BigDecimal.ZERO) { s, c -> s + c.coste }))
    var van = BigDecimal.ZERO; var antes = BigDecimal.ZERO
    return o.origen.map { c ->
        van += c.cantidad
        val hasta = if (van.compareTo(total) == 0) o.cantidad else (o.cantidad * van).entre(total)
        Lote(c.dia, hasta - antes, c.coste).also { antes = hasta }
    }
}

/** Las operaciones una detrás de otra. Sale primero lo comprado antes; lo que llegó por un traspaso cuenta desde que se compró en el fondo de origen. */
private class Historia(a: Activo) {
    val ops = enOrden(a.operaciones.filter { it.cantidad.signum() > 0 })
    val ventas = mutableListOf<Vendida>(); val fotos = mutableListOf<Foto>()
    /** Las compras de las que era lo que se llevó cada traspaso, por su `id`. */
    val traspasado = mutableMapOf<String, List<Origen>>()
    var cantidad: BigDecimal = BigDecimal.ZERO; var puesto: BigDecimal = BigDecimal.ZERO
    init {
        val lotes = ArrayDeque<Lote>(); var enteros = BigDecimal.ZERO // lo que costaron los lotes a los que les queda algo
        fun entra(l: Lote) { lotes.add(lotes.indexOfLast { it.dia <= l.dia } + 1, l); enteros += l.coste; cantidad += l.cantidad }
        fun foto(dia: LocalDate, precio: BigDecimal, apuntado: LocalDate = dia) {
            // casi siempre solo el primero está empezado; un traspaso puede poner delante otro más antiguo
            puesto = if (lotes.isEmpty()) BigDecimal.ZERO else lotes.fold(enteros) { s, l -> if (l.queda === l.cantidad) s else s - l.coste + l.coste(l.queda) }
            fotos += Foto(dia, cantidad, puesto, precio, apuntado)
        }
        /** Las que se quedan por el camino al moverlas salen de lo más antiguo, pero lo que costaron se queda en las demás: no es una venta. */
        fun seQueda(comision: BigDecimal) {
            var falta = comision; var suelto = BigDecimal.ZERO // lo que costaron los lotes que se han ido enteros
            fun cambiaElPrimero(queda: BigDecimal, coste: BigDecimal) { lotes.addFirst(Lote(lotes.removeFirst().also { enteros -= it.coste }.dia, queda, coste)); enteros += coste }
            while (falta.signum() > 0 && lotes.isNotEmpty()) {
                val l = lotes.first(); val parte = falta.min(l.queda); val coste = l.coste(l.queda) + suelto
                falta -= parte; cantidad -= parte
                if (parte.compareTo(l.queda) == 0) { lotes.removeFirst(); enteros -= l.coste; suelto = coste }
                else { cambiaElPrimero(l.queda - parte, coste); suelto = BigDecimal.ZERO }
            }
            if (suelto.signum() != 0) lotes.firstOrNull()?.let { cambiaElPrimero(it.queda, it.coste(it.queda) + suelto) }
        }
        val porElCamino = ArrayDeque(a.mudanzas.filter { it.comision.signum() > 0 }.sortedBy { it.dia })
        fun mover(toca: (Mudanza) -> Boolean) {
            while (porElCamino.firstOrNull()?.let(toca) == true) {
                val m = porElCamino.removeFirst(); seQueda(m.comision); val antes = fotos.lastOrNull()
                foto(m.dia, antes?.precio ?: BigDecimal.ZERO, antes?.apuntado ?: m.dia)
            }
        }
        for (o in ops) {
            // el mismo día, lo que llega va antes de moverlo, y lo que sale, después
            mover { it.dia < o.dia || it.dia == o.dia && !o.tipo.suma }
            if (o.tipo.suma) { if (o.tipo == Movimiento.ENTRADA && o.origen.isNotEmpty()) lotesDe(o).forEach(::entra) else entra(Lote(o.dia, o.cantidad, o.importe)) }
            else {
                // el formulario no deja vender de más; si aun así llegara, lo que sobra se cuenta sin coste
                var falta = o.cantidad; var coste = BigDecimal.ZERO; val partes = mutableListOf<Origen>()
                while (falta.signum() > 0 && lotes.isNotEmpty()) {
                    val l = lotes.first(); val parte = falta.min(l.queda)
                    l.coste(parte).let { coste += it; partes += Origen(l.dia, parte, it) }; falta -= parte; l.queda -= parte; cantidad -= parte
                    if (l.queda.signum() == 0) { lotes.removeFirst(); enteros -= l.coste }
                }
                if (o.tipo == Movimiento.VENTA) ventas += Vendida(o, coste) else traspasado[o.id] = partes.filter { it.cantidad.signum() > 0 }
            }
            foto(o.dia, o.precio)
        }
        mover { true }
    }
}

/** De qué compras es lo que se lleva esa SALIDA, que puede no estar aún apuntada. Vacío si ese día no había nada. */
internal fun origenDe(a: Activo, salida: Operacion): List<Origen> = Historia(a.copy(operaciones = a.operaciones.filter { it.id != salida.id } + salida)).traspasado[salida.id].orEmpty()

/**
 * Pone al día de qué compras viene cada traspaso cuyo fondo de origen está en la app: al corregir una compra de aquel, cambia lo que llegó a este.
 * Lo que ya no tiene de dónde salir se queda como estaba.
 */
internal fun cuadrarTraspasos(p: Patrimonio): Patrimonio {
    var q = p; val cuantos = p.activos.sumOf { a -> a.operaciones.count { it.tipo == Movimiento.SALIDA } }
    // de un fondo a otro y de ese a un tercero: cada vuelta lo lleva un paso más allá
    repeat(cuantos) {
        val salen = q.activos.filter { a -> a.operaciones.any { it.tipo == Movimiento.SALIDA } }.fold(emptyMap<String, List<Origen>>()) { m, a -> m + Historia(a).traspasado }
        val nuevo = q.copy(activos = q.activos.map { a ->
            if (a.operaciones.none { it.tipo == Movimiento.ENTRADA }) a
            else a.copy(operaciones = a.operaciones.map { o -> salen[o.id]?.takeIf { o.tipo == Movimiento.ENTRADA && it.isNotEmpty() && it != o.origen }?.let { o.copy(origen = it) } ?: o })
        })
        if (nuevo == q) return q
        q = nuevo
    }
    return q
}

/** Algunas bolsas cotizan en la centésima parte de su moneda: 100 «GBp» son una libra. */
private val CENTESIMAS = mapOf("GBp" to "GBP", "GBX" to "GBP", "ZAc" to "ZAR", "ILA" to "ILS")
/** Lo que hay que dividir para pasar de esa moneda a euros; null si no se sabe el cambio. */
private fun divisor(divisa: String, cambios: Cambios?): BigDecimal? {
    val entera = CENTESIMAS[divisa]
    val cambio = if (divisa == "EUR") BigDecimal.ONE else cambios?.porEuro?.get(entera ?: divisa)?.takeIf { it.isFinite() && it > 0 }?.let { BigDecimal.valueOf(it) }
    return if (entera != null) cambio?.movePointRight(2) else cambio
}
private fun aEuros(precio: BigDecimal, divisor: BigDecimal) = if (divisor.compareTo(BigDecimal.ONE) == 0) precio else precio.entre(divisor)

/** El precio de ahora y el del cierre anterior, en euros. */
private fun precioDe(a: Activo, mercado: Mercado, cambios: Cambios?, hoy: LocalDate): Pair<EnEuros, BigDecimal?>? {
    val c = a.clave?.let { mercado.cotizaciones[it] }?.takeIf { it.precio.signum() > 0 }; val d = c?.let { divisor(it.divisa, cambios) }
    if (c == null || d == null) return a.aMano?.let { EnEuros(it.precio, it.dia, true) to null }
    val dia = Instant.ofEpochMilli(c.momento).atZone(ZoneId.systemDefault()).toLocalDate()
    return EnEuros(aEuros(c.precio, d), minOf(dia, hoy), false) to c.anterior?.takeIf { it.signum() > 0 }?.let { aEuros(it, d) }
}
/** Con un fin de semana largo el último cierre es de hace cuatro días; más atrás ya no es el cambio de «hoy». */
private const val DIAS_DE_HOY = 4L

private class Flujo(val dia: LocalDate, val euros: Double)
/**
 * `valor`: lo que se sacaría hoy por lo que queda.
 * En un traspaso no entra ni sale dinero: lo que se puso, el día que se puso, pasa de un fondo al otro. Así la suma de los dos no lo cuenta dos veces.
 */
private fun flujosDe(a: Activo, valor: Long?, hoy: LocalDate): List<Flujo> {
    val traspasos = a.operaciones.any { it.tipo == Movimiento.SALIDA }; val traspasado = if (traspasos) Historia(a).traspasado else emptyMap()
    val todos = a.operaciones.flatMap { o ->
        when (o.tipo) {
            Movimiento.REGALO -> emptyList()
            Movimiento.COMPRA -> listOf(Flujo(o.dia, -o.importe.toDouble())); Movimiento.VENTA -> listOf(Flujo(o.dia, o.importe.toDouble()))
            Movimiento.ENTRADA -> o.origen.map { Flujo(it.dia, -it.coste.toDouble()) }; Movimiento.SALIDA -> traspasado[o.id].orEmpty().map { Flujo(it.dia, it.coste.toDouble()) }
        }
    }
    // lo que se fue entero ya no es de este fondo: no cuenta ni como fecha
    val suyos = if (!traspasos) todos else todos.groupBy { it.dia }.map { (dia, l) -> Flujo(dia, l.sumOf { it.euros }) }.filter { abs(it.euros) >= .005 }
    // un dividendo es dinero que ha vuelto
    return suyos + a.dividendos.map { Flujo(it.dia, it.neto / 100.0) } + listOfNotNull(valor?.takeIf { it > 0 }?.let { Flujo(hoy, it / 100.0) })
}

/** El tanto anual con el que todo lo que entró y salió queda a cero. Con menos de un año entre lo primero y lo último saldría un disparate. */
private fun tir(flujos: List<Flujo>): Double? {
    val primero = flujos.minOfOrNull { it.dia } ?: return null
    if (ChronoUnit.DAYS.between(primero, flujos.maxOf { it.dia }) < 365) return null
    // se busca x = ln(1 + tanto): así el tanto nunca baja de -100 %
    val anos = DoubleArray(flujos.size) { ChronoUnit.DAYS.between(primero, flujos[it].dia) / 365.0 }
    fun neto(x: Double): Double { var s = 0.0; for (i in anos.indices) s += flujos[i].euros * exp(-x * anos[i]); return s }
    val cero = neto(0.0); if (!cero.isFinite()) return null; if (cero == 0.0) return 0.0
    // si sobra dinero el tanto es positivo y si falta, negativo: se aleja del cero hasta que cambia de signo, con un límite
    var cerca = 0.0; var lejos = if (cero > 0) 0.1 else -0.1
    while (true) {
        val v = neto(lejos); if (!v.isFinite()) return null
        if (v == 0.0 || (v > 0) != (cero > 0)) break
        cerca = lejos; lejos *= 1.5; if (lejos > 9 || lejos < -9) return null
    }
    repeat(80) { val medio = (cerca + lejos) / 2; if ((neto(medio) > 0) == (cero > 0)) cerca = medio else lejos = medio }
    return (exp((cerca + lejos) / 2) - 1).takeIf { it.isFinite() }
}

fun posicionDe(a: Activo, mercado: Mercado, cambios: Cambios?, hoy: LocalDate): Posicion {
    val h = Historia(a); val cerrada = h.cantidad.signum() == 0; val puesto = enCentimos(h.puesto)
    val (precio, anterior) = precioDe(a, mercado, cambios, hoy) ?: (null to null)
    val valor = if (cerrada) 0L else precio?.let { enCentimos(h.cantidad * it.precio) }; val ganancia = valor?.let { it - puesto }
    return Posicion(
        a, h.cantidad, if (cerrada) null else h.puesto.entre(h.cantidad), puesto, precio, valor,
        ganancia, ganancia?.takeIf { puesto > 0 }?.let { it.toDouble() / puesto },
        hoy = if (cerrada || precio == null || anterior == null || ChronoUnit.DAYS.between(precio.dia, hoy) > DIAS_DE_HOY) null else enCentimos(h.cantidad * (precio.precio - anterior)),
        realizado = enCentimos(h.ventas.fold(BigDecimal.ZERO) { s, v -> s + v.cobrado - v.coste }),
        comisiones = a.operaciones.sumOf { it.comision }, primera = h.ops.minOfOrNull { o -> o.origen.minOfOrNull { it.dia } ?: o.dia },
        alAno = if (valor == null) null else tir(flujosDe(a, valor, hoy)),
    )
}

fun resumenDe(p: Patrimonio, mercado: Mercado, cambios: Cambios?, hoy: LocalDate): Resumen {
    val todas = p.activos.map { posicionDe(it, mercado, cambios, hoy) }; val (cerradas, quedan) = todas.partition { it.cerrada }
    val abiertas = quedan.sortedByDescending { it.valor ?: -1 }; val (con, sin) = abiertas.partition { it.valor != null }
    val valor = con.sumOf { it.valor ?: 0L }; val puesto = con.sumOf { it.puesto }
    return Resumen(
        abiertas, cerradas.sortedByDescending { c -> c.activo.operaciones.maxOfOrNull { it.dia } ?: LocalDate.MIN },
        valor, puesto, valor - puesto, if (puesto > 0) (valor - puesto).toDouble() / puesto else null, con.mapNotNull { it.hoy }.takeIf { it.isNotEmpty() }?.sum(),
        todas.sumOf { it.realizado }, todas.sumOf { it.comisiones },
        // sin saber lo que vale hoy, lo que se pagó por ella parecería perdido
        alAno = tir(todas.filter { it.valor != null }.flatMap { flujosDe(it.activo, it.valor, hoy) }),
        reparto = if (valor <= 0) emptyList() else con.groupBy { it.activo.clase }.map { (clase, l) -> l.sumOf { it.valor ?: 0L }.let { Parte(clase, it, it.toDouble() / valor) } }.filter { it.valor > 0 }.sortedByDescending { it.valor },
        sinPrecio = sin, precioMasViejo = con.mapNotNull { it.precio }.filterNot { it.aMano }.minOfOrNull { it.dia },
    )
}

private const val PUNTOS = 120
/**
 * Para la gráfica. Vacía si no hay con qué dibujarla. `activo`: solo ese. `tambien`: días que han de salir además de los repartidos.
 * No hay histórico de cambios: los precios pasados en otra moneda se pasan a euros con el cambio de ahora.
 */
fun evolucion(p: Patrimonio, mercado: Mercado, cambios: Cambios?, hoy: LocalDate, plazo: Plazo, activo: String? = null, tambien: List<LocalDate> = emptyList()): List<Dia> {
    val r = resumenDe(Patrimonio(p.activos.filter { activo == null || it.id == activo }), mercado, cambios, hoy)
    // las que no tienen precio tampoco cuentan en el resumen: si contaran aquí, la gráfica caería de golpe al final
    val lineas = (r.abiertas + r.cerradas).filter { it.valor != null }.map { Linea(it.activo, mercado, cambios) }
    val primera = lineas.mapNotNull { it.fotos.firstOrNull()?.dia }.minOrNull() ?: return emptyList()
    val desde = maxOf(primera, plazo.meses?.let { hoy.minusMonths(it) } ?: primera); val dias = ChronoUnit.DAYS.between(desde, hoy)
    if (dias < 1) return emptyList()
    val tramos = minOf(dias, PUNTOS - 1L)
    val cuales = ((0 until tramos).map { i -> desde.plusDays(i * dias / tramos) } + tambien.filter { it > desde && it < hoy }).distinct().sorted()
    val pasados = cuales.map { d -> Dia(d, lineas.sumOf { it.valor(d) }, lineas.sumOf { it.puesto(d) }) }
    return (pasados + Dia(hoy, r.valor, r.puesto)).takeIf { l -> l.any { it.valor > 0 } } ?: emptyList()
}
/** Lo que se ha tenido de una inversión y a cuánto estaba cada día. */
private class Linea(a: Activo, mercado: Mercado, cambios: Cambios?) {
    val fotos = Historia(a).fotos
    private val serie = a.clave?.let { mercado.series[it] }; private val divisor = serie?.let { divisor(it.divisa, cambios) }
    private val puntos = if (serie == null || divisor == null) emptyList() else serie.puntos; private val aMano = a.aMano
    private fun foto(d: LocalDate) = fotos.lastOrNull { it.dia <= d }
    fun puesto(d: LocalDate): Long = foto(d)?.let { enCentimos(it.puesto) } ?: 0
    fun valor(d: LocalDate): Long {
        val f = foto(d)?.takeIf { it.cantidad.signum() > 0 } ?: return 0
        // sin serie, lo último que se sabe: lo que se pagó o lo que se escribió a mano
        val precio = ultimo(d)?.let { p -> divisor?.let { aEuros(p.precio, it) } } ?: aMano?.takeIf { puntos.isEmpty() && it.dia <= d && it.dia >= f.apuntado }?.precio ?: f.precio
        return enCentimos(f.cantidad * precio)
    }
    private fun ultimo(d: LocalDate): Punto? { val i = puntos.binarySearchBy(d) { it.dia }; return puntos.getOrNull(if (i >= 0) i else -i - 2) }
}

/** Un regalo con lo que valía al llegar, en céntimos. */
data class Regalo(val activo: Activo, val dia: LocalDate, val cantidad: BigDecimal, val valor: Long)
fun regalosDe(p: Patrimonio, ano: Int): List<Regalo> = p.activos.flatMap { a ->
    a.operaciones.filter { it.tipo == Movimiento.REGALO && it.dia.year == ano }.map { Regalo(a, it.dia, it.cantidad, enCentimos(it.cantidad * it.precio)) }
}.sortedBy { it.dia }

/** `descuadra`: de algún sitio salió más de lo que había apuntado en él. `lugar` null: sin indicar. */
data class PorLugar(val partes: List<Pair<Lugar?, BigDecimal>>, val descuadra: Boolean)
/** Cuántas hay en cada sitio, de más a menos. Lo que se vendió o se movió de más en uno se descuenta de lo que no dice dónde está. */
fun porLugar(a: Activo): PorLugar {
    val saldos = saldosPorSitio(a.operaciones, a.mudanzas)
    val faltan = saldos.filterKeys { it != null }.values.filter { it.signum() < 0 }.fold(BigDecimal.ZERO, BigDecimal::add)
    val sueltas = (saldos[null] ?: BigDecimal.ZERO) + faltan
    val partes = saldos.filter { (l, n) -> l != null && n.signum() > 0 }.toList<Lugar?, BigDecimal>() + listOf(null to sueltas).filter { it.second.signum() > 0 }
    return PorLugar(partes.sortedByDescending { it.second }, sueltas.signum() < 0)
}

fun ventasDe(p: Patrimonio, ano: Int): List<Venta> = p.activos.flatMap { a ->
    Historia(a).ventas.filter { it.op.dia.year == ano }.map { Venta(a, it.op.dia, it.op.cantidad, enCentimos(it.cobrado), enCentimos(it.coste)) }
}.sortedBy { it.dia }

/** Los días de saldos que se guardan de cada cuenta. */
private const val SALDOS = 400
/** La cuenta con su saldo de hoy; el que tenía, si era de otro día, se guarda para la gráfica. */
fun conSaldo(vieja: Cuenta?, id: String, banco: String?, nombre: String?, saldo: Long, tae: BigDecimal?, hoy: LocalDate): Cuenta {
    val antes = vieja?.let { v -> (v.antes + Saldo(v.dia, v.saldo)).filter { it.dia < hoy }.takeLast(SALDOS) }.orEmpty()
    return Cuenta(id, banco, nombre, saldo, hoy, tae, antes)
}

/** La deuda con lo que queda hoy; lo de antes se recuerda, como con los saldos de un banco. */
fun conDeuda(vieja: Deuda?, id: String, tipo: TipoDeuda, nombre: String?, pendiente: Long, hoy: LocalDate): Deuda {
    val antes = vieja?.let { v -> (v.antes + Saldo(v.dia, v.pendiente)).filter { it.dia < hoy }.takeLast(SALDOS) }.orEmpty()
    return Deuda(id, tipo, nombre, pendiente, hoy, antes)
}
