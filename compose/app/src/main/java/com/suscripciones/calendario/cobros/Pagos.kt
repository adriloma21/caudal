package com.suscripciones.calendario.cobros

import java.time.LocalDate

/*
 * Con qué tarjeta o cuenta se paga cada suscripción. Es solo un nombre: ni números ni saldos.
 */

/** Cuántos días, contando hoy, entran en lo que va a salir. */
const val DIAS_DE_SALIDA = 30L

/** `dia`: su próximo cobro, o null si no se sabe de ninguno. `centimos`: lo que sale por ella en estos días. */
data class LineaDePago(val sub: Suscripcion, val dia: LocalDate?, val centimos: Long)
/** `nombre` null: las que no dicen con qué se pagan. */
data class Salida(val nombre: String?, val total: Long, val lineas: List<LineaDePago>)

/** Las que aún pueden cobrar: son las que habría que cambiar si cambia la tarjeta. */
private fun vivas(subs: List<Suscripcion>, hoy: LocalDate) =
    subs.filter { it.situacion == Situacion.PAUSADA || (it.situacion == Situacion.ACTIVA && (it.tipo != Tipo.UNICO || proximoCobro(it, hoy) != null)) }

/** «Visa» y «visa » son la misma. */
private fun igual(nombre: String) = nombre.trim().lowercase()
/** Cómo se enseña: como más veces se haya escrito. */
private fun escrito(subs: List<Suscripcion>) = subs.mapNotNull { it.pago?.trim() }.groupingBy { it }.eachCount().maxBy { it.value }.key
private fun porPago(subs: List<Suscripcion>) = subs.groupBy { s -> s.pago?.let(::igual)?.ifEmpty { null } }

/** Los nombres que ya se usan, para volver a elegirlos sin escribirlos. */
fun formasDePago(subs: List<Suscripcion>, hoy: LocalDate): List<String> =
    porPago(vivas(subs, hoy)).filterKeys { it != null }.values.map(::escrito).sortedWith(alfabeto)

/** Lo que va con cada una y lo que saldrá en los próximos días; las que más sacan, primero, y lo que no dice con qué, al final. */
fun salidas(subs: List<Suscripcion>, hoy: LocalDate): List<Salida> = porPago(vivas(subs, hoy)).map { (clave, suyas) ->
    val lineas = suyas.map { s ->
        val sale = cobrosEntre(s, hoy, hoy.plusDays(DIAS_DE_SALIDA - 1), hoy).filter { it.estado == Estado.PENDIENTE }.sumOf(::saleDeTuCuenta)
        LineaDePago(s, proximoCobro(s, hoy)?.dia, sale)
    }.sortedWith(compareBy<LineaDePago> { it.dia ?: LocalDate.MAX }.thenComparing({ it.sub.nombre }, alfabeto))
    Salida(clave?.let { escrito(suyas) }, lineas.sumOf { it.centimos }, lineas)
}.sortedWith(compareBy<Salida> { it.nombre == null }.thenByDescending { it.total }.thenComparing({ it.nombre.orEmpty() }, alfabeto))
