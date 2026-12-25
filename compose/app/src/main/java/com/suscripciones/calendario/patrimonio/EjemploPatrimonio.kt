package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal
import java.time.LocalDate

/** Inversiones inventadas para la app de prueba, con productos que existen para que los precios lleguen de verdad. */
fun patrimonioDeEjemplo(hoy: LocalDate): Patrimonio {
    fun compra(id: String, hace: Long, cantidad: String, precio: String, comision: Long = 0) = Operacion(id, hoy.minusDays(hace), Movimiento.COMPRA, BigDecimal(cantidad), BigDecimal(precio), comision)
    val datos = Patrimonio(listOf(
        Activo("e1", "Fidelity MSCI World Index EUR P Acc", Clase.FONDO, Fuente.YAHOO, "0P0001CLDK.F", "IE00BYX5NX33", operaciones = listOf(compra("e1a", 700, "120.5", "10.20"), compra("e1b", 400, "85.25", "11.85"), compra("e1c", 120, "60", "13.40"))),
        Activo("e2", "iShares Core MSCI World UCITS ETF", Clase.ETF, Fuente.YAHOO, "IWDA.AS", "IE00B4L5Y983", "IWDA", listOf(compra("e2a", 500, "20", "102.40", 200), compra("e2b", 200, "8", "118.10", 200), Operacion("e2c", hoy.minusDays(30), Movimiento.VENTA, BigDecimal("5"), BigDecimal("129.50"), 200))),
        Activo("e3", "Bitcoin", Clase.CRIPTO, Fuente.COINGECKO, "bitcoin", sigla = "BTC", operaciones = listOf(compra("e3a", 300, "0.0125", "61200", 150).copy(lugar = Lugar("ledger")), compra("e3b", 60, "0.01", "47800", 150).copy(lugar = Lugar("bitvavo")), Operacion("e3c", hoy.minusDays(45), Movimiento.REGALO, BigDecimal("0.00104"), BigDecimal("48000"), lugar = Lugar("bitvavo")))),
        Activo("e4", "Ethereum", Clase.CRIPTO, Fuente.COINGECKO, "ethereum", sigla = "ETH", operaciones = listOf(compra("e4a", 250, "0.35", "1900", 99))),
        Activo("e6", "Vanguard FTSE All-World UCITS ETF", Clase.ETF, Fuente.YAHOO, "VWRL.AS", "IE00B3RBWM25", "VWRL", listOf(compra("e6a", 330, "14", "121.30", 200))),
        Activo("e7", "Solana", Clase.CRIPTO, Fuente.COINGECKO, "solana", sigla = "SOL", operaciones = listOf(compra("e7a", 150, "6", "95", 99))),
        Activo("e5", "Fondo del banco", Clase.FONDO, Fuente.A_MANO, operaciones = listOf(compra("e5a", 600, "300", "10")), aMano = PrecioAMano(hoy.minusDays(9), BigDecimal("10.85"))),
    ), listOf(Cuenta("b1", "bbva", "Nómina", 245_030, hoy.minusDays(2)), Cuenta("b2", "trade", null, 310_000, hoy)))
    // lo nuevo de la 4.0, para que las pantallas tengan qué enseñar
    fun con(id: String, cambio: (Activo) -> Activo): (List<Activo>) -> List<Activo> = { l -> l.map { if (it.id == id) cambio(it) else it } }
    val activos = listOf(
        con("e1") { it.copy(plan = Plan(15_000, hoy.dayOfMonth.coerceAtMost(28), hoy.minusMonths(6)), objetivo = 40) },
        con("e2") { it.copy(objetivo = 30) },
        con("e3") { it.copy(objetivo = 10, mudanzas = listOf(Mudanza("e3m", hoy.minusDays(20), BigDecimal("0.005"), Lugar("bitvavo"), Lugar("ledger"), BigDecimal("0.00005")))) },
        con("e6") { it.copy(objetivo = 20, dividendos = listOf(Dividendo("e6d1", hoy.minusDays(200), 1_134, 266), Dividendo("e6d2", hoy.minusDays(110), 1_258, 295), Dividendo("e6d3", hoy.minusDays(20), 1_312, 308))) },
    ).fold(datos.activos) { l, f -> f(l) }
    val saldos = fun(c: Cuenta, pasos: List<Long>) = c.copy(antes = pasos.mapIndexed { i, s -> Saldo(hoy.minusMonths((pasos.size - i).toLong()), s) })
    val cuentas = listOf(saldos(datos.cuentas[0], listOf(180_000, 205_000, 195_000, 230_000, 210_000, 260_000)), saldos(datos.cuentas[1], listOf(250_000, 262_000, 274_000, 286_000, 298_000)).copy(tae = BigDecimal("2.02")))
    return datos.copy(activos = activos, cuentas = cuentas, meta = Meta(3_000_000, hoy.plusYears(3), "Entrada del piso"))
}
