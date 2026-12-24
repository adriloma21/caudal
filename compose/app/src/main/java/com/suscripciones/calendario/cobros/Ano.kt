package com.suscripciones.calendario.cobros

import java.time.LocalDate
import java.time.Month

/** Un mes del año en la ficha. Sin `estado`, ese mes no hay cobro. */
data class Casilla(val letra: String, val estado: Estado?)
data class AnoDeUna(val titulo: String, val casillas: List<Casilla>, val leido: String)

/** Los doce meses del año de una suscripción. Si en un mes hay varios cobros, manda el que más importa: fallido, luego pendiente. Null si este año no tiene ninguno. */
fun anoDe(sub: Suscripcion, hoy: LocalDate): AnoDeUna? {
    val cobros = cobrosEntre(sub, LocalDate.of(hoy.year, 1, 1), LocalDate.of(hoy.year, 12, 31), hoy).filter { it.estado != Estado.CADUCA }
    if (cobros.isEmpty()) return null
    val porMes = cobros.groupBy { it.dia.month }
    val estados = Month.entries.associateWith { m -> porMes[m]?.map { it.estado }?.let { l -> listOf(Estado.FALLIDO, Estado.PENDIENTE, Estado.PAGADO).first { it in l } } }
    fun meses(e: Estado) = estados.filterValues { it == e }.keys.map(::nombreMes).takeIf { it.isNotEmpty() }?.joinToString()
    return AnoDeUna(
        "Pagado este año: ${dinero(cobros.filter { it.estado == Estado.PAGADO }.sumOf { it.centimos })}",
        estados.map { (m, e) -> Casilla(nombreMes(m).take(1).uppercase(), e) },
        listOfNotNull(meses(Estado.PAGADO)?.let { "Pagado: $it" }, meses(Estado.FALLIDO)?.let { "Falló: $it" }, meses(Estado.PENDIENTE)?.let { "Pendiente: $it" }).joinToString(". "),
    )
}

/** El cobro que se puede dar por pagado desde la ficha: el que se tocó; si no, el último si falló; y si no, el siguiente cuando falta un mes o menos. */
fun diaPorPagar(sub: Suscripcion, tocado: LocalDate?, hoy: LocalDate): LocalDate? =
    if (enPrueba(sub, hoy)) null else tocado ?: cobrosEntre(sub, sub.tramos[0].desde, hoy, hoy).lastOrNull()?.takeIf { it.estado == Estado.FALLIDO }?.dia ?: proximoCobro(sub, hoy)?.dia?.takeIf { it <= hoy.plusDays(31) }
