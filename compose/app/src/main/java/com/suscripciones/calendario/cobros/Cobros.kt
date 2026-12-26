package com.suscripciones.calendario.cobros

import java.text.Collator
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale

/** El mismo día en otro mes, o el último de ese mes si es más corto. */
fun mismoDia(dia: LocalDate, mes: YearMonth): LocalDate = mes.atDay(minOf(dia.dayOfMonth, mes.lengthOfMonth()))

/** Los días de cobro de unas condiciones entre dos fechas, ambas incluidas. */
fun diasDe(tramo: Tramo, desde: LocalDate, hasta: LocalDate): List<LocalDate> {
    val inicio = maxOf(desde, tramo.ancla)
    if (inicio > hasta) return emptyList()
    if (tramo.tipo == Tipo.UNICO) return if (desde <= tramo.ancla) listOf(tramo.ancla) else emptyList()
    val semanas = tramo.cada.semanas; val meses = tramo.cada.meses
    if (meses == 0) {
        val paso = 7L * semanas
        val saltos = (ChronoUnit.DAYS.between(tramo.ancla, inicio) + paso - 1) / paso
        return generateSequence(tramo.ancla.plusDays(saltos * paso)) { it.plusDays(paso) }.takeWhile { it <= hasta }.toList()
    }
    // siempre desde la fecha original, para que un día 31 vuelva al 31 después de febrero
    val primero = YearMonth.from(tramo.ancla)
    // se salta directamente a la primera vuelta que puede caer dentro, sin recorrer las de años atrás
    val ya = ((inicio.year - primero.year) * 12 + inicio.monthValue - primero.monthValue) / meses * meses
    return generateSequence(primero.plusMonths(ya.toLong())) { it.plusMonths(meses.toLong()) }.takeWhile { it <= YearMonth.from(hasta) }
        .map { mismoDia(tramo.ancla, it) }.filter { it in inicio..hasta }.toList()
}

fun cobrosEntre(sub: Suscripcion, desde: LocalDate, hasta: LocalDate, hoy: LocalDate): List<Cobro> = sub.tramos.flatMapIndexed { i, tramo ->
    val fin = sub.tramos.getOrNull(i + 1)?.desde?.minusDays(1) ?: hasta
    diasDe(tramo, maxOf(desde, tramo.desde), minOf(fin, hasta))
        .filter { dia -> dia in sub.marcas || sub.pausas.none { dia >= it.desde && (it.hasta == null || dia < it.hasta) } }
        .map { dia -> Cobro("${sub.id}-$dia", dia, tramo.centimos, sub.marcas[dia] ?: if (dia < hoy) Estado.PAGADO else Estado.PENDIENTE, sub) }
}

/** El día en que un pago único deja de valer; null si se renueva. */
fun caducidad(sub: Suscripcion): LocalDate? {
    val tramo = sub.tramo
    if (tramo.tipo != Tipo.UNICO) return null
    val semanas = tramo.cada.semanas; val meses = tramo.cada.meses
    return if (semanas > 0) tramo.ancla.plusWeeks(semanas.toLong()) else mismoDia(tramo.ancla, YearMonth.from(tramo.ancla).plusMonths(meses.toLong()))
}

fun caducada(sub: Suscripcion, hoy: LocalDate) = caducidad(sub)?.let { it <= hoy } ?: false
/** Prueba gratis que todavía no ha llegado a su primer cobro. */
fun enPrueba(sub: Suscripcion, hoy: LocalDate) = sub.tipo == Tipo.PRUEBA && sub.situacion == Situacion.ACTIVA && sub.tramo.ancla > hoy
/** El último día ya cobrado, si hay alguno. */
fun ultimoCobrado(sub: Suscripcion, hoy: LocalDate) = cobrosEntre(sub, sub.tramos[0].desde, hoy, hoy).lastOrNull()?.dia

/** Días que seguro que contienen el siguiente cobro. */
private fun alcance(tramo: Tramo) = tramo.cada.semanas * 7L + tramo.cada.meses * 31L + 7
/** El próximo cobro desde hoy, por lejos que caiga. */
fun proximoCobro(sub: Suscripcion, hoy: LocalDate): Cobro? {
    if (sub.situacion != Situacion.ACTIVA) return null
    return cobrosEntre(sub, hoy, maxOf(sub.tramo.ancla, hoy).plusDays(alcance(sub.tramo)), hoy).find { it.estado == Estado.PENDIENTE }
}
/** Fecha que propone el formulario al editar. */
fun proximoDia(sub: Suscripcion, hoy: LocalDate): LocalDate = diasDe(sub.tramo, hoy, maxOf(sub.tramo.ancla, hoy).plusDays(alcance(sub.tramo))).firstOrNull() ?: sub.tramo.ancla

internal fun alAno(tramo: Tramo): Double = tramo.centimos * (if (tramo.cada.semanas > 0) 52.0 / tramo.cada.semanas else 12.0 / tramo.cada.meses)
/** Lo que cuesta al mes, de media, en céntimos sin redondear. */
fun alMes(tramo: Tramo): Double = alAno(tramo) / 12

/** Alfabético en español. */
val alfabeto: Collator = Collator.getInstance(Locale.forLanguageTag("es"))

/** Lo que enseña el calendario en un mes: los cobros y lo que caduca. */
fun cobrosDelMes(subs: List<Suscripcion>, mes: YearMonth, hoy: LocalDate): List<Cobro> = subs.flatMap { sub ->
    val fin = caducidad(sub)?.takeIf { YearMonth.from(it) == mes && sub.situacion == Situacion.ACTIVA }
    cobrosEntre(sub, mes.atDay(1), mes.atEndOfMonth(), hoy) + listOfNotNull(fin?.let { Cobro("${sub.id}-ends", it, 0, Estado.CADUCA, sub) })
}.sortedWith(compareBy<Cobro> { it.dia }.thenComparing({ it.sub.nombre }, alfabeto))
