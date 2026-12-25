package com.suscripciones.calendario.patrimonio

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.pow

/*
 * Cuánto se podría llegar a tener, con interés compuesto. Es un supuesto, no una previsión:
 * a lo invertido y a lo que se aporte se le aplica la rentabilidad que ponga la persona, todos los años la misma.
 * Lo de los bancos no se invierte: solo crece con su interés, si lo tiene. No se cuentan impuestos ni la subida de los precios.
 */

/** De dónde sale lo que se propone aportar cada mes. */
enum class DeDonde { PLAN, MEDIA, NADA }
/** `alMes`: en céntimos. `meses`: de cuántos es la media. */
data class Aporte(val alMes: Long, val de: DeDonde, val meses: Int = 0)

/** Con menos días, una sola compra lo cambiaría todo. */
private const val DIAS_MINIMOS = 60L
private const val DIAS_DEL_MES = 365.25 / 12

/** La suma de las aportaciones de cada mes apuntadas o, si no hay, lo que se ha invertido de media en el último año. */
fun aporteDe(p: Patrimonio, hoy: LocalDate): Aporte {
    val planes = p.activos.sumOf { it.plan?.euros ?: 0L }
    if (planes > 0) return Aporte(planes, DeDonde.PLAN)
    val nada = Aporte(0, DeDonde.NADA)
    val operaciones = p.activos.flatMap { it.operaciones }
    val primero = operaciones.minOfOrNull { it.dia } ?: return nada
    val desde = maxOf(primero, hoy.minusMonths(12)); val dias = ChronoUnit.DAYS.between(desde, hoy)
    if (dias < DIAS_MINIMOS) return nada
    // lo del primer día es de donde se partía
    val metido = operaciones.filter { it.dia > desde }.sumOf { o ->
        val bruto = enCentimos(o.cantidad * o.precio)
        when (o.tipo) { Movimiento.COMPRA -> bruto + o.comision; Movimiento.VENTA -> -(bruto - o.comision); else -> 0L }
    }
    if (metido <= 0) return nada
    val meses = dias / DIAS_DEL_MES
    return Aporte(Math.round(metido / meses), DeDonde.MEDIA, Math.round(meses).toInt())
}

/** `total`: lo que habría pasados esos años; `puesto`: lo de hoy más lo aportado hasta entonces. En céntimos. */
data class Futuro(val anos: Int, val total: Long, val puesto: Long) { val crecido get() = total - puesto }

/** Del año 0, hoy, al año `anos`. `invertido`: lo que valen hoy las inversiones. `alAno`: en tanto por ciento. */
fun proyectar(invertido: Long, cuentas: List<Cuenta>, alMes: Long, alAno: Double, anos: Int): List<Futuro> {
    val alAnio = 1 + alAno / 100
    // lo que crece en un mes para que doce den justo lo del año
    val mensual = alAnio.pow(1.0 / 12) - 1
    val enBancos = cuentas.sumOf { it.saldo }
    return (0..anos).map { ano ->
        val meses = 12 * ano
        val aportado = if (mensual == 0.0) alMes.toDouble() * meses else alMes * (alAnio.pow(ano) - 1) / mensual
        val bancos = cuentas.sumOf { it.saldo * (1 + (it.tae?.toDouble() ?: 0.0) / 100).pow(ano) }
        Futuro(ano, Math.round(invertido * alAnio.pow(ano) + aportado + bancos), invertido + enBancos + alMes * meses)
    }
}

/** La más alta que se deja suponer: más allá ya no es un supuesto, es soñar. */
const val RENTABILIDAD_MAXIMA = 20
private val PORCIENTO = Regex("""\d{1,2}([.,]\d{1,2})?""")

/** «4,5» o «4,5 %», de 0 a 20; null si no vale. */
fun leerRentabilidad(texto: String): Double? =
    texto.replace("%", "").trim().takeIf { PORCIENTO.matches(it) }?.replace(',', '.')?.toDouble()?.takeIf { it <= RENTABILIDAD_MAXIMA }
