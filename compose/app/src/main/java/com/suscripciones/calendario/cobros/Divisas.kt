@file:UseSerializers(EnDia::class)

package com.suscripciones.calendario.cobros

import com.suscripciones.calendario.datos.EnDia
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate

/** Cuántas unidades de cada moneda vale un euro el día `dia`. `consultado`: cuándo se preguntó, en milisegundos. */
@Serializable
data class Cambios(@SerialName("day") val dia: LocalDate, @SerialName("at") val consultado: Long, @SerialName("per") val porEuro: Map<String, Double>)
private const val SEIS_HORAS = 6 * 3_600_000L
fun anticuado(c: Cambios?, ahora: Long) = c == null || ahora - c.consultado > SEIS_HORAS || c.consultado > ahora

private fun euros(centimos: Long, cambio: Double) = maxOf(1L, Math.round(centimos / cambio))
/** Lo que pagas tú, en euros. `divisa`: null si ya se escribió en euros. */
class EnEuros(val centimos: Long, val reparto: Reparto?, val divisa: Divisa?)
/** De lo escrito en otra moneda a lo que guarda la app: euros, y al lado el importe original. */
fun convertir(centimos: Long, reparto: Reparto?, codigo: String, cambio: Double, dia: LocalDate) =
    EnEuros(euros(centimos, cambio), reparto?.copy(total = euros(reparto.total, cambio)), Divisa(codigo, centimos, reparto?.total, cambio, dia))

/** Pone al día los euros de lo que falta por cobrar. Lo ya cobrado se queda con el cambio que tenía. */
fun ponerAlDia(subs: List<Suscripcion>, cambios: Cambios, hoy: LocalDate): List<Suscripcion> = subs.map { sub ->
    val t = sub.tramo; val d = t.divisa; val cambio = d?.let { cambios.porEuro[it.codigo] }
    val acabada = sub.situacion != Situacion.ACTIVA || (t.tipo == Tipo.UNICO && t.ancla < hoy)
    if (d == null || cambio == null || d.dia >= cambios.dia || acabada) return@map sub
    val c = convertir(d.centimos, t.reparto?.copy(total = d.total ?: d.centimos), d.codigo, cambio, cambios.dia)
    val nuevo = t.copy(centimos = c.centimos, reparto = c.reparto, divisa = c.divisa)
    val igual = nuevo.centimos == t.centimos && nuevo.reparto?.total == t.reparto?.total
    val cobrado = !igual && cobrosEntre(sub, t.desde, hoy.minusDays(1), hoy).isNotEmpty()
    sub.copy(tramos = if (cobrado) sub.tramos + nuevo.copy(desde = hoy) else sub.tramos.dropLast(1) + nuevo)
}
