package java.time

import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.time.temporal.TemporalAdjuster

/*
 * Las fechas de Java que usa la app, para el navegador. El reloj y las zonas horarias los pone el navegador;
 * las cuentas del calendario son las de siempre (gregoriano).
 */

enum class DayOfWeek : TemporalAccessor {
    MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY, SATURDAY, SUNDAY;
    val value get() = ordinal + 1
    override fun campo(letra: Char): Int? = if (letra == 'E') value else null
    companion object { fun of(n: Int) = entries[n - 1] }
}

enum class Month : TemporalAccessor {
    JANUARY, FEBRUARY, MARCH, APRIL, MAY, JUNE, JULY, AUGUST, SEPTEMBER, OCTOBER, NOVEMBER, DECEMBER;
    val value get() = ordinal + 1
    override fun campo(letra: Char): Int? = if (letra == 'M' || letra == 'L') value else null
    fun length(bisiesto: Boolean) = when (this) { FEBRUARY -> if (bisiesto) 29 else 28; APRIL, JUNE, SEPTEMBER, NOVEMBER -> 30; else -> 31 }
    companion object { fun of(n: Int) = if (n in 1..12) entries[n - 1] else throw DateTimeException("Invalid value for MonthOfYear: $n") }
}

open class DateTimeException(message: String) : RuntimeException(message)
class DateTimeParseException(message: String) : DateTimeException(message)

private fun bisiesto(ano: Int) = ano % 4 == 0 && (ano % 100 != 0 || ano % 400 == 0)
private fun largoDe(ano: Int, mes: Int) = Month.of(mes).length(bisiesto(ano))
private fun dos(n: Int) = n.toString().padStart(2, '0')
private fun cuatro(ano: Int) = if (ano in 0..9999) ano.toString().padStart(4, '0') else if (ano < 0) "-${(-ano).toString().padStart(4, '0')}" else "+$ano"

private const val ANO_MAXIMO = 999_999_999

/** Días desde el 1-1-1970 (algoritmo de Howard Hinnant). */
private fun diasDesdeCivil(ano: Int, mes: Int, dia: Int): Long {
    val a = if (mes <= 2) ano - 1L else ano.toLong()
    val era = (if (a >= 0) a else a - 399) / 400
    val ae = a - era * 400
    val da = (153 * (if (mes > 2) mes - 3 else mes + 9) + 2) / 5 + dia - 1
    return era * 146097 + ae * 365 + ae / 4 - ae / 100 + da - 719468
}

class LocalDate private constructor(val year: Int, val monthValue: Int, val dayOfMonth: Int) : Comparable<LocalDate>, TemporalAccessor {
    val month get() = Month.of(monthValue)
    val dayOfWeek get() = DayOfWeek.entries[(toEpochDay() + 3).mod(7)]
    val dayOfYear get() = (toEpochDay() - diasDesdeCivil(year, 1, 1)).toInt() + 1
    val isLeapYear get() = bisiesto(year)
    fun lengthOfMonth() = largoDe(year, monthValue)
    fun lengthOfYear() = if (bisiesto(year)) 366 else 365

    override fun campo(letra: Char): Int? = when (letra) { 'y' -> year; 'M', 'L' -> monthValue; 'd' -> dayOfMonth; 'E' -> dayOfWeek.value; else -> null }

    fun toEpochDay(): Long = diasDesdeCivil(year, monthValue, dayOfMonth)
    fun plusDays(n: Long) = if (n == 0L) this else ofEpochDay(toEpochDay() + n)
    fun minusDays(n: Long) = plusDays(-n)
    fun plusWeeks(n: Long) = plusDays(n * 7)
    fun minusWeeks(n: Long) = plusDays(-n * 7)
    fun plusMonths(n: Long): LocalDate {
        if (n == 0L) return this
        val total = year * 12L + (monthValue - 1) + n
        val a = total.floorDiv(12L).toInt(); val m = total.mod(12L).toInt() + 1
        return of(a, m, minOf(dayOfMonth, largoDe(a, m)))
    }
    fun minusMonths(n: Long) = plusMonths(-n)
    fun plusYears(n: Long) = plusMonths(n * 12)
    fun minusYears(n: Long) = plusMonths(-n * 12)
    fun withDayOfMonth(dia: Int) = of(year, monthValue, dia)
    fun withMonth(mes: Int) = of(year, mes, minOf(dayOfMonth, largoDe(year, mes)))
    fun withYear(ano: Int) = of(ano, monthValue, minOf(dayOfMonth, largoDe(ano, monthValue)))
    fun with(ajuste: TemporalAdjuster): LocalDate = ajuste.ajustar(this)

    fun atStartOfDay(): LocalDateTime = LocalDateTime.of(this, LocalTime.MIDNIGHT)
    fun atStartOfDay(zona: ZoneId): ZonedDateTime = atStartOfDay().atZone(zona)
    fun atTime(hora: LocalTime): LocalDateTime = LocalDateTime.of(this, hora)
    fun atTime(hora: Int, minuto: Int): LocalDateTime = LocalDateTime.of(this, LocalTime.of(hora, minuto))

    fun isAfter(o: LocalDate) = compareTo(o) > 0
    fun isBefore(o: LocalDate) = compareTo(o) < 0
    fun isEqual(o: LocalDate) = compareTo(o) == 0
    fun format(f: DateTimeFormatter) = f.format(this)

    override fun compareTo(other: LocalDate): Int =
        if (year != other.year) year.compareTo(other.year) else if (monthValue != other.monthValue) monthValue - other.monthValue else dayOfMonth - other.dayOfMonth
    override fun equals(other: Any?) = other is LocalDate && year == other.year && monthValue == other.monthValue && dayOfMonth == other.dayOfMonth
    override fun hashCode() = year * 512 + monthValue * 32 + dayOfMonth
    override fun toString() = "${cuatro(year)}-${dos(monthValue)}-${dos(dayOfMonth)}"

    companion object {
        val MIN: LocalDate = LocalDate(-ANO_MAXIMO, 1, 1)
        val MAX: LocalDate = LocalDate(ANO_MAXIMO, 12, 31)
        val EPOCH: LocalDate = LocalDate(1970, 1, 1)
        fun of(ano: Int, mes: Int, dia: Int): LocalDate {
            if (ano !in -ANO_MAXIMO..ANO_MAXIMO || mes !in 1..12 || dia < 1 || dia > largoDe(ano, mes)) throw DateTimeException("Invalid date $ano-$mes-$dia")
            return LocalDate(ano, mes, dia)
        }
        fun of(ano: Int, mes: Month, dia: Int) = of(ano, mes.value, dia)
        fun ofEpochDay(dias: Long): LocalDate {
            val z = dias + 719468
            val era = (if (z >= 0) z else z - 146096) / 146097
            val de = z - era * 146097
            val ae = (de - de / 1460 + de / 36524 - de / 146096) / 365
            val da = de - (365 * ae + ae / 4 - ae / 100)
            val mp = (5 * da + 2) / 153
            val d = (da - (153 * mp + 2) / 5 + 1).toInt()
            val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
            return of((ae + era * 400 + if (m <= 2) 1 else 0).toInt(), m, d)
        }
        private val ISO = Regex("""(\d{4}|[+-]\d{4,9})-(\d\d)-(\d\d)""")
        fun parse(t: CharSequence?): LocalDate {
            t!!
            val m = ISO.matchEntire(t) ?: throw DateTimeParseException("Text '$t' could not be parsed")
            val (a, mes, d) = m.destructured
            return try { of(a.toInt(), mes.toInt(), d.toInt()) } catch (e: DateTimeException) { throw DateTimeParseException("Text '$t' could not be parsed: ${e.message}") }
        }
        fun now(): LocalDate = LocalDateTime.now().toLocalDate()
    }
}

class YearMonth private constructor(val year: Int, val monthValue: Int) : Comparable<YearMonth>, TemporalAccessor {
    val month get() = Month.of(monthValue)
    override fun campo(letra: Char): Int? = when (letra) { 'y' -> year; 'M', 'L' -> monthValue; else -> null }
    fun lengthOfMonth() = largoDe(year, monthValue)
    fun atDay(dia: Int) = LocalDate.of(year, monthValue, dia)
    fun atEndOfMonth() = atDay(lengthOfMonth())
    fun plusMonths(n: Long): YearMonth {
        val total = year * 12L + (monthValue - 1) + n
        return of(total.floorDiv(12L).toInt(), total.mod(12L).toInt() + 1)
    }
    fun minusMonths(n: Long) = plusMonths(-n)
    fun plusYears(n: Long) = plusMonths(n * 12)
    fun minusYears(n: Long) = plusMonths(-n * 12)
    fun isAfter(o: YearMonth) = compareTo(o) > 0
    fun isBefore(o: YearMonth) = compareTo(o) < 0
    override fun compareTo(other: YearMonth) = if (year != other.year) year.compareTo(other.year) else monthValue - other.monthValue
    override fun equals(other: Any?) = other is YearMonth && year == other.year && monthValue == other.monthValue
    override fun hashCode() = year * 16 + monthValue
    override fun toString() = "${cuatro(year)}-${dos(monthValue)}"

    companion object {
        fun of(ano: Int, mes: Int): YearMonth = if (mes in 1..12) YearMonth(ano, mes) else throw DateTimeException("Invalid value for MonthOfYear: $mes")
        fun of(ano: Int, mes: Month) = of(ano, mes.value)
        fun from(t: TemporalAccessor) = of(t.campo('y')!!, t.campo('M')!!)
        private val ISO = Regex("""(\d{4})-(\d\d)""")
        fun parse(t: CharSequence?): YearMonth {
            t!!
            val m = ISO.matchEntire(t) ?: throw DateTimeParseException("Text '$t' could not be parsed")
            return of(m.groupValues[1].toInt(), m.groupValues[2].toInt())
        }
        fun now() = from(LocalDate.now())
    }
}

class LocalTime private constructor(val hour: Int, val minute: Int, val second: Int, val nano: Int) : Comparable<LocalTime>, TemporalAccessor {
    override fun campo(letra: Char): Int? = when (letra) { 'H' -> hour; 'm' -> minute; 's' -> second; 'S' -> nano / 1_000_000; else -> null }
    fun toSecondOfDay() = hour * 3600 + minute * 60 + second
    fun isAfter(o: LocalTime) = compareTo(o) > 0
    fun isBefore(o: LocalTime) = compareTo(o) < 0
    fun format(f: DateTimeFormatter) = f.format(this)
    override fun compareTo(other: LocalTime) = if (toSecondOfDay() != other.toSecondOfDay()) toSecondOfDay() - other.toSecondOfDay() else nano - other.nano
    override fun equals(other: Any?) = other is LocalTime && compareTo(other) == 0
    override fun hashCode() = toSecondOfDay() * 31 + nano
    override fun toString() = "${dos(hour)}:${dos(minute)}" + if (second == 0 && nano == 0) "" else ":${dos(second)}" + if (nano == 0) "" else ".${(nano / 1_000_000).toString().padStart(3, '0')}"

    companion object {
        fun of(hora: Int, minuto: Int, segundo: Int = 0, nano: Int = 0): LocalTime {
            if (hora !in 0..23 || minuto !in 0..59 || segundo !in 0..59) throw DateTimeException("Invalid time $hora:$minuto:$segundo")
            return LocalTime(hora, minuto, segundo, nano)
        }
        val MIDNIGHT = of(0, 0)
        val MIN = of(0, 0)
        val MAX = of(23, 59, 59, 999_999_999)
        private val ISO = Regex("""(\d\d):(\d\d)(?::(\d\d)(?:\.(\d{1,9}))?)?""")
        fun parse(t: CharSequence?): LocalTime {
            t!!
            val m = ISO.matchEntire(t) ?: throw DateTimeParseException("Text '$t' could not be parsed")
            val (h, min, s, f) = m.destructured
            return try { of(h.toInt(), min.toInt(), s.ifEmpty { "0" }.toInt(), if (f.isEmpty()) 0 else f.padEnd(9, '0').toInt()) } catch (e: DateTimeException) { throw DateTimeParseException("Text '$t' could not be parsed: ${e.message}") }
        }
        fun now() = LocalDateTime.now().toLocalTime()
    }
}

class LocalDateTime private constructor(private val fecha: LocalDate, private val horaDelDia: LocalTime) : Comparable<LocalDateTime>, TemporalAccessor {
    val year get() = fecha.year
    val monthValue get() = fecha.monthValue
    val month get() = fecha.month
    val dayOfMonth get() = fecha.dayOfMonth
    val dayOfWeek get() = fecha.dayOfWeek
    val hour get() = horaDelDia.hour
    val minute get() = horaDelDia.minute
    val second get() = horaDelDia.second
    override fun campo(letra: Char): Int? = fecha.campo(letra) ?: horaDelDia.campo(letra)
    fun toLocalDate() = fecha
    fun toLocalTime() = horaDelDia

    private fun segundos() = fecha.toEpochDay() * 86400 + horaDelDia.toSecondOfDay()
    fun plusSeconds(n: Long): LocalDateTime {
        val t = segundos() + n
        val s = t.mod(86400L).toInt()
        return of(LocalDate.ofEpochDay(t.floorDiv(86400L)), LocalTime.of(s / 3600, s / 60 % 60, s % 60, horaDelDia.nano))
    }
    fun plusMinutes(n: Long) = plusSeconds(n * 60)
    fun minusMinutes(n: Long) = plusSeconds(-n * 60)
    fun plusHours(n: Long) = plusSeconds(n * 3600)
    fun plusDays(n: Long) = of(fecha.plusDays(n), horaDelDia)
    fun minusDays(n: Long) = plusDays(-n)

    fun atZone(zona: ZoneId): ZonedDateTime = ZonedDateTime(Instant.ofEpochMilli(zona.instanteDe(segundos() * 1000) + horaDelDia.nano / 1_000_000), zona)
    fun isAfter(o: LocalDateTime) = compareTo(o) > 0
    fun isBefore(o: LocalDateTime) = compareTo(o) < 0
    fun format(f: DateTimeFormatter) = f.format(this)

    override fun compareTo(other: LocalDateTime) = fecha.compareTo(other.fecha).let { if (it != 0) it else horaDelDia.compareTo(other.horaDelDia) }
    override fun equals(other: Any?) = other is LocalDateTime && fecha == other.fecha && horaDelDia == other.horaDelDia
    override fun hashCode() = fecha.hashCode() xor horaDelDia.hashCode()
    override fun toString() = "${fecha}T$horaDelDia"

    companion object {
        fun of(fecha: LocalDate, hora: LocalTime) = LocalDateTime(fecha, hora)
        fun of(ano: Int, mes: Int, dia: Int, hora: Int, minuto: Int, segundo: Int = 0) = of(LocalDate.of(ano, mes, dia), LocalTime.of(hora, minuto, segundo))
        fun parse(t: CharSequence): LocalDateTime {
            val partes = t.split('T')
            if (partes.size != 2) throw DateTimeParseException("Text '$t' could not be parsed")
            return of(LocalDate.parse(partes[0]), LocalTime.parse(partes[1]))
        }
        fun now(): LocalDateTime = Instant.now().atZone(ZoneId.systemDefault()).toLocalDateTime()
    }
}
