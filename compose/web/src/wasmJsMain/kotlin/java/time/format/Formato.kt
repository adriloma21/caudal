package java.time.format

import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAccessor
import java.util.Locale

/* Los patrones que usa la app, con los nombres en español. */

private val MESES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")
private val MESES_CORTOS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sept", "oct", "nov", "dic")
private val DIAS = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo")
private val DIAS_CORTOS = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")

class DateTimeFormatter private constructor(private val trozos: List<Pair<String, Boolean>>, private val zona: ZoneId?) {
    fun withZone(zona: ZoneId) = DateTimeFormatter(trozos, zona)

    fun format(cuando: TemporalAccessor): String {
        val t = if (cuando is Instant) cuando.atZone(zona ?: throw IllegalStateException("Sin zona horaria")) else cuando
        return buildString {
            for ((trozo, esCampo) in trozos) {
                if (!esCampo) { append(trozo); continue }
                val letra = trozo[0]; val cuantas = trozo.length
                val n = t.campo(letra) ?: throw IllegalStateException("Unsupported field: $letra")
                append(
                    when {
                        (letra == 'M' || letra == 'L') && cuantas >= 4 -> MESES[n - 1]
                        (letra == 'M' || letra == 'L') && cuantas == 3 -> MESES_CORTOS[n - 1]
                        letra == 'E' && cuantas >= 4 -> DIAS[n - 1]
                        letra == 'E' -> DIAS_CORTOS[n - 1]
                        else -> n.toString().padStart(cuantas, '0')
                    },
                )
            }
        }
    }

    companion object {
        fun ofPattern(patron: String, @Suppress("UNUSED_PARAMETER") donde: Locale? = null): DateTimeFormatter {
            val trozos = mutableListOf<Pair<String, Boolean>>()
            var i = 0
            while (i < patron.length) {
                val c = patron[i]
                if (c == '\'') {
                    val fin = patron.indexOf('\'', i + 1)
                    require(fin > i) { "Pattern ends with an incomplete string literal: $patron" }
                    trozos += (if (fin == i + 1) "'" else patron.substring(i + 1, fin)) to false
                    i = fin + 1
                } else if (c.isLetter()) {
                    var fin = i; while (fin < patron.length && patron[fin] == c) fin++
                    trozos += patron.substring(i, fin) to true; i = fin
                } else { trozos += c.toString() to false; i++ }
            }
            return DateTimeFormatter(trozos, null)
        }
    }
}
