package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.random.Random

/** Las inversiones y los precios de «Ver un ejemplo»: todo inventado, así no hace falta preguntar nada a nadie. */
private const val DIAS = 760

/** Un precio que va de `a` a `b` subiendo y bajando. La misma semilla da siempre lo mismo. */
private fun camino(a: Double, b: Double, vaiven: Double, semilla: Int): DoubleArray {
    val azar = Random(semilla); val w = DoubleArray(DIAS + 1)
    for (i in 1..DIAS) w[i] = w[i - 1] + sqrt(-2 * ln(1 - azar.nextDouble())) * cos(2 * PI * azar.nextDouble()) * vaiven
    return DoubleArray(DIAS + 1) { i -> val t = i.toDouble() / DIAS; exp(ln(a) + (ln(b) - ln(a)) * t + w[i] - w[DIAS] * t) }
}
private fun d(x: Double) = BigDecimal(x.toString()).setScale(2, RoundingMode.HALF_UP)

private val FONDO = Clave(Fuente.YAHOO, "EJEMPLO.FONDO")
private val ETF = Clave(Fuente.YAHOO, "EJEMPLO.ETF")
private val DIVIDENDO = Clave(Fuente.YAHOO, "EJEMPLO.DIV")
private val BITCOIN = Clave(Fuente.COINGECKO, "bitcoin")
private val ETHEREUM = Clave(Fuente.COINGECKO, "ethereum")
private val CAMINOS by lazy {
    linkedMapOf(
        FONDO to camino(10.1, 14.4, .0075, 7), ETF to camino(88.0, 124.0, .008, 11), DIVIDENDO to camino(52.0, 61.5, .006, 5),
        BITCOIN to camino(52000.0, 74500.0, .024, 3), ETHEREUM to camino(2300.0, 2860.0, .03, 9), INDICE to camino(84.0, 112.0, .0075, 21),
    )
}

fun mercadoParaVer(hoy: LocalDate): Mercado {
    val ahora = System.currentTimeMillis()
    val series = CAMINOS.mapValues { (_, v) -> Serie("EUR", v.mapIndexed { i, x -> Punto(hoy.minusDays((DIAS - i).toLong()), d(x)) }) }
    val cotizaciones = CAMINOS.mapValues { (_, v) -> Cotizacion(d(v[DIAS]), "EUR", ahora, d(v[DIAS - 1])) }
    return Mercado(ahora, cotizaciones, series)
}

fun patrimonioParaVer(hoy: LocalDate): Patrimonio {
    fun activo(id: String, nombre: String, clase: Clase, k: Clave, sigla: String?, compras: List<Pair<Int, String>>, lugar: Lugar? = null) =
        Activo(id, nombre, clase, k.fuente, k.codigo, null, sigla, compras.mapIndexed { i, (hace, n) -> Operacion("$id-$i", hoy.minusDays(hace.toLong()), Movimiento.COMPRA, BigDecimal(n), d(CAMINOS.getValue(k)[DIAS - hace]), if (clase == Clase.FONDO) 0 else 100, lugar = lugar) })
    val activos = listOf(
        activo("e1", "Fondo índice mundial", Clase.FONDO, FONDO, null, listOf(700 to "220", 520 to "90", 390 to "85", 250 to "70", 120 to "60", 30 to "11"))
            .copy(plan = Plan(15_000, minOf(hoy.dayOfMonth, 28), hoy.minusMonths(6)), objetivo = 40),
        activo("e2", "ETF mundial", Clase.ETF, ETF, null, listOf(600 to "20", 330 to "12", 90 to "6")).copy(objetivo = 25),
        activo("e3", "ETF de dividendo", Clase.ETF, DIVIDENDO, null, listOf(480 to "30", 210 to "20"))
            .copy(objetivo = 20, dividendos = listOf(Dividendo("d1", hoy.minusDays(200), 3_134, 735), Dividendo("d2", hoy.minusDays(110), 3_458, 811), Dividendo("d3", hoy.minusDays(20), 3_612, 847))),
        activo("e4", "Bitcoin", Clase.CRIPTO, BITCOIN, "BTC", listOf(560 to "0.018", 300 to "0.012", 75 to "0.009"), Lugar("wallet", "Mi monedero")).copy(objetivo = 10),
        activo("e5", "Ethereum", Clase.CRIPTO, ETHEREUM, "ETH", listOf(250 to "0.35", 100 to "0.22"), Lugar("exchange", "Mi exchange")).copy(objetivo = 5),
    )
    fun cuenta(id: String, nombre: String, saldo: Long, antes: List<Long>) = Cuenta(id, null, nombre, saldo, hoy.minusDays(1), antes = antes.mapIndexed { i, s -> Saldo(hoy.minusMonths((antes.size - i).toLong() * 2), s) })
    val cuentas = listOf(
        cuenta("b1", "Cuenta nómina", 245_030, listOf(120_000, 164_000, 138_000, 190_000, 172_000, 214_000, 180_000, 236_000, 205_000, 228_000, 199_000, 232_000)),
        cuenta("b2", "Cuenta de ahorro", 620_000, listOf(150_000, 185_000, 222_000, 260_000, 300_000, 338_000, 380_000, 424_000, 470_000, 515_000, 545_000, 590_000)).copy(tae = BigDecimal("2.02")),
    )
    // un préstamo que se va pagando, apuntado desde hace tanto como los bancos para que la gráfica siga entera
    val pagos = listOf(880_000L, 845_000, 810_000, 775_000, 740_000, 705_000, 670_000, 635_000, 600_000, 565_000, 530_000, 495_000)
    val prestamo = Deuda("p1", TipoDeuda.PRESTAMO, "Coche", 460_000, hoy.minusDays(1), pagos.mapIndexed { i, s -> Saldo(hoy.minusMonths((pagos.size - i).toLong() * 2), s) })
    return Patrimonio(activos, cuentas, Meta(4_000_000, hoy.plusYears(3), "Entrada del piso"), listOf(prestamo))
}
