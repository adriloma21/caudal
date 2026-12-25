package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/*
 * «Si vendes hoy»: qué pasaría con una venta que no se ha hecho. No se guarda nada.
 * El IRPF es orientativo: la escala del ahorro (art. 66 y 76 de la Ley del IRPF, Manual de Renta 2025 de la
 * Agencia Tributaria), sin las del País Vasco ni Navarra. No sirve para la declaración.
 */

/** `compras`: las que saldrían, de la más antigua a la más nueva, con lo que costó cada parte. Importes en céntimos. */
data class SimulacionVenta(val cantidad: BigDecimal, val cobrado: Long, val coste: Long, val compras: List<Origen>) {
    val ganancia get() = cobrado - coste
    /** Alguna parte no costó nada: un regalo. */
    val conRegalos get() = compras.any { it.coste.signum() == 0 }
}

/** `precio`: euros por unidad. null si no hay nada que vender. Si se pide más de lo que hay, se vende lo que hay. */
fun simularVenta(a: Activo, cantidad: BigDecimal, precio: BigDecimal, hoy: LocalDate): SimulacionVenta? {
    if (cantidad.signum() <= 0) return null
    // una salida consume las compras en el mismo orden que una venta, y además dice cuáles
    val compras = origenDe(a, Operacion("si-vendo-hoy", hoy, Movimiento.SALIDA, cantidad, precio))
    if (compras.isEmpty()) return null
    val sale = compras.fold(BigDecimal.ZERO) { s, c -> s + c.cantidad }
    return SimulacionVenta(sale, enCentimos(sale * precio), enCentimos(compras.fold(BigDecimal.ZERO) { s, c -> s + c.coste }), compras)
}

/** Los decimales de una cripto: más no se venden ni se leen. */
private const val DE_UNA_CRIPTO = 8

/** Cuántas hay que vender para sacar `euros` (en céntimos). Pedir lo que vale todo, o más, es venderlo todo. */
fun cantidadPara(euros: Long, tienes: BigDecimal, precio: BigDecimal): BigDecimal =
    if (euros >= enCentimos(tienes * precio)) tienes else enEuros(euros).divide(precio, DE_UNA_CRIPTO, RoundingMode.HALF_UP).min(tienes)

/** Hasta cuánto llega cada tramo, en céntimos, y su tanto por ciento. */
private val TRAMOS = listOf(6_000_00L to 19, 50_000_00L to 21, 200_000_00L to 23, 300_000_00L to 27, Long.MAX_VALUE to 30)

/** Lo que se paga por una base del ahorro, en céntimos. */
fun cuotaDelAhorro(base: Long): Long {
    var desde = 0L; var centesimas = 0L
    for ((hasta, tipo) in TRAMOS) { if (base > desde) centesimas += (minOf(base, hasta) - desde) * tipo; desde = hasta }
    return (centesimas + 50) / 100
}

/** Lo ganado vendiendo y los dividendos e intereses van por separado; una pérdida solo resta de estos hasta una cuarta parte. */
private fun base(vendiendo: Long, cobrado: Long) = if (vendiendo >= 0) vendiendo + cobrado else cobrado - minOf(-vendiendo, cobrado / 4)

/** Cuánto cambia el IRPF del año por esta venta: negativo si una pérdida hace que se pague menos. */
fun irpfDeLaVenta(ganancia: Long, ganadoEsteAno: Long, dividendosEsteAno: Long): Long =
    cuotaDelAhorro(base(ganadoEsteAno + ganancia, dividendosEsteAno)) - cuotaDelAhorro(base(ganadoEsteAno, dividendosEsteAno))

/** Lo ganado (o perdido) en lo que ya se ha vendido este año. */
fun ganadoEsteAno(p: Patrimonio, hoy: LocalDate): Long = ventasDe(p, hoy.year).sumOf { it.ganancia }
/** Dividendos e intereses apuntados este año, antes de la retención. */
fun dividendosEsteAno(p: Patrimonio, hoy: LocalDate): Long = p.activos.sumOf { a -> a.dividendos.filter { it.dia.year == hoy.year }.sumOf { it.neto + it.retencion } }
