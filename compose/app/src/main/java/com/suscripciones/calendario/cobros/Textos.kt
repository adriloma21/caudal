package com.suscripciones.calendario.cobros

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.time.temporal.TemporalAdjusters
import java.util.Locale

val ES: Locale = Locale.forLanguageTag("es-ES")

/** "12,99 €". Como en España, el punto de los miles sale a partir de cinco cifras. */
fun dinero(centimos: Long): String = "${cifra(centimos)}\u00a0€"
private fun miles(enteros: String) = if (enteros.length < 5) enteros else enteros.reversed().chunked(3).joinToString(".").reversed()
/** "+15 %", "-10 %", "0 %" */
fun porcentaje(parte: Double): String {
    val n = BigDecimal(parte).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toBigInteger()
    return "${when (n.signum()) { 1 -> "+"; -1 -> "-"; else -> "" }}${miles(n.abs().toString())}\u00a0%"
}
private fun cifra(centimos: Long): String {
    return "${miles((centimos / 100).toString())},${(centimos % 100).toString().padStart(2, '0')}"
}

private fun formato(patron: String) = DateTimeFormatter.ofPattern(patron, ES)
private val MES = formato("LLLL"); private val DIA_MES = formato("d 'de' MMMM"); private val CORTO = formato("d MMM")
private val COMPLETA = formato("d 'de' MMMM 'de' yyyy"); private val CUANDO = formato("d 'de' MMMM 'a las' HH:mm")
private val RELOJ = formato("HH:mm")
private val FILA = formato("EEE, d MMM"); private val LARGO = formato("EEEE, d 'de' MMMM")

fun nombreMes(mes: TemporalAccessor): String = MES.format(mes)
fun diaYMes(dia: LocalDate): String = DIA_MES.format(dia)
fun diaCorto(dia: LocalDate): String = CORTO.format(dia)
fun diaFila(dia: LocalDate): String = FILA.format(dia)
fun diaLargo(dia: LocalDate): String = LARGO.format(dia)
fun fechaCompleta(dia: LocalDate): String = COMPLETA.format(dia)
/** "24 de diciembre a las 10:05", en la hora de aquí. */
fun cuando(momento: String): String = runCatching { CUANDO.format(Instant.parse(momento).atZone(ZoneId.systemDefault())) }.getOrDefault(momento)
/** Lo mismo, para donde hay poco sitio. */
fun cuandoCorto(momento: String, hoy: LocalDate): String = runCatching {
    val m = Instant.parse(momento).atZone(ZoneId.systemDefault()); val dia = m.toLocalDate()
    when (dia) { hoy -> "Hoy, ${RELOJ.format(m)}"; hoy.minusDays(1) -> "Ayer, ${RELOJ.format(m)}"; else -> diaCorto(dia) + if (dia.year == hoy.year) "" else " ${dia.year}" }
}.getOrDefault(momento)

/** Las semanas, de lunes a domingo, que enseña la hoja de un mes. */
fun semanasDe(mes: YearMonth): List<List<LocalDate>> =
    generateSequence(mes.atDay(1).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))) { it.plusWeeks(1) }
        .takeWhile { it <= mes.atEndOfMonth() }.map { lunes -> List(7) { lunes.plusDays(it.toLong()) } }.toList()

/** Las monedas que se pueden elegir, además del euro: nombre y símbolo. */
val MONEDAS: Map<String, Pair<String, String>> = mapOf(
    "USD" to ("Dólares" to "$"), "GBP" to ("Libras" to "£"), "CHF" to ("Francos suizos" to "CHF"), "CAD" to ("Dólares canadienses" to "CA$"), "AUD" to ("Dólares australianos" to "AU$"), "MXN" to ("Pesos mexicanos" to "MX$"),
    "BRL" to ("Reales brasileños" to "R$"), "PLN" to ("Eslotis" to "zł"), "SEK" to ("Coronas suecas" to "SEK"), "NOK" to ("Coronas noruegas" to "NOK"), "DKK" to ("Coronas danesas" to "DKK"), "TRY" to ("Liras turcas" to "₺"),
)
fun enDivisa(centimos: Long, codigo: String) = "${cifra(centimos)}\u00a0${MONEDAS[codigo]?.second ?: codigo}"
/** El precio como lo dice el recibo. */
fun precio(tramo: Tramo) = tramo.divisa?.let { enDivisa(it.centimos, it.codigo) } ?: dinero(tramo.centimos)
/** Y con los euros al lado, si no es en euros. */
fun coste(tramo: Tramo) = if (tramo.divisa != null) "${precio(tramo)} (unos ${dinero(tramo.centimos)})" else dinero(tramo.centimos)
fun textoReparto(reparto: Reparto, divisa: Divisa? = null) =
    "tu parte de ${if (divisa != null) enDivisa(divisa.total ?: divisa.centimos, divisa.codigo) else dinero(reparto.total)}${reparto.personas?.let { ", entre $it" } ?: ""}"

/** "mes", "3 años" */
fun textoPeriodo(cada: Periodo): String = cada.habitual?.nombre ?: if (cada.numero == 1) when (cada.unidad) { Unidad.SEMANAS -> "semana"; Unidad.MESES -> "mes"; Unidad.ANOS -> "año" } else "${cada.numero} ${cada.unidad.plural}"
/** "al mes", "a la semana", "cada 3 años" */
fun textoFrecuencia(cada: Periodo) = when (cada.habitual) { Habitual.SEMANA -> "a la semana"; null -> "cada ${textoPeriodo(cada)}"; else -> "al ${textoPeriodo(cada)}" }
/** "por 1 año", "por 3 años": lo que dura un pago único */
fun textoDuracion(cada: Periodo) = "por ${if (cada.habitual != null) "1 " else ""}${textoPeriodo(cada)}"

private val MILES = Regex("""\d{1,3}(\.\d{3})+(,\d{1,2})?"""); private val IMPORTE = Regex("""\d{1,6}([.,]\d{1,2})?"""); private val SOBRA = Regex("[\\s\u00a0\u202f€]")
/** "12,99", "12.99", "1.234,50" o "12 €" en céntimos; null si no es un importe válido. */
fun leerImporte(texto: String): Long? {
    var t = texto.replace(SOBRA, "")
    if (MILES.matches(t)) t = t.replace(".", "")
    if (!IMPORTE.matches(t)) return null
    return Math.round(t.replace(',', '.').toDouble() * 100).takeIf { it > 0 }
}

/* Un cobro en el calendario y en la lista de cada mes, igual en el móvil y en la web. */
fun tituloDe(mes: YearMonth, hoy: LocalDate) = nombreMes(mes).replaceFirstChar(Char::uppercase) + if (mes.year == hoy.year) "" else " ${mes.year}"
fun importeDe(c: Cobro, hoy: LocalDate) = if (c.estado != Estado.CADUCA) dinero(c.centimos) else if (c.dia > hoy) "Caduca" else if (c.dia == hoy) "Caduca hoy" else "Caducó"
fun cuandoEs(c: Cobro, hoy: LocalDate) = when (c.dia) { hoy -> "Hoy"; hoy.plusDays(1) -> "Mañana"; else -> diaFila(c.dia).replaceFirstChar(Char::uppercase) } + if (c.estado == Estado.FALLIDO) ", falló" else ""
/** Un día, para quien lo oye. */
fun dichoDe(dia: LocalDate, cobros: List<Cobro>, hoy: LocalDate) = (listOf((if (dia == hoy) "Hoy, " else "") + diaLargo(dia)) +
    cobros.map { "${it.sub.nombre} " + if (it.estado == Estado.CADUCA) "caduca" else "${dinero(it.centimos)}, ${it.estado.name.lowercase()}" }).joinToString(". ")
