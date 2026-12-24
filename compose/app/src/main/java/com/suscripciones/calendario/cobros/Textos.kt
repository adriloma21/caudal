package com.suscripciones.calendario.cobros

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.time.temporal.TemporalAdjusters
import java.util.Locale

val ES: Locale = Locale.forLanguageTag("es-ES")

/** "12,99 €". Como en España, el punto de los miles sale a partir de cinco cifras. */
fun dinero(centimos: Long): String {
    val enteros = (centimos / 100).toString()
    val miles = if (enteros.length < 5) enteros else enteros.reversed().chunked(3).joinToString(".").reversed()
    return "$miles,${(centimos % 100).toString().padStart(2, '0')}\u00a0€"
}

private fun formato(patron: String) = DateTimeFormatter.ofPattern(patron, ES)
private val MES = formato("LLLL"); private val DIA_MES = formato("d 'de' MMMM"); private val CORTO = formato("d MMM")
private val FILA = formato("EEE, d MMM"); private val LARGO = formato("EEEE, d 'de' MMMM"); private val SEMANA = formato("EEE")

fun nombreMes(mes: TemporalAccessor): String = MES.format(mes)
fun diaYMes(dia: LocalDate): String = DIA_MES.format(dia)
fun diaCorto(dia: LocalDate): String = CORTO.format(dia)
fun diaFila(dia: LocalDate): String = FILA.format(dia)
fun diaLargo(dia: LocalDate): String = LARGO.format(dia)
fun diaSemana(dia: LocalDate): String = SEMANA.format(dia)

/** Las semanas, de lunes a domingo, que enseña la hoja de un mes. */
fun semanasDe(mes: YearMonth): List<List<LocalDate>> =
    generateSequence(mes.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) { it.plusWeeks(1) }
        .takeWhile { it <= mes.atEndOfMonth() }.map { lunes -> List(7) { lunes.plusDays(it.toLong()) } }.toList()
