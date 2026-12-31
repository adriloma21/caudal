package java.time.temporal

import java.time.DayOfWeek
import java.time.LocalDate

/** Lo que se puede escribir con un formato: cada letra de un patrón, su número. */
interface TemporalAccessor { fun campo(letra: Char): Int? }

enum class ChronoUnit {
    DAYS, WEEKS, MONTHS;
    fun between(desde: LocalDate, hasta: LocalDate): Long = when (this) {
        DAYS -> hasta.toEpochDay() - desde.toEpochDay()
        WEEKS -> (hasta.toEpochDay() - desde.toEpochDay()) / 7
        // meses enteros, como en Java
        MONTHS -> (meses(hasta) - meses(desde)) / 32
    }
    private fun meses(d: LocalDate) = (d.year * 12L + d.monthValue - 1) * 32 + d.dayOfMonth
}

class TemporalAdjuster internal constructor(internal val ajustar: (LocalDate) -> LocalDate)

object TemporalAdjusters {
    fun previousOrSame(cual: DayOfWeek) = TemporalAdjuster { it.minusDays((it.dayOfWeek.value - cual.value).mod(7).toLong()) }
    fun nextOrSame(cual: DayOfWeek) = TemporalAdjuster { it.plusDays((cual.value - it.dayOfWeek.value).mod(7).toLong()) }
    fun lastDayOfMonth() = TemporalAdjuster { it.withDayOfMonth(it.lengthOfMonth()) }
    fun firstDayOfMonth() = TemporalAdjuster { it.withDayOfMonth(1) }
}
