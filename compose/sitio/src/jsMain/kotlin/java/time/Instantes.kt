package java.time

import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor

private fun ahora(): Double = js("Date.now()")
private fun leerZona(): String = js("Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC'")
private var zona = ""; private var leida = 0.0
/** Preguntarla cuesta y las gráficas la piden cientos de veces seguidas: se vuelve a mirar cada pocos segundos, por si se viaja. */
private fun zonaDelNavegador(): String {
    val t = ahora()
    if (zona.isEmpty() || t - leida !in 0.0..5000.0) { zona = leerZona(); leida = t }
    return zona
}
private fun formatoDe(zona: String): JsAny = js("new Intl.DateTimeFormat('en-US', { timeZone: zona, hourCycle: 'h23', era: 'short', year: 'numeric', month: 'numeric', day: 'numeric', hour: 'numeric', minute: 'numeric', second: 'numeric' })")
/** Cuántos milisegundos va esa zona por delante de UTC en ese instante. */
private fun desfase(formato: JsAny, ms: Double): Double = js("""(() => {
    const p = {}; for (const x of formato.formatToParts(new Date(ms))) p[x.type] = x.value;
    const d = new Date(0); d.setUTCFullYear(p.era === 'BC' ? 1 - Number(p.year) : Number(p.year), Number(p.month) - 1, Number(p.day));
    d.setUTCHours(Number(p.hour) % 24, Number(p.minute), Number(p.second), 0);
    return d.getTime() - Math.floor(ms / 1000) * 1000;
})()""")

/** Un momento exacto, con precisión de milisegundos. */
class Instant private constructor(private val ms: Long) : Comparable<Instant>, TemporalAccessor {
    override fun campo(letra: Char): Int? = null
    fun toEpochMilli() = ms
    val epochSecond get() = ms.floorDiv(1000L)
    fun plusMillis(n: Long) = Instant(ms + n)
    fun minusMillis(n: Long) = Instant(ms - n)
    fun plusSeconds(n: Long) = Instant(ms + n * 1000)
    fun minusSeconds(n: Long) = Instant(ms - n * 1000)
    fun atZone(zona: ZoneId) = ZonedDateTime(this, zona)
    fun isAfter(o: Instant) = ms > o.ms
    fun isBefore(o: Instant) = ms < o.ms
    override fun compareTo(other: Instant) = ms.compareTo(other.ms)
    override fun equals(other: Any?) = other is Instant && ms == other.ms
    override fun hashCode() = ms.hashCode()
    override fun toString(): String {
        val s = ms.floorDiv(1000L); val resto = ms.mod(1000L)
        val dia = LocalDate.ofEpochDay(s.floorDiv(86400L)); val t = s.mod(86400L).toInt()
        fun dos(n: Int) = n.toString().padStart(2, '0')
        return "${dia}T${dos(t / 3600)}:${dos(t / 60 % 60)}:${dos(t % 60)}${if (resto == 0L) "" else ".${resto.toString().padStart(3, '0')}"}Z"
    }
    companion object {
        fun ofEpochMilli(n: Long) = Instant(n)
        fun ofEpochSecond(n: Long) = Instant(n * 1000)
        val EPOCH = Instant(0)
        fun now() = Instant(ahora().toLong())
        private val ISO = Regex("""(\d{4})-(\d\d)-(\d\d)[Tt](\d\d):(\d\d):(\d\d)(?:\.(\d{1,9}))?([Zz]|[+-]\d\d(?::?\d\d)?)""")
        fun parse(t: CharSequence): Instant {
            fun mal(): Nothing = throw DateTimeParseException("Text '$t' could not be parsed")
            val (a, mes, d, h, min, s, f, z) = (ISO.matchEntire(t) ?: mal()).destructured
            if (h.toInt() > 23 || min.toInt() > 59 || s.toInt() > 59) mal()
            val dia = try { LocalDate.of(a.toInt(), mes.toInt(), d.toInt()) } catch (_: DateTimeException) { mal() }
            val desfasado = if (z == "Z" || z == "z") 0 else (if (z[0] == '-') -1 else 1) * (z.substring(1, 3).toInt() * 3600 + z.substring(3).removePrefix(":").ifEmpty { "0" }.toInt() * 60)
            val segundos = dia.toEpochDay() * 86400 + h.toInt() * 3600 + min.toInt() * 60 + s.toInt() - desfasado
            return Instant(segundos * 1000 + f.padEnd(3, '0').take(3).toInt())
        }
    }
}

abstract class ZoneId {
    abstract val id: String
    /** Segundos por delante de UTC en ese momento. */
    internal abstract fun segundosEn(ms: Long): Long
    /** El momento en que en esta zona es esa fecha y hora (dadas como si fueran UTC). */
    internal fun instanteDe(local: Long): Long {
        val antes = segundosEn(local - 86_400_000) * 1000; val despues = segundosEn(local + 86_400_000) * 1000
        if (antes == despues) return local - antes
        // en el cambio de hora: si vale el de antes se usa ese, como hace Java
        if (segundosEn(local - antes) * 1000 == antes) return local - antes
        if (segundosEn(local - despues) * 1000 == despues) return local - despues
        return local - antes
    }
    override fun toString() = id
    override fun equals(other: Any?) = other is ZoneId && other.id == id
    override fun hashCode() = id.hashCode()

    companion object {
        private val hechas = HashMap<String, ZoneId>()
        fun of(nombre: String): ZoneId = when (nombre) {
            "Z", "UTC" -> ZoneOffset.UTC
            else -> hechas.getOrPut(nombre) {
                val formato = try { formatoDe(nombre) } catch (_: Throwable) { throw DateTimeException("Unknown time-zone ID: $nombre") }
                Zona(nombre, formato)
            }
        }
        fun systemDefault(): ZoneId = of(zonaDelNavegador())
    }
}

private class Zona(override val id: String, private val formato: JsAny) : ZoneId() {
    override fun segundosEn(ms: Long) = desfase(formato, ms.toDouble()).toLong() / 1000
}

class ZoneOffset private constructor(private val segundos: Int) : ZoneId() {
    override val id get() = if (segundos == 0) "Z" else (if (segundos < 0) "-" else "+") + (kotlin.math.abs(segundos) / 3600).toString().padStart(2, '0') + ":" + (kotlin.math.abs(segundos) / 60 % 60).toString().padStart(2, '0')
    override fun segundosEn(ms: Long) = segundos.toLong()
    companion object {
        val UTC = ZoneOffset(0)
        fun ofHours(h: Int) = ZoneOffset(h * 3600)
    }
}

class ZonedDateTime internal constructor(private val instante: Instant, val zone: ZoneId) : TemporalAccessor {
    private val local: LocalDateTime by lazy {
        val s = instante.epochSecond + zone.segundosEn(instante.toEpochMilli())
        val t = s.mod(86400L).toInt()
        LocalDateTime.of(LocalDate.ofEpochDay(s.floorDiv(86400L)), LocalTime.of(t / 3600, t / 60 % 60, t % 60, instante.toEpochMilli().mod(1000L).toInt() * 1_000_000))
    }
    override fun campo(letra: Char): Int? = local.campo(letra)
    val year get() = local.year
    val monthValue get() = local.monthValue
    val dayOfMonth get() = local.dayOfMonth
    val hour get() = local.hour
    val minute get() = local.minute
    fun toLocalDate() = local.toLocalDate()
    fun toLocalTime() = local.toLocalTime()
    fun toLocalDateTime() = local
    fun toInstant() = instante
    fun toEpochSecond() = instante.epochSecond
    fun format(f: DateTimeFormatter) = f.format(this)
    override fun toString() = "$local[${zone.id}]"
}
