package com.suscripciones.calendario.cobros

import java.time.LocalDate
import java.time.YearMonth

/** `lleno`: su barra respecto al mes más caro, de 0 a 1. `sueltos`: los cobros de ese mes que no son de todos los meses. */
data class MesPrevisto(val nombre: String, val total: String, val lleno: Float, val sueltos: List<String>)
/** `resto`: lo que falta por pagar del mes en curso, que no entra en el total. */
data class Prevision(val total: String, val resto: String?, val meses: List<MesPrevisto>, val conPruebas: Boolean)

/** Lo que se pagará en los doce meses que siguen a este, con los precios y las fechas de ahora. Null si no hay nada por cobrar. */
fun previsionDe(subs: List<Suscripcion>, hoy: LocalDate): Prevision? {
    val este = YearMonth.from(hoy); val doce = (1L..12).map { este.plusMonths(it) }
    val porMes = subs.flatMap { cobrosEntre(it, hoy, doce.last().atEndOfMonth(), hoy) }.filter { it.estado == Estado.PENDIENTE }.groupBy { YearMonth.from(it.dia) }
    if (porMes.isEmpty()) return null
    val totales = doce.map { m -> porMes[m].orEmpty().sumOf { it.centimos } }; val mayor = maxOf(1L, totales.max())
    val meses = doce.mapIndexed { i, m ->
        val sueltos = porMes[m].orEmpty().filter { suelto(it) }.sortedByDescending { it.centimos }.map { "${it.sub.nombre} ${dinero(it.centimos)}" }
        MesPrevisto("${nombreMes(m.atDay(1).month).replaceFirstChar(Char::uppercase)} ${m.year}", dinero(totales[i]), totales[i].toFloat() / mayor, sueltos)
    }
    val resto = porMes[este]?.sumOf { it.centimos }?.let { "Lo que queda de ${nombreMes(este.month)}: ${dinero(it)}" }
    return Prevision(dinero(totales.sum()), resto, meses, porMes.values.flatten().any { it.sub.tipo == Tipo.PRUEBA && it.sub.tramo.ancla > hoy })
}

/** Se cobra cada más de un mes: trimestral, anual, cada 3 años... */
private fun suelto(c: Cobro): Boolean {
    val cada = (c.sub.tramos.lastOrNull { it.desde <= c.dia } ?: c.sub.tramo).cada
    return cada.meses > 1 || cada.semanas > 4
}
