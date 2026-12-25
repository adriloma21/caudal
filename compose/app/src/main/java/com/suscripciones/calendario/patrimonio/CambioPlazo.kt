package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.cobros.Cambios
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Cuánto han cambiado las inversiones en el plazo de la gráfica, en céntimos y en tanto por uno.
 * `movido`: en ese plazo se ha metido o sacado dinero. `entero`: el plazo llega hasta la primera operación.
 */
data class CambioPlazo(val centimos: Long, val parte: Double?, val movido: Boolean, val entero: Boolean)

/** Lo que una operación mete (en positivo) o saca (en negativo), en euros. Un traspaso mueve lo que valía; un regalo no se paga. */
private fun metido(o: Operacion): BigDecimal = when (o.tipo) {
    Movimiento.COMPRA -> o.cantidad * o.precio + enEuros(o.comision)
    Movimiento.VENTA -> (o.cantidad * o.precio - enEuros(o.comision)).negate()
    Movimiento.ENTRADA -> o.cantidad * o.precio
    Movimiento.SALIDA -> (o.cantidad * o.precio).negate()
    Movimiento.REGALO -> BigDecimal.ZERO
}

/**
 * Lo que vale al final menos lo que valía al empezar, descontando el dinero que se ha metido o sacado entre medias:
 * meterlo no es ganar y sacarlo no es perder. Los dividendos cobrados sí son ganancia. `dias`: los de la gráfica de ese plazo.
 */
fun cambioEnPlazo(p: Patrimonio, mercado: Mercado, cambios: Cambios?, hoy: LocalDate, plazo: Plazo, dias: List<Dia>): CambioPlazo? {
    if (dias.size < 2) return null
    // las mismas que dibuja la gráfica: las que no tienen precio no cuentan
    val activos = p.activos.filter { posicionDe(it, mercado, cambios, hoy).valor != null }
    val primera = activos.flatMap { it.operaciones }.filter { it.cantidad.signum() > 0 }.minOfOrNull { it.dia } ?: return null
    val desde = plazo.meses?.let { hoy.minusMonths(it) }
    // si el plazo empieza antes que las inversiones, al empezar no había nada
    val entero = desde == null || desde < primera
    val inicio = if (entero) 0L else dias.first().valor
    fun dentro(dia: LocalDate) = entero || dia > dias.first().dia
    // se junta lo de cada día: las dos partes de un traspaso, o vender y comprar a la vez, se compensan
    val porDia = activos.flatMap { it.operaciones }.filter { it.cantidad.signum() > 0 && dentro(it.dia) }.groupBy { it.dia }
        .mapValues { (_, ops) -> enCentimos(ops.fold(BigDecimal.ZERO) { s, o -> s + metido(o) }) }.filterValues { it != 0L }
    val dividendos = activos.sumOf { a -> a.dividendos.filter { dentro(it.dia) }.sumOf { it.neto } }
    val cambio = dias.last().valor - inicio - porDia.values.sum() + dividendos
    // el tanto va sobre lo que había más lo que se ha metido; lo metido a mitad de plazo cuenta solo por el tiempo que ha estado
    val total = ChronoUnit.DAYS.between(dias.first().dia, hoy) + 1.0
    val base = inicio + porDia.entries.filter { it.value > 0 }.sumOf { (dia, euros) -> if (entero) euros.toDouble() else euros * (ChronoUnit.DAYS.between(dia, hoy) + 1) / total }
    return CambioPlazo(cambio, if (base > 0) cambio / base else null, porDia.isNotEmpty(), entero)
}
