package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.cobros.Cambios
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * El total en el tiempo: lo invertido más lo que había en los bancos.
 * De un banco solo se sabe desde el primer saldo que se apuntó, y de antes no se inventa nada:
 * la gráfica empieza cuando se sabe el de todos. Antes no hay total, y dibujarlo parecería una subida que no ha existido.
 */

/** Un día del total, en céntimos. */
data class DiaTotal(val dia: LocalDate, val invertido: Long, val bancos: Long) { val total get() = invertido + bancos }

/** El día del primer saldo que se sabe de la cuenta. */
val Cuenta.primerSaldo: LocalDate get() = antes.firstOrNull()?.dia ?: dia
/** El último saldo apuntado hasta ese día, que no puede ser anterior al primero. */
private fun saldoEl(c: Cuenta, d: LocalDate): Long = if (c.dia <= d) c.saldo else c.antes.last { it.dia <= d }.saldo

/** Desde cuándo se sabe el saldo de todos los bancos; null sin bancos. */
fun completoDesde(cuentas: List<Cuenta>): LocalDate? = cuentas.maxOfOrNull { it.primerSaldo }

private const val REPARTIDOS = 120L

/** Vacío sin bancos o si de alguno solo se sabe desde hoy. El último día es el mismo total que se ve arriba. */
fun totalEnElTiempo(p: Patrimonio, mercado: Mercado, cambios: Cambios?, hoy: LocalDate, plazo: Plazo): List<DiaTotal> {
    val completo = completoDesde(p.cuentas) ?: return emptyList()
    val r = resumenDe(p, mercado, cambios, hoy)
    val desde = maxOf(completo, plazo.meses?.let { hoy.minusMonths(it) } ?: completo)
    val cuantos = ChronoUnit.DAYS.between(desde, hoy)
    if (cuantos < 1) return emptyList()
    val tramos = minOf(cuantos, REPARTIDOS - 1)
    // además de los repartidos, los días en que se apuntó un saldo: así cada cambio cae donde fue
    val apuntados = p.cuentas.flatMap { c -> c.antes.map { it.dia } + c.dia }.filter { it > desde && it < hoy }
    val dias = ((0 until tramos).map { desde.plusDays(it * cuantos / tramos) } + apuntados + hoy).distinct().sorted()
    val invertido = evolucion(p, mercado, cambios, hoy, plazo, tambien = dias).associate { it.dia to it.valor }
    // antes de la primera compra no había nada invertido
    return dias.map { d -> DiaTotal(d, if (d == hoy) r.valor else invertido[d] ?: 0L, p.cuentas.sumOf { if (d == hoy) it.saldo else saldoEl(it, d) }) }
}
