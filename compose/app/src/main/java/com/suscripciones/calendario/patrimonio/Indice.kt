package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * Lo tuyo frente al índice mundial (MSCI World), a través de un fondo cotizado que lo copia en euros y reinvierte los dividendos.
 * Cada vez que entró dinero en una inversión, habría entrado en el índice; cada vez que salió, habría salido de él.
 */

val INDICE = Clave(Fuente.YAHOO, "IWDA.AS")

/** El índice entre lo que se pregunta, desde la primera compra. */
fun conIndice(claves: Map<Clave, LocalDate>, p: Patrimonio): Map<Clave, LocalDate> {
    val primera = p.activos.flatMap { it.operaciones }.minOfOrNull { o -> o.origen.minOfOrNull { it.dia } ?: o.dia } ?: return claves
    return claves + (INDICE to minOf(primera, claves[INDICE] ?: primera))
}

/** Lo guardado del índice no llega hasta la primera compra: puede venir de tenerlo como una inversión más, comprado más tarde. */
fun faltaIndice(p: Patrimonio, mercado: Mercado): Boolean {
    val primero = mercado.series[INDICE]?.puntos?.firstOrNull()?.dia ?: return true
    return conIndice(emptyMap(), p)[INDICE]?.let { primero > it } == true
}

/** Los importes, en céntimos. */
data class Comparacion(
    /** El día del primer dinero. */
    val desde: LocalDate,
    val metido: Long, val sacado: Long,
    /** Lo que valen hoy las inversiones que entran, y lo cobrado en dividendos con ellas. */
    val valor: Long, val dividendos: Long,
    /** Lo que habría hoy en el índice. Negativo: se ha sacado más de lo que habría dado. */
    val indice: Long,
    val regalos: Boolean,
) {
    val tuyo get() = valor + dividendos
    val diferencia get() = tuyo - indice
    /** Sobre lo metido, en tanto por uno. */
    val rentabilidadTuya get() = (tuyo + sacado - metido).toDouble() / metido
    val rentabilidadIndice get() = (indice + sacado - metido).toDouble() / metido
}

/**
 * `comparacion` null: no hay con qué. Fuera quedan las inversiones de las que no se sabe lo que valen (`sinPrecio`) y las
 * compradas antes del primer precio del índice que hay (`antiguas`). `preciosDesde` null: no hay precios del índice.
 */
data class FrenteAlIndice(val comparacion: Comparacion?, val sinPrecio: Int, val antiguas: Int, val preciosDesde: LocalDate?)

private class Movido(val dia: LocalDate, val euros: BigDecimal)

/** El dinero que entró (en positivo) y salió de esas inversiones. De un traspaso entre dos de ellas no entra ni sale nada. */
private fun movidoDe(activos: List<Activo>): List<Movido> {
    fun conTipo(t: Movimiento) = activos.flatMap { a -> a.operaciones.filter { it.tipo == t }.map { it.id } }.toSet()
    val salen = conTipo(Movimiento.SALIDA); val entran = conTipo(Movimiento.ENTRADA)
    return activos.flatMap { a ->
        a.operaciones.flatMap { o ->
            val importe = o.cantidad * o.precio
            val sale = { listOf(Movido(o.dia, (importe - enEuros(o.comision)).negate())) }
            when (o.tipo) {
                Movimiento.COMPRA -> listOf(Movido(o.dia, importe + enEuros(o.comision)))
                Movimiento.REGALO -> listOf(Movido(o.dia, importe))
                Movimiento.VENTA -> sale()
                Movimiento.SALIDA -> if (o.id in entran) emptyList() else sale()
                // de un fondo que no está: se cuenta cuándo y por cuánto se compró allí
                Movimiento.ENTRADA -> if (o.id in salen) emptyList() else o.origen.map { Movido(it.dia, it.coste) }.ifEmpty { listOf(Movido(o.dia, importe)) }
            }
        }
    }
}

fun frenteAlIndice(r: Resumen, mercado: Mercado, hoy: LocalDate): FrenteAlIndice {
    val puntos = mercado.series[INDICE]?.takeIf { it.divisa == "EUR" }?.puntos.orEmpty().filter { it.precio.signum() > 0 }
    val cotizacion = mercado.cotizaciones[INDICE]?.takeIf { it.divisa == "EUR" && it.precio.signum() > 0 }
    if (puntos.isEmpty()) return FrenteAlIndice(null, r.sinPrecio.size, 0, null)
    val preciosDesde = puntos.first().dia
    val (entran, antiguas) = (r.abiertas + r.cerradas).filter { it.valor != null && it.primera != null }.partition { p -> p.primera?.let { it >= preciosDesde } == true }
    val movido = movidoDe(entran.map { it.activo })
    val metido = enCentimos(movido.filter { it.euros.signum() > 0 }.fold(BigDecimal.ZERO) { s, m -> s + m.euros })
    if (metido <= 0) return FrenteAlIndice(null, r.sinPrecio.size, antiguas.size, preciosDesde)

    val ahora = cotizacion?.precio ?: puntos.last().precio
    val diaDeAhora = cotizacion?.let { minOf(Instant.ofEpochMilli(it.momento).atZone(ZoneId.systemDefault()).toLocalDate(), hoy) } ?: puntos.last().dia
    // ese día, o el último anterior con precio
    fun precio(dia: LocalDate) = if (dia >= diaDeAhora) ahora else (puntos.lastOrNull { it.dia <= dia } ?: puntos.first()).precio
    val participaciones = movido.sumOf { it.euros.toDouble() / precio(it.dia).toDouble() }

    return FrenteAlIndice(
        Comparacion(
            desde = movido.minOf { it.dia },
            metido = metido,
            sacado = enCentimos(movido.filter { it.euros.signum() < 0 }.fold(BigDecimal.ZERO) { s, m -> s - m.euros }),
            valor = entran.sumOf { it.valor ?: 0L },
            dividendos = entran.sumOf { p -> p.activo.dividendos.sumOf { it.neto } },
            indice = enCentimos(BigDecimal.valueOf(participaciones * ahora.toDouble())),
            regalos = entran.any { p -> p.activo.operaciones.any { it.tipo == Movimiento.REGALO } },
        ),
        r.sinPrecio.size, antiguas.size, preciosDesde,
    )
}
