package java.time.temporal

import java.time.DayOfWeek
import java.time.LocalDate

/** Lo que se puede escribir con un formato: cada letra de un patrón, su número. */
interface TemporalAccessor { fun campo(letra: Char): Int? }

enum class ChronoUnit {
    DAYS, WEEKS;
    fun between(desde: LocalDate, hasta: LocalDate): Long = (hasta.toEpochDay() - desde.toEpochDay()) / if (this == WEEKS) 7 else 1
}

class TemporalAdjuster internal constructor(internal val ajustar: (LocalDate) -> LocalDate)

object TemporalAdjusters {
    fun previousOrSame(cual: DayOfWeek) = TemporalAdjuster { it.minusDays((it.dayOfWeek.value - cual.value).mod(7).toLong()) }
    fun nextOrSame(cual: DayOfWeek) = TemporalAdjuster { it.plusDays((cual.value - it.dayOfWeek.value).mod(7).toLong()) }
    fun lastDayOfMonth() = TemporalAdjuster { it.withDayOfMonth(it.lengthOfMonth()) }
    fun firstDayOfMonth() = TemporalAdjuster { it.withDayOfMonth(1) }
}
