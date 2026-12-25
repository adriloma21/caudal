package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** «Si vendes hoy»: qué compras salen, cuánto se gana y el IRPF aproximado. */
class PatrimonioSimuladorTest {
    private val hoy = LocalDate.of(2026, 12, 25)
    private val vieja = LocalDate.of(2024, 3, 1)
    private val nueva = LocalDate.of(2025, 6, 1)
    private fun n(t: String) = BigDecimal(t)
    private fun op(id: String, dia: LocalDate, tipo: Movimiento, cantidad: String, precio: String, comision: Long = 0) = Operacion(id, dia, tipo, n(cantidad), n(precio), comision)
    private fun activo(vararg ops: Operacion) = Activo("a", "Un fondo", Clase.FONDO, Fuente.A_MANO, operaciones = ops.toList())
    private val dosCompras = activo(op("c1", vieja, Movimiento.COMPRA, "10", "100"), op("c2", nueva, Movimiento.COMPRA, "10", "200"))
    private fun vender(a: Activo, cantidad: String, precio: String = "250") = simularVenta(a, n(cantidad), n(precio), hoy)!!

    @Test fun salePrimeroLoMasAntiguo() {
        val v = vender(dosCompras, "15")
        assertEquals(375_000L, v.cobrado); assertEquals(200_000L, v.coste); assertEquals(175_000L, v.ganancia)
        assertEquals(listOf(vieja, nueva), v.compras.map { it.dia })
        assertEquals(0, n("5").compareTo(v.compras[1].cantidad))
    }

    @Test fun elCosteLlevaLaComisionDeCompra() {
        assertEquals(100_500L, vender(activo(op("c", vieja, Movimiento.COMPRA, "10", "100", 500)), "10").coste)
    }

    @Test fun loYaVendidoNoVuelveASalir() {
        val a = dosCompras.copy(operaciones = dosCompras.operaciones + op("v", nueva.plusDays(30), Movimiento.VENTA, "10", "220"))
        val v = vender(a, "5")
        assertEquals(100_000L, v.coste); assertEquals(listOf(nueva), v.compras.map { it.dia })
    }

    @Test fun loTraspasadoConservaSuFechaYSuCoste() {
        val llegada = Operacion("t", nueva, Movimiento.ENTRADA, n("20"), n("60"), origen = listOf(Origen(vieja, n("7"), n("700"))))
        val v = vender(activo(llegada), "20", "60")
        assertEquals(70_000L, v.coste); assertEquals(120_000L, v.cobrado); assertEquals(listOf(vieja), v.compras.map { it.dia })
    }

    @Test fun losRegalosNoCuestanNada() {
        val a = activo(op("r", vieja, Movimiento.REGALO, "2", "100"), op("c", nueva, Movimiento.COMPRA, "2", "100"))
        val v = vender(a, "3", "100")
        assertEquals(10_000L, v.coste); assertEquals(20_000L, v.ganancia); assertTrue(v.conRegalos)
        assertFalse(vender(dosCompras, "1").conRegalos)
    }

    @Test fun daLoMismoQueApuntarLaVentaDeVerdad() {
        // con todo mezclado: regalo, comisiones, una venta anterior, un traspaso que llega y monedas movidas de sitio
        val a = activo(
            op("r", vieja, Movimiento.REGALO, "1", "90"), op("c1", vieja.plusDays(5), Movimiento.COMPRA, "3", "100", 250),
            op("v", vieja.plusDays(40), Movimiento.VENTA, "2", "120", 100), op("c2", nueva.plusDays(3), Movimiento.COMPRA, "5", "130", 99),
            Operacion("t", nueva, Movimiento.ENTRADA, n("4"), n("60"), origen = listOf(Origen(vieja.minusDays(9), n("7"), n("210.55")))),
        ).copy(mudanzas = listOf(Mudanza("m", nueva.plusDays(30), n("6"), null, null, n("0.5"))))
        val v = vender(a, "6.5", "150")
        val vendida = a.copy(operaciones = a.operaciones + op("hoy", hoy, Movimiento.VENTA, "6.5", "150"))
        val real = ventasDe(Patrimonio(listOf(vendida)), hoy.year).last()
        assertEquals(real.cobrado, v.cobrado); assertEquals(real.coste, v.coste); assertEquals(real.ganancia, v.ganancia)
    }

    @Test fun noSeVendeMasDeLoQueHay() {
        assertEquals(0, n("20").compareTo(vender(dosCompras, "50").cantidad))
        assertNull(simularVenta(dosCompras, BigDecimal.ZERO, n("250"), hoy))
        assertNull(simularVenta(activo(), n("1"), n("250"), hoy))
    }

    @Test fun deEurosACantidad() {
        assertEquals(0, n("4").compareTo(cantidadPara(100_000, n("20"), n("250"))))
        assertEquals(0, n("20").compareTo(cantidadPara(900_000, n("20"), n("250"))))
        // lo que vale todo, tal como se enseña, es venderlo todo aunque queden decimales sueltos
        assertEquals(0, n("0.333333333").compareTo(cantidadPara(3_333, n("0.333333333"), n("100"))))
    }

    @Test fun lasCantidadesNoSalenConDecenasDeDecimales() {
        assertEquals("35.46099291", cantidadPara(50_000, n("265.75"), n("14.10")).toPlainString())
    }

    @Test fun laEscalaDelAhorro() {
        assertEquals(0L, cuotaDelAhorro(-5_000)); assertEquals(0L, cuotaDelAhorro(0))
        assertEquals(114_000L, cuotaDelAhorro(600_000))
        assertEquals(1_038_000L, cuotaDelAhorro(5_000_000))
        assertEquals(4_488_000L, cuotaDelAhorro(20_000_000))
        assertEquals(7_188_000L, cuotaDelAhorro(30_000_000))
        assertEquals(10_188_000L, cuotaDelAhorro(40_000_000))
    }

    @Test fun elIrpfEsLoQueSeSumaALoDeEsteAno() {
        assertEquals(19_000L, irpfDeLaVenta(100_000, 0, 0))
        assertEquals(20_000L, irpfDeLaVenta(100_000, 550_000, 0))
        assertEquals(21_000L, irpfDeLaVenta(100_000, 0, 600_000))
    }

    @Test fun unaPerdidaRestaDeLoGanado() {
        assertEquals(-7_600L, irpfDeLaVenta(-40_000, 100_000, 0))
        assertEquals(0L, irpfDeLaVenta(-40_000, 0, 0))
    }

    @Test fun unaPerdidaRestaDeLosDividendosSoloHastaLaCuarta() {
        // de 1.000 € cobrados solo se pueden restar 250 €
        assertEquals(-4_750L, irpfDeLaVenta(-40_000, 0, 100_000))
    }

    @Test fun loPerdidoAntesEsteAnoSeCompensa() {
        assertEquals(0L, irpfDeLaVenta(40_000, -50_000, 0))
        assertEquals(9_500L, irpfDeLaVenta(100_000, -50_000, 0))
    }

    @Test fun deEsteAnoSoloCuentaLoDeEsteAno() {
        val a = activo(
            op("c", vieja, Movimiento.COMPRA, "10", "100"), op("v1", nueva, Movimiento.VENTA, "2", "150"), op("v2", hoy.minusDays(10), Movimiento.VENTA, "2", "160"),
        ).copy(dividendos = listOf(Dividendo("d1", nueva, 5_000, 1_000), Dividendo("d2", hoy.minusDays(5), 8_100, 1_900)))
        val p = Patrimonio(listOf(a))
        assertEquals(12_000L, ganadoEsteAno(p, hoy)); assertEquals(10_000L, dividendosEsteAno(p, hoy))
    }
}
