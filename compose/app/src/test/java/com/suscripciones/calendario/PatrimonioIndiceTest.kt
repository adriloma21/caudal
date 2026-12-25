package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

/** Lo tuyo frente al índice mundial, con números hechos a mano. El índice valía 100 hace un año, 125 hace medio y vale 150. */
class PatrimonioIndiceTest {
    private val hoy = LocalDate.of(2026, 12, 24)
    private var cuenta = 0
    private fun n(t: String) = BigDecimal(t)
    private fun op(hace: Long, cantidad: String, precio: String, comision: Long = 0, tipo: Movimiento = Movimiento.COMPRA, id: String = "o${cuenta++}") =
        Operacion(id, hoy.minusDays(hace), tipo, n(cantidad), n(precio), comision)
    private fun activo(vararg ops: Operacion, id: String = "a") = Activo(id, "Inversión $id", Clase.FONDO, Fuente.YAHOO, id, operaciones = ops.toList())
    private fun cotiza(precio: String, divisa: String = "EUR") = Cotizacion(n(precio), divisa, hoy.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
    private val serie = Serie("EUR", listOf(Punto(hoy.minusDays(370), n("100")), Punto(hoy.minusDays(180), n("125")), Punto(hoy.minusDays(1), n("149"))))
    private fun mercado(vararg precios: Pair<String, String>, indice: Serie? = serie) = Mercado(
        0, precios.associate { Clave(Fuente.YAHOO, it.first) to cotiza(it.second) } + (INDICE to cotiza("150")),
        indice?.let { mapOf(INDICE to it) } ?: emptyMap(),
    )
    private fun frente(m: Mercado, vararg activos: Activo): FrenteAlIndice = frenteAlIndice(resumenDe(Patrimonio(activos.toList()), m, null, hoy), m, hoy)

    @Test fun elMismoDineroLosMismosDias() {
        // 1000 € a 100 son 10 del índice, y 500 € a 125 son 4: hoy 14 valen 2100 €
        val c = frente(mercado("a" to "20"), activo(op(365, "100", "9.95", 500), op(180, "40", "12.50"))).comparacion!!
        assertEquals(150_000, c.metido); assertEquals(0, c.sacado); assertEquals(280_000, c.valor); assertEquals(210_000, c.indice)
        assertEquals(70_000, c.diferencia); assertEquals(hoy.minusDays(365), c.desde); assertFalse(c.regalos)
        assertEquals(130.0 / 150, c.rentabilidadTuya, 1e-9); assertEquals(60.0 / 150, c.rentabilidadIndice, 1e-9)
    }

    @Test fun alVenderSeSacaLoMismoDelIndice() {
        // 10 del índice; se sacan 250 € netos a 125, que son 2: quedan 8, 1200 €
        val c = frente(mercado("a" to "12"), activo(op(365, "100", "10"), op(180, "20", "12.60", 200, Movimiento.VENTA))).comparacion!!
        assertEquals(100_000, c.metido); assertEquals(25_000, c.sacado); assertEquals(96_000, c.valor); assertEquals(120_000, c.indice)
        assertEquals(21.0 / 100, c.rentabilidadTuya, 1e-9); assertEquals(45.0 / 100, c.rentabilidadIndice, 1e-9)
    }

    @Test fun siSeHaSacadoMasDeLoQueDariaElIndiceQuedaEnNegativo() {
        // 1 del índice; se sacan 500 € a 125, que son 4
        val c = frente(mercado("a" to "100"), activo(op(365, "10", "10"), op(180, "5", "100", tipo = Movimiento.VENTA))).comparacion!!
        assertEquals(-45_000, c.indice)
    }

    @Test fun losDividendosCobradosSumanEnLoTuyo() {
        val a = activo(op(365, "100", "10")).copy(dividendos = listOf(Dividendo("d", hoy.minusDays(30), 2_500, 500)))
        val c = frente(mercado("a" to "12"), a).comparacion!!
        assertEquals(2_500, c.dividendos); assertEquals(122_500, c.tuyo); assertEquals(150_000, c.indice)
    }

    @Test fun unRegaloCuentaEnLosDosLadosPorLoQueValiaEseDia() {
        val c = frente(mercado("a" to "10"), activo(op(180, "25", "10", tipo = Movimiento.REGALO))).comparacion!!
        assertTrue(c.regalos); assertEquals(25_000, c.metido); assertEquals(30_000, c.indice); assertEquals(25_000, c.valor)
    }

    @Test fun unTraspasoEntreDosFondosDeLaAppNoEsDineroNuevo() {
        val viejo = activo(op(365, "100", "10"), op(180, "100", "12", tipo = Movimiento.SALIDA, id = "t"), id = "viejo")
        val nuevo = activo(op(180, "60", "20", tipo = Movimiento.ENTRADA, id = "t").copy(origen = listOf(Origen(hoy.minusDays(365), n("100"), n("1000")))), id = "nuevo")
        val c = frente(mercado("viejo" to "13", "nuevo" to "22"), viejo, nuevo).comparacion!!
        assertEquals(100_000, c.metido); assertEquals(0, c.sacado); assertEquals(132_000, c.valor); assertEquals(150_000, c.indice)
    }

    @Test fun loQueLlegoDeUnFondoQueNoEstaCuentaDesdeQueSeCompro() {
        val a = activo(op(10, "60", "20", tipo = Movimiento.ENTRADA).copy(origen = listOf(Origen(hoy.minusDays(365), n("50"), n("500")), Origen(hoy.minusDays(180), n("50"), n("500")))))
        val c = frente(mercado("a" to "22"), a).comparacion!!
        // 5 del índice y 4
        assertEquals(100_000, c.metido); assertEquals(135_000, c.indice); assertEquals(hoy.minusDays(365), c.desde)
    }

    @Test fun siElFondoDeDestinoNoEntraLaSalidaEsUnaVenta() {
        val viejo = activo(op(365, "100", "10"), op(180, "50", "12.50", tipo = Movimiento.SALIDA, id = "t"), id = "viejo")
        val sinPrecio = activo(op(180, "30", "20", tipo = Movimiento.ENTRADA, id = "t").copy(origen = listOf(Origen(hoy.minusDays(365), n("50"), n("500")))), id = "nuevo")
        val f = frente(mercado("viejo" to "13"), viejo, sinPrecio)
        assertEquals(1, f.sinPrecio); assertEquals(62_500, f.comparacion!!.sacado); assertEquals(65_000, f.comparacion!!.valor); assertEquals(75_000, f.comparacion!!.indice)
    }

    @Test fun lasCompradasAntesDeQueHayaPreciosDelIndiceNoEntran() {
        val f = frente(mercado("a" to "20", "b" to "20"), activo(op(500, "10", "10")), activo(op(365, "100", "10"), id = "b"))
        assertEquals(1, f.antiguas); assertEquals(100_000, f.comparacion!!.metido); assertEquals(200_000, f.comparacion!!.valor); assertEquals(hoy.minusDays(370), f.preciosDesde)
    }

    @Test fun lasQueYaSeVendieronEnterasTambienCuentan() {
        val c = frente(mercado(), activo(op(365, "10", "100"), op(180, "10", "130", tipo = Movimiento.VENTA))).comparacion!!
        assertEquals(0, c.valor); assertEquals(100_000, c.metido); assertEquals(130_000, c.sacado)
        // 10 menos 10,4 del índice
        assertEquals(-6_000, c.indice)
    }

    @Test fun sinPreciosDelIndiceNoHayComparacion() {
        val a = activo(op(365, "10", "10"))
        frente(mercado("a" to "20", indice = null), a).let { assertNull(it.comparacion); assertNull(it.preciosDesde) }
        frente(mercado("a" to "20", indice = serie.copy(divisa = "USD")), a).let { assertNull(it.comparacion); assertNull(it.preciosDesde) }
    }

    @Test fun elIndiceSePideDesdeLaPrimeraCompra() {
        val llegada = op(10, "1", "1", tipo = Movimiento.ENTRADA).copy(origen = listOf(Origen(hoy.minusDays(900), n("1"), n("1"))))
        val p = Patrimonio(listOf(activo(op(365, "1", "1")), activo(llegada, id = "b").copy(fuente = Fuente.A_MANO)))
        val suyas = mapOf(Clave(Fuente.YAHOO, "a") to hoy.minusDays(365))
        assertEquals(suyas + (INDICE to hoy.minusDays(900)), conIndice(suyas, p))
        // si además se tiene ese mismo fondo, vale la fecha más antigua
        assertEquals(mapOf(INDICE to hoy.minusDays(1000)), conIndice(mapOf(INDICE to hoy.minusDays(1000)), p))
        assertEquals(emptyMap<Clave, LocalDate>(), conIndice(emptyMap(), Patrimonio()))
    }

    @Test fun siElIndiceGuardadoEmpiezaTardeSeVuelveAPedir() {
        // la serie empieza hace 370 días: vale para lo comprado hace un año, no para lo de hace dos
        assertFalse(faltaIndice(Patrimonio(listOf(activo(op(365, "1", "1")))), mercado()))
        assertTrue(faltaIndice(Patrimonio(listOf(activo(op(730, "1", "1")))), mercado()))
        assertTrue(faltaIndice(Patrimonio(listOf(activo(op(10, "1", "1")))), mercado(indice = null)))
    }
}
