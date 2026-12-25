package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * La meta de ahorro: cuánto falta, cuándo se llegaría y cuánto haría falta apartar cada mes.
 * Lo ahorrado es lo que se ha metido en inversiones menos lo que se ha sacado, más lo que han cambiado los bancos.
 * Lo que suban o bajen las inversiones no cuenta: no se puede contar con ello.
 */

/** Lo que se ha apartado de media cada mes, en céntimos, mirando los últimos `meses`. */
data class Ritmo(val alMes: Long, val meses: Int)

/** Con menos días, un solo ingreso lo cambiaría todo. */
private const val DIAS_MINIMOS = 60L
private const val DIAS_DEL_MES = 365.25 / 12

/** El saldo que había ese día. De antes del primero que se apuntó no se sabe nada: se toma ese, y así no parece ahorrado. */
private fun saldoEn(c: Cuenta, dia: LocalDate): Long =
    if (c.dia <= dia) c.saldo else (c.antes.lastOrNull { it.dia <= dia } ?: c.antes.firstOrNull())?.saldo ?: c.saldo

/** null: aún no hay dos meses de datos. */
fun ritmoDeAhorro(p: Patrimonio, hoy: LocalDate): Ritmo? {
    val primero = (p.activos.flatMap { a -> a.operaciones.map { it.dia } } + p.cuentas.map { it.antes.firstOrNull()?.dia ?: it.dia }).minOrNull() ?: return null
    val desde = maxOf(primero, hoy.minusMonths(12)); val dias = ChronoUnit.DAYS.between(desde, hoy)
    if (dias < DIAS_MINIMOS) return null
    // lo del primer día es de donde se partía
    val invertido = p.activos.flatMap { it.operaciones }.filter { it.dia > desde }.sumOf { o ->
        val bruto = enCentimos(o.cantidad * o.precio)
        when (o.tipo) { Movimiento.COMPRA -> bruto + o.comision; Movimiento.VENTA -> -(bruto - o.comision); else -> 0L }
    }
    val bancos = p.cuentas.sumOf { it.saldo - saldoEn(it, desde) }
    val meses = dias / DIAS_DEL_MES
    return Ritmo(Math.round((invertido + bancos) / meses), Math.round(meses).toInt())
}

/**
 * `tanto`: por ciento, sin redondear hacia arriba: el 100 solo cuando se llega. `prevista`: null si no se puede saber o está `muyLejos`.
 * `hacenFalta`: al mes para llegar a la fecha puesta. `tarde`: al ritmo de ahora se llega después de ese mes.
 */
data class Avance(
    val total: Long, val falta: Long, val parte: Float, val tanto: Int,
    val prevista: LocalDate?, val muyLejos: Boolean, val hacenFalta: Long?, val tarde: Boolean,
) { val conseguida get() = falta == 0L }

private const val MESES_MAXIMOS = 600L
private fun repartido(total: Long, entre: Long) = total / entre + if (total % entre == 0L) 0 else 1

/** `total`: todo el patrimonio de ahora, en céntimos. */
fun avanceDe(meta: Meta, total: Long, ritmo: Ritmo?, hoy: LocalDate): Avance {
    val falta = (meta.euros - total).coerceAtLeast(0)
    val tanto = if (falta == 0L) 100 else BigDecimal.valueOf(total.coerceAtLeast(0)).movePointRight(2).divide(BigDecimal.valueOf(meta.euros), 0, RoundingMode.DOWN).toInt()
    val meses = ritmo?.alMes?.takeIf { it > 0 && falta > 0 }?.let { repartido(falta, it) }
    val prevista = meses?.takeIf { it <= MESES_MAXIMOS }?.let { hoy.plusMonths(it) }
    val fecha = meta.fecha?.takeIf { falta > 0 && it > hoy }
    return Avance(
        total, falta, if (falta == 0L) 1f else (total.coerceAtLeast(0).toDouble() / meta.euros).toFloat(), tanto,
        prevista, muyLejos = meses != null && meses > MESES_MAXIMOS,
        hacenFalta = fecha?.let { repartido(falta, ChronoUnit.MONTHS.between(hoy, it).coerceAtLeast(1)) },
        tarde = fecha != null && meses != null && (prevista == null || prevista.withDayOfMonth(1) > fecha.withDayOfMonth(1)),
    )
}
