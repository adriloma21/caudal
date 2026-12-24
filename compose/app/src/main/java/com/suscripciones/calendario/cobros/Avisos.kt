package com.suscripciones.calendario.cobros

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** `cobro`: avisa de un cobro normal, que se puede dar por pagado desde el propio aviso. */
data class Aviso(val id: Int, val cuando: LocalDateTime, val titulo: String, val texto: String, val sub: String, val dia: LocalDate, val cobro: Boolean)
val ANTELACION: List<Pair<Int?, String>> = listOf(null to "Sin aviso", 0 to "El mismo día", 1 to "1 día antes", 2 to "2 días antes", 3 to "3 días antes", 7 to "1 semana antes", 14 to "2 semanas antes", 30 to "1 mes antes")
val HORA: LocalTime = LocalTime.of(10, 0)
private const val DIAS = 400L
private const val MAXIMO = 200 // Android admite 500 alarmas por app
private fun faltan(n: Int) = when (n) { 0 -> "Hoy"; 1 -> "Mañana"; 7 -> "En una semana"; 14 -> "En dos semanas"; else -> "En $n días" }

/** Los cobros de los próximos meses o, si no hay ninguno, el siguiente aunque falten años. */
fun venideros(sub: Suscripcion, hoy: LocalDate): List<Cobro> =
    cobrosEntre(sub, hoy, hoy.plusDays(DIAS), hoy).filter { it.estado == Estado.PENDIENTE }.ifEmpty { listOfNotNull(proximoCobro(sub, hoy)) }

/** Siempre el mismo número para el mismo aviso, y el mismo que daba la app web: así se reconocen los que ya estaban programados. */
private fun numero(clave: String, usados: MutableSet<Int>): Int {
    var h = -2128831035
    clave.codePoints().forEach { h = (h xor it) * 16777619 }
    var id = (h ushr 2) + 1000
    while (!usados.add(id)) id++
    return id
}

/** Los próximos avisos, del más cercano al más lejano. */
fun planearAvisos(subs: List<Suscripcion>, hoy: LocalDate, ahora: LocalDateTime, hora: LocalTime = HORA): List<Aviso> {
    val usados = HashSet<Int>()
    return subs.flatMap { sub ->
        val antes = sub.aviso ?: return@flatMap emptyList()
        val t = sub.tramo; val fin = caducidad(sub); val pronto = faltan(antes); val prueba = enPrueba(sub, hoy)
        fun aviso(dia: LocalDate, titulo: String, texto: String, cobro: Boolean) = Aviso(0, dia.minusDays(antes.toLong()).atTime(hora), titulo, texto, sub.id, dia, cobro)
        venideros(sub, hoy).map { c ->
            if (prueba && c.dia == t.ancla) aviso(c.dia, "$pronto acaba la prueba de ${sub.nombre}", "Si no la cancelas, pagarás ${coste(t.copy(centimos = c.centimos))} ${textoFrecuencia(t.cada)}.", false)
            else aviso(c.dia, "$pronto se cobra ${sub.nombre}", if (c.centimos != t.centimos) dinero(c.centimos) else if (t.reparto != null) "${coste(t)}, ${textoReparto(t.reparto, t.divisa)}" else coste(t), true)
        } + listOfNotNull(fin?.takeIf { it >= hoy && sub.situacion == Situacion.ACTIVA }?.let { aviso(it, "$pronto caduca ${sub.nombre}", "Pagaste ${coste(t)} ${textoDuracion(t.cada)}.", false) })
    }.filter { it.cuando > ahora }.sortedBy { it.cuando }.take(MAXIMO).map { it.copy(id = numero("${it.sub}|${it.dia}|${it.cobro}", usados)) }
}

/** Los que tocaba dar después de `visto` y hasta `ahora`. Si el móvil estaba apagado llegan tarde: dicen los días que faltan de verdad, y los de cobros ya pasados no se dan. */
fun avisosPorDar(subs: List<Suscripcion>, visto: LocalDateTime, ahora: LocalDateTime, hora: LocalTime = HORA): List<Aviso> {
    val hoy = ahora.toLocalDate()
    return planearAvisos(subs, visto.toLocalDate(), visto, hora).filter { it.cuando <= ahora && it.dia >= hoy }.map { a ->
        fun pronto(desde: LocalDate) = faltan(ChronoUnit.DAYS.between(desde, a.dia).toInt())
        a.copy(titulo = pronto(hoy) + a.titulo.removePrefix(pronto(a.cuando.toLocalDate())))
    }
}

/** FALLIDO: un cobro de este mes que falló y sigue sin pagarse. */
enum class Pieza(val clave: String) { PENDIENTE("due"), PRUEBA("trial"), CADUCA("ends"), FALLIDO("failed") }
data class LineaWidget(val sub: String, val dia: LocalDate, val nombre: String, val centimos: Long, val pieza: Pieza)
/** Lo que enseña el widget. Lleva meses de sobra: él mismo va descartando los días que pasan sin que se abra la app. */
fun lineasWidget(subs: List<Suscripcion>, hoy: LocalDate): List<LineaWidget> = subs.flatMap { sub ->
    val fin = caducidad(sub); val prueba = if (enPrueba(sub, hoy)) sub.tramo.ancla else null
    fun linea(dia: LocalDate, centimos: Long, pieza: Pieza) = LineaWidget(sub.id, dia, sub.nombre, centimos, pieza)
    cobrosEntre(sub, hoy.withDayOfMonth(1), hoy.withDayOfMonth(hoy.lengthOfMonth()), hoy).filter { it.estado == Estado.FALLIDO }.map { linea(it.dia, it.centimos, Pieza.FALLIDO) } +
        venideros(sub, hoy).map { linea(it.dia, it.centimos, if (it.dia == prueba) Pieza.PRUEBA else Pieza.PENDIENTE) } +
        listOfNotNull(fin?.takeIf { it >= hoy && sub.situacion == Situacion.ACTIVA }?.let { linea(it, 0, Pieza.CADUCA) })
}.sortedBy { it.dia }.take(300)
