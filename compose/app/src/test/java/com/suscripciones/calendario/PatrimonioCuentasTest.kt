package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Cambios
import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

/** Las cuentas del patrimonio, con números hechos a mano. */
class PatrimonioCuentasTest {
    private val hoy = LocalDate.of(2026, 12, 24)
    private val cambios = Cambios(hoy, 0, mapOf("USD" to 1.10, "GBP" to 0.86))
    private var cuenta = 0
    private fun n(t: String) = BigDecimal(t)
    private fun compra(hace: Long, cantidad: String, precio: String, comision: Long = 0) = Operacion("o${cuenta++}", hoy.minusDays(hace), Movimiento.COMPRA, n(cantidad), n(precio), comision)
    private fun venta(hace: Long, cantidad: String, precio: String, comision: Long = 0) = compra(hace, cantidad, precio, comision).copy(tipo = Movimiento.VENTA)
    private fun activo(vararg ops: Operacion, id: String = "a", clase: Clase = Clase.ETF, aMano: PrecioAMano? = null) = Activo(id, "Inversión $id", clase, Fuente.YAHOO, id, operaciones = ops.toList(), aMano = aMano)
    private fun momento(hace: Long) = hoy.minusDays(hace).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun cotiza(precio: String, divisa: String = "EUR", anterior: String? = null, hace: Long = 0) = Cotizacion(n(precio), divisa, momento(hace), anterior?.let(::n))
    private fun mercado(vararg c: Pair<String, Cotizacion>, series: Map<String, Serie> = emptyMap()) =
        Mercado(0, c.associate { Clave(Fuente.YAHOO, it.first) to it.second }, series.mapKeys { Clave(Fuente.YAHOO, it.key) })
    private fun serie(vararg p: Pair<Long, String>, divisa: String = "EUR") = Serie(divisa, p.map { Punto(hoy.minusDays(it.first), n(it.second)) })
    private fun igual(esperado: String, real: BigDecimal?) = assertTrue("esperaba $esperado y es $real", real != null && n(esperado).compareTo(real) == 0)
    private fun posicion(a: Activo, m: Mercado = Mercado(), c: Cambios? = cambios) = posicionDe(a, m, c, hoy)

    @Test fun compraUnica() {
        val p = posicion(activo(compra(30, "10", "100", 500)), mercado("a" to cotiza("110", anterior = "108")))
        igual("10", p.cantidad); igual("100.5", p.medio)
        assertEquals(100_500, p.puesto); assertEquals(110_000L, p.valor); assertEquals(9_500L, p.ganancia); assertEquals(95.0 / 1005, p.rentabilidad!!, 1e-12)
        assertEquals(2_000L, p.hoy); assertEquals(0, p.realizado); assertEquals(500, p.comisiones); assertEquals(hoy.minusDays(30), p.primera)
        assertNull(p.alAno); assertFalse(p.cerrada); assertEquals(hoy, p.precio!!.dia); assertFalse(p.precio!!.aMano)
    }

    @Test fun ventaParcialPorOrdenDeCompra() {
        // apuntadas al revés: se ordenan por día. Se venden las 10 de 101 € y 5 de 120 €
        val a = activo(venta(5, "15", "130", 300), compra(10, "10", "120"), compra(20, "10", "100", 1_000))
        val p = posicion(a, mercado("a" to cotiza("125")))
        igual("5", p.cantidad); igual("120", p.medio); assertEquals(60_000, p.puesto); assertEquals(2_500L, p.ganancia)
        assertEquals(33_700, p.realizado); assertEquals(1_300, p.comisiones)
        val v = ventasDe(Patrimonio(listOf(a)), 2026).single()
        assertEquals(194_700, v.cobrado); assertEquals(161_000, v.coste); assertEquals(33_700, v.ganancia); igual("15", v.cantidad)
        assertTrue(ventasDe(Patrimonio(listOf(a)), 2025).isEmpty())
    }

    @Test fun laComisionSeReparteEntreLasUnidadesDelLote() {
        val p = posicion(activo(compra(9, "4", "10", 200), venta(3, "1", "12", 50)))
        assertEquals(3_150, p.puesto); igual("10.5", p.medio); assertEquals(100, p.realizado)
        // un tercio de 1 céntimo no se pierde: al vender el lote entero cuadra
        val q = posicion(activo(compra(9, "3", "1", 1), venta(3, "1", "1"), venta(2, "2", "1")))
        assertEquals(-1, q.realizado); assertEquals(0, q.puesto)
    }

    @Test fun ventaTotal() {
        val p = posicion(activo(compra(20, "2.50", "10"), venta(1, "2.5", "12")), mercado("a" to cotiza("15", anterior = "14")))
        assertTrue(p.cerrada); assertNull(p.medio); assertEquals(0, p.puesto); assertEquals(0L, p.valor); assertEquals(500, p.realizado); assertNull(p.rentabilidad); assertNull(p.hoy)
    }

    @Test fun elMismoDiaPrimeroSeCompra() {
        val p = posicion(activo(venta(3, "2", "11"), compra(3, "2", "10")))
        assertTrue(p.cerrada); assertEquals(200, p.realizado)
    }

    @Test fun otrasMonedas() {
        val a = activo(compra(30, "10", "90"))
        val usd = posicion(a, mercado("a" to cotiza("110", "USD", anterior = "99")))
        assertEquals(100_000L, usd.valor); assertEquals(10_000L, usd.hoy)
        for (peniques in listOf("GBp", "GBX")) assertEquals(100_000L, posicion(a, mercado("a" to cotiza("8600", peniques))).valor)
        assertEquals(1_000_000L, posicion(a, mercado("a" to cotiza("860", "GBP"))).valor)
        assertNull(posicion(a, mercado("a" to cotiza("110", "JPY"))).valor)
        assertNull(posicion(a, mercado("a" to cotiza("110", "USD")), null).valor)
        assertEquals(110_000L, posicion(a, mercado("a" to cotiza("110")), null).valor)
    }

    @Test fun precioAMano() {
        val mano = PrecioAMano(hoy.minusDays(2), n("95")); val a = activo(compra(30, "10", "90"), aMano = mano)
        val sin = posicion(a); assertEquals(95_000L, sin.valor); assertTrue(sin.precio!!.aMano); assertEquals(mano.dia, sin.precio!!.dia); assertNull(sin.hoy)
        assertEquals(95_000L, posicion(a, mercado("a" to cotiza("110", "USD")), null).valor)
        assertEquals(80_000L, posicion(a, mercado("a" to cotiza("80", hace = 3))).valor)
        assertEquals(95_000L, posicion(a.copy(fuente = Fuente.A_MANO), mercado("a" to cotiza("80"))).valor)
    }

    @Test fun sinPrecioNoSeInventa() {
        val p = posicion(activo(compra(400, "10", "90")))
        assertNull(p.precio); assertNull(p.valor); assertNull(p.ganancia); assertNull(p.rentabilidad); assertNull(p.hoy); assertNull(p.alAno); assertEquals(90_000, p.puesto)
    }

    @Test fun criptoConMuchosDecimales() {
        val p = posicion(activo(compra(10, "0.12345678", "45000"), clase = Clase.CRIPTO), mercado("a" to cotiza("50000")))
        assertEquals(555_556, p.puesto); assertEquals(617_284L, p.valor)
        val q = posicion(activo(compra(10, "123456789.123456789", "0.00001234")))
        assertEquals(152_346, q.puesto)
        assertTrue(posicion(activo(compra(10, "0.1"  , "1"), compra(9, "0.2", "1"), venta(1, "0.30000000", "1"))).cerrada)
    }

    @Test fun hoySoloConUnaCotizacionReciente() {
        val a = activo(compra(30, "1", "100"))
        assertEquals(200L, posicion(a, mercado("a" to cotiza("102", anterior = "100", hace = 4))).hoy)
        assertNull(posicion(a, mercado("a" to cotiza("102", anterior = "100", hace = 5))).hoy)
        assertNull(posicion(a, mercado("a" to cotiza("102"))).hoy)
    }

    @Test fun tirConocida() {
        // 1.000 al 10 % dos años son 1.210; con otros 1.000 a mitad, 2.310
        assertEquals(0.10, posicion(activo(compra(730, "10", "100")), mercado("a" to cotiza("121"))).alAno!!, 1e-9)
        assertEquals(0.10, posicion(activo(compra(730, "10", "100"), compra(365, "5", "200")), mercado("a" to cotiza("154"))).alAno!!, 1e-9)
        assertEquals(-0.10, posicion(activo(compra(730, "10", "100")), mercado("a" to cotiza("81"))).alAno!!, 1e-9)
        assertEquals(0.0, posicion(activo(compra(730, "10", "100")), mercado("a" to cotiza("100"))).alAno!!, 1e-9)
        assertEquals(0.10, posicion(activo(compra(800, "10", "100"), venta(435, "10", "110"))).alAno!!, 1e-9)
    }

    @Test fun tirQueNoSePuedeSaber() {
        assertNull(posicion(activo(compra(364, "10", "100")), mercado("a" to cotiza("121"))).alAno)
        assertEquals(0.21, posicion(activo(compra(365, "10", "100")), mercado("a" to cotiza("121"))).alAno!!, 1e-9)
        // tenida diez días hace dos años: al año saldría un disparate
        assertNull(posicion(activo(compra(730, "10", "100"), venta(720, "10", "105"))).alAno)
        // perdido todo
        assertNull(posicion(activo(compra(730, "10", "100")), mercado("a" to cotiza("0.0000001"))).alAno)
    }

    @Test fun resumen() {
        val p = Patrimonio(listOf(
            activo(compra(30, "1", "100"), id = "a"), activo(compra(20, "3", "100", 100), id = "b", clase = Clase.CRIPTO), activo(compra(10, "7", "50"), id = "sin", clase = Clase.FONDO),
            activo(compra(50, "1", "10"), venta(40, "1", "15"), id = "c"),
        ))
        val r = resumenDe(p, mercado("a" to cotiza("120", anterior = "121", hace = 1), "b" to cotiza("120")), cambios, hoy)
        assertEquals(listOf("b", "a", "sin"), r.abiertas.map { it.activo.id }); assertEquals(listOf("c"), r.cerradas.map { it.activo.id }); assertEquals(listOf("sin"), r.sinPrecio.map { it.activo.id })
        assertEquals(48_000, r.valor); assertEquals(40_100, r.puesto); assertEquals(7_900, r.ganancia); assertEquals(79.0 / 401, r.rentabilidad!!, 1e-12)
        assertEquals(-100L, r.hoy); assertEquals(500, r.realizado); assertEquals(100, r.comisiones); assertEquals(hoy.minusDays(1), r.precioMasViejo)
        assertEquals(listOf(Clase.CRIPTO to 0.75, Clase.ETF to 0.25), r.reparto.map { it.clase to it.peso }); assertEquals(1.0, r.reparto.sumOf { it.peso }, 1e-12)
    }

    @Test fun resumenVacio() {
        val r = resumenDe(Patrimonio(), Mercado(), null, hoy)
        assertEquals(0, r.valor); assertNull(r.rentabilidad); assertNull(r.hoy); assertNull(r.alAno); assertTrue(r.reparto.isEmpty()); assertNull(r.precioMasViejo)
        assertTrue(evolucion(Patrimonio(), Mercado(), null, hoy, Plazo.TODO).isEmpty())
    }

    @Test fun laTirDelConjuntoNoCuentaLasQueNoTienenPrecio() {
        val p = Patrimonio(listOf(activo(compra(730, "10", "100")), activo(compra(700, "10", "100"), id = "sin")))
        assertEquals(0.10, resumenDe(p, mercado("a" to cotiza("121")), cambios, hoy).alAno!!, 1e-9)
    }

    @Test fun evolucionDiaADia() {
        // sin serie hasta hace 3 días; hace 2 se compra otra; hoy manda la cotización
        val a = activo(compra(4, "1", "100"), compra(2, "1", "106"))
        val m = mercado("a" to cotiza("121", "USD"), series = mapOf("a" to serie(3L to "115.5", 1L to "118.8", 0L to "119", divisa = "USD")))
        val e = evolucion(Patrimonio(listOf(a)), m, cambios, hoy, Plazo.TODO)
        assertEquals((4L downTo 0).map { hoy.minusDays(it) }, e.map { it.dia })
        assertEquals(listOf(10_000L, 10_500L, 21_000L, 21_600L, 22_000L), e.map { it.valor }); assertEquals(listOf(10_000L, 10_000L, 20_600L, 20_600L, 20_600L), e.map { it.puesto })
    }

    @Test fun evolucionLargaAcabaEnElResumen() {
        val p = Patrimonio(listOf(
            activo(compra(1_000, "3.3333", "33.333", 77), compra(500, "1.7", "41"), venta(200, "2", "50")), activo(compra(900, "0.00012345", "45170.55"), id = "b"),
            activo(compra(950, "1", "10"), venta(100, "1", "15"), id = "c"), activo(compra(990, "1", "1000"), id = "sin"),
        ))
        val m = mercado("a" to cotiza("55.5555", "USD"), "b" to cotiza("90000.123"), series = mapOf("a" to serie(*(0L..1_100).reversed().map { it to "50" }.toTypedArray(), divisa = "USD")))
        val r = resumenDe(p, m, cambios, hoy)
        for (plazo in Plazo.entries) {
            val e = evolucion(p, m, cambios, hoy, plazo)
            assertTrue(e.size in 2..120); assertEquals(Dia(hoy, r.valor, r.puesto), e.last()); assertEquals(e.map { it.dia }.distinct().sorted(), e.map { it.dia })
            assertEquals(plazo.meses?.let { hoy.minusMonths(it) } ?: hoy.minusDays(1_000), e.first().dia)
        }
        assertEquals(posicion(p.activos[1], m).valor, evolucion(p, m, cambios, hoy, Plazo.ANO, "b").last().valor)
        // de la que no tiene precio no hay nada que dibujar, ni de la que ya no se tenía en todo el plazo
        assertTrue(evolucion(p, m, cambios, hoy, Plazo.TODO, "sin").isEmpty()); assertTrue(evolucion(p, m, cambios, hoy, Plazo.MES, "c").isEmpty())
    }

    @Test fun evolucionConPrecioAMano() {
        val a = activo(compra(4, "1", "100"), aMano = PrecioAMano(hoy.minusDays(2), n("90"))).copy(fuente = Fuente.A_MANO)
        assertEquals(listOf(10_000L, 10_000L, 9_000L, 9_000L, 9_000L), evolucion(Patrimonio(listOf(a)), Mercado(), null, hoy, Plazo.TODO).map { it.valor })
    }

    @Test fun unSoloDiaNoEsUnaEvolucion() {
        val m = mercado("a" to cotiza("10"))
        assertTrue(evolucion(Patrimonio(listOf(activo(compra(0, "1", "10")))), m, null, hoy, Plazo.TODO).isEmpty())
        assertEquals(2, evolucion(Patrimonio(listOf(activo(compra(1, "1", "10")))), m, null, hoy, Plazo.TODO).size)
    }
}
