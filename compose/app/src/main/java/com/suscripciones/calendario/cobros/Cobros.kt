package com.suscripciones.calendario.cobros

import java.text.Collator
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Cada cuánto se cobra: en semanas o en meses, nunca las dos. */
data class Periodo(val semanas: Int = 0, val meses: Int = 0) {
    companion object {
        /** "month", "year"… o una propia: "3y" es cada 3 años, "18m" cada 18 meses, "2w" cada 2 semanas. */
        fun de(texto: String): Periodo = when (texto) {
            "week" -> Periodo(semanas = 1)
            "month" -> Periodo(meses = 1)
            "quarter" -> Periodo(meses = 3)
            "half" -> Periodo(meses = 6)
            "year" -> Periodo(meses = 12)
            else -> {
                val n = texto.dropLast(1).toInt()
                when (texto.last()) { 'w' -> Periodo(semanas = n); 'm' -> Periodo(meses = n); else -> Periodo(meses = n * 12) }
            }
        }
    }
}

enum class Tipo { RENUEVA, UNICO, PRUEBA }

/** Condiciones de cobro que valen desde un día hasta que empiezan las siguientes. Los importes van en céntimos. */
data class Tramo(val desde: LocalDate, val ancla: LocalDate, val cada: Periodo, val centimos: Long, val tipo: Tipo = Tipo.RENUEVA)

/** Tiempo sin cobros. `hasta` es el primer día en que vuelve a cobrarse. */
data class Pausa(val desde: LocalDate, val hasta: LocalDate?)

/** CADUCA no es un cobro: marca el día en que deja de valer un pago único. */
enum class Estado { PAGADO, PENDIENTE, FALLIDO, CADUCA }

data class Aspecto(val marca: String? = null, val color: Long = 0xFF444444)

data class Suscripcion(
    val id: String, val nombre: String, val aspecto: Aspecto, val tramos: List<Tramo>,
    val pausas: List<Pausa> = emptyList(), val marcas: Map<LocalDate, Estado> = emptyMap(),
)

data class Cobro(val clave: String, val dia: LocalDate, val centimos: Long, val estado: Estado, val sub: Suscripcion)

/** El mismo día en otro mes, o el último de ese mes si es más corto. */
fun mismoDia(dia: LocalDate, mes: YearMonth): LocalDate = mes.atDay(minOf(dia.dayOfMonth, mes.lengthOfMonth()))

/** Los días de cobro de unas condiciones entre dos fechas, ambas incluidas. */
fun diasDe(tramo: Tramo, desde: LocalDate, hasta: LocalDate): List<LocalDate> {
    val inicio = maxOf(desde, tramo.ancla)
    if (inicio > hasta) return emptyList()
    if (tramo.tipo == Tipo.UNICO) return if (desde <= tramo.ancla) listOf(tramo.ancla) else emptyList()
    val (semanas, meses) = tramo.cada
    if (meses == 0) {
        val paso = 7L * semanas
        val saltos = (ChronoUnit.DAYS.between(tramo.ancla, inicio) + paso - 1) / paso
        return generateSequence(tramo.ancla.plusDays(saltos * paso)) { it.plusDays(paso) }.takeWhile { it <= hasta }.toList()
    }
    // siempre desde la fecha original, para que un día 31 vuelva al 31 después de febrero
    val primero = YearMonth.from(tramo.ancla)
    return generateSequence(primero) { it.plusMonths(meses.toLong()) }.takeWhile { it <= YearMonth.from(hasta) }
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
    val tramo = sub.tramos.last()
    if (tramo.tipo != Tipo.UNICO) return null
    val (semanas, meses) = tramo.cada
    return if (semanas > 0) tramo.ancla.plusWeeks(semanas.toLong()) else mismoDia(tramo.ancla, YearMonth.from(tramo.ancla).plusMonths(meses.toLong()))
}

private val alfabeto: Collator = Collator.getInstance(Locale.forLanguageTag("es"))

/** Lo que enseña el calendario en un mes: los cobros y lo que caduca. */
fun cobrosDelMes(subs: List<Suscripcion>, mes: YearMonth, hoy: LocalDate): List<Cobro> = subs.flatMap { sub ->
    val fin = caducidad(sub)?.takeIf { YearMonth.from(it) == mes && sub.pausas.none { p -> p.hasta == null } }
    cobrosEntre(sub, mes.atDay(1), mes.atEndOfMonth(), hoy) + listOfNotNull(fin?.let { Cobro("${sub.id}-ends", it, 0, Estado.CADUCA, sub) })
}.sortedWith(compareBy<Cobro> { it.dia }.thenComparing({ it.sub.nombre }, alfabeto))
