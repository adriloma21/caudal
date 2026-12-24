package com.suscripciones.calendario.cobros

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** El próximo cobro de todas. Si coinciden varios el mismo día, por orden alfabético, como en el resto de la app. */
fun proximoDeTodas(subs: List<Suscripcion>, hoy: LocalDate): Cobro? =
    subs.mapNotNull { proximoCobro(it, hoy) }.minWithOrNull(compareBy<Cobro> { it.dia }.thenComparing({ it.sub.nombre }, alfabeto))

/** "Se cobra hoy", "Se cobra el lunes, en 4 días", "Se cobra el 3 de enero" */
fun cuandoSeCobra(dia: LocalDate, hoy: LocalDate): String = when (val faltan = ChronoUnit.DAYS.between(hoy, dia)) {
    0L -> "Se cobra hoy"
    1L -> "Se cobra mañana"
    in 2L..6L -> "Se cobra el ${diaLargo(dia).substringBefore(',')}, en $faltan días"
    else -> "Se cobra el ${largo(dia, hoy)}"
}

/** Los cobros del mes que van juntos bajo un título. */
data class Tanda(val titulo: String, val cobros: List<Cobro>)
/** Primero lo que pide algo, y lo pagado al final. */
fun tandasDelMes(cobros: List<Cobro>, mes: YearMonth, hoy: LocalDate): List<Tanda> {
    val por = cobros.groupBy { it.estado }
    fun suma(l: List<Cobro>) = dinero(l.sumOf { it.centimos })
    return listOfNotNull(
        por[Estado.FALLIDO]?.let { Tanda(if (it.size == 1) "Revisa este cobro" else "Revisa estos cobros", it) },
        por[Estado.PENDIENTE]?.let { Tanda(if (mes == YearMonth.from(hoy)) "Quedan ${suma(it)}" else "Por pagar, ${suma(it)}", it) },
        por[Estado.CADUCA]?.let { Tanda("Caduca", it) },
        por[Estado.PAGADO]?.let { Tanda("Pagado, ${suma(it)}", it) },
    )
}
