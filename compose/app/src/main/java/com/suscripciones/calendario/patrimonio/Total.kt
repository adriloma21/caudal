package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.cobros.Cambios
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * El total en el tiempo: lo invertido más lo que había en los bancos.
 * De un banco solo se sabe desde el primer saldo que se apuntó: de antes no se inventa nada.
 */

/** Un día del total, en céntimos. `faltan`: bancos de los que ese día aún no había ningún saldo, así que no están en `total`. */
data class DiaTotal(val dia: LocalDate, val invertido: Long, val bancos: Long, val faltan: Int) { val total get() = invertido + bancos }

/** El día del primer saldo que se sabe de la cuenta. */
val Cuenta.primerSaldo: LocalDate get() = antes.firstOrNull()?.dia ?: dia
/** El último saldo apuntado hasta ese día; null si aún no se había apuntado ninguno. */
private fun saldoSabido(c: Cuenta, d: LocalDate): Long? = if (c.dia <= d) c.saldo else c.antes.lastOrNull { it.dia <= d }?.saldo

/** Desde cuándo se sabe el saldo de todos los bancos; null sin bancos. */
fun completoDesde(cuentas: List<Cuenta>): LocalDate? = cuentas.maxOfOrNull { it.primerSaldo }

private const val REPARTIDOS = 120L

/** Vacío sin bancos o si todo empieza hoy. El último día es el mismo total que se ve arriba. */
fun totalEnElTiempo(p: Patrimonio, mercado: Mercado, cambios: Cambios?, hoy: LocalDate, plazo: Plazo): List<DiaTotal> {
    if (p.cuentas.isEmpty()) return emptyList()
    val r = resumenDe(p, mercado, cambios, hoy)
    // como en el resumen, las inversiones sin precio no cuentan
    val primeraCompra = (r.abiertas + r.cerradas).filter { it.valor != null }.flatMap { it.activo.operaciones }.minOfOrNull { it.dia }
    val primero = listOfNotNull(p.cuentas.minOf { it.primerSaldo }, primeraCompra).min()
    val desde = maxOf(primero, plazo.meses?.let { hoy.minusMonths(it) } ?: primero)
    val cuantos = ChronoUnit.DAYS.between(desde, hoy)
    if (cuantos < 1) return emptyList()
    val tramos = minOf(cuantos, REPARTIDOS - 1)
    // además de los repartidos, los días en que se apuntó un saldo: así cada cambio cae donde fue
    val apuntados = p.cuentas.flatMap { c -> c.antes.map { it.dia } + c.dia }.filter { it > desde && it < hoy }
    val dias = ((0 until tramos).map { desde.plusDays(it * cuantos / tramos) } + apuntados + hoy).distinct().sorted()
    val invertido = evolucion(p, mercado, cambios, hoy, plazo, tambien = dias).associate { it.dia to it.valor }
    return dias.map { d ->
        val saldos = p.cuentas.map { if (d == hoy) it.saldo else saldoSabido(it, d) }
        // antes de la primera compra no había nada invertido
        DiaTotal(d, if (d == hoy) r.valor else invertido[d] ?: 0L, saldos.sumOf { it ?: 0L }, saldos.count { it == null })
    }
}
