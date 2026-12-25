package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** La aportación de cada mes: cuándo toca, cuándo deja de avisar y con qué se rellena la compra. */
class PatrimonioAportacionesTest {
    private fun dia(mes: Int, d: Int, ano: Int = 2026) = LocalDate.of(ano, mes, d)
    private val plan = Plan(15_000, 5, dia(1, 1))
    private fun fondo(plan: Plan?, vararg compras: LocalDate) = Activo(
        "f", "Mi fondo", Clase.FONDO, Fuente.YAHOO, "F.X", plan = plan,
        operaciones = compras.mapIndexed { i, d -> Operacion("c$i", d, Movimiento.COMPRA, BigDecimal("10"), BigDecimal("10")) },
    )

    @Test fun enUnMesCortoTocaElUltimoDia() {
        val p = plan.copy(diaDelMes = 31)
        assertEquals(dia(2, 28), ultimaAportacion(p, dia(3, 30)))
        assertEquals(dia(3, 31), ultimaAportacion(p, dia(3, 31)))
        assertEquals(dia(4, 30), proximaAportacion(p, dia(3, 31)))
    }

    @Test fun antesDeEmpezarNoTocaNada() {
        val p = plan.copy(desde = dia(12, 10))
        assertNull(ultimaAportacion(p, dia(12, 25)))
        assertEquals(dia(1, 5, 2027), proximaAportacion(p, dia(12, 25)))
        assertEquals("el mismo día que se pone ya toca", dia(12, 5), ultimaAportacion(plan.copy(desde = dia(12, 5)), dia(12, 5)))
    }

    @Test fun avisaDesdeElDiaHastaQueSeApunta() {
        assertEquals(dia(11, 5), aportacionPendiente(fondo(plan, dia(10, 6)), dia(12, 4)))
        assertEquals(dia(12, 5), aportacionPendiente(fondo(plan, dia(10, 6)), dia(12, 5)))
        assertNull(aportacionPendiente(fondo(plan, dia(12, 9)), dia(12, 20)))
        assertNull("comprada unos días antes", aportacionPendiente(fondo(plan, dia(11, 28)), dia(12, 20)))
        assertEquals("una de mucho antes no cuenta", dia(12, 5), aportacionPendiente(fondo(plan, dia(11, 27)), dia(12, 20)))
        assertNull(aportacionPendiente(fondo(null), dia(12, 20)))
    }

    @Test fun unRegaloOUnaVentaNoSonLaAportacion() {
        val a = fondo(plan, dia(10, 6))
        val otras = listOf(Movimiento.VENTA, Movimiento.REGALO, Movimiento.ENTRADA).map { Operacion("$it", dia(12, 6), it, BigDecimal.ONE, BigDecimal.TEN) }
        assertEquals(dia(12, 5), aportacionPendiente(a.copy(operaciones = a.operaciones + otras), dia(12, 20)))
    }

    @Test fun esteMesNo() {
        val a = fondo(plan.copy(saltado = dia(12, 5)))
        assertNull(aportacionPendiente(a, dia(12, 20)))
        assertEquals("al mes siguiente vuelve", dia(1, 5, 2027), aportacionPendiente(a, dia(1, 5, 2027)))
    }

    @Test fun laListaDeLoPendiente() {
        val p = Patrimonio(listOf(fondo(plan), fondo(null).copy(id = "sin"), fondo(plan.copy(diaDelMes = 2)).copy(id = "antes")))
        assertEquals(listOf("antes" to dia(12, 2), "f" to dia(12, 5)), aportacionesPendientes(p, dia(12, 20)).map { it.first.id to it.second })
    }

    @Test fun alCambiarSoloElImporteSigueComoEstaba() {
        val a = fondo(plan.copy(saltado = dia(12, 5)))
        assertEquals(Plan(20_000, 5, dia(1, 1), dia(12, 5)), a.conPlan(20_000, 5, dia(12, 25)).plan)
        assertEquals("con otro día empieza de nuevo: no avisa de fechas pasadas", Plan(15_000, 10, dia(12, 25)), a.conPlan(15_000, 10, dia(12, 25)).plan)
        assertEquals(Plan(15_000, 25, dia(12, 25)), fondo(null).conPlan(15_000, 25, dia(12, 25)).plan)
    }

    // lo que se rellena

    private val serie = Serie("EUR", listOf(Punto(dia(12, 4), BigDecimal("13.4012")), Punto(dia(12, 9), BigDecimal("13.55"))))
    private fun rellenado(a: Activo, serie: Serie?) = formularioDe(a, Movimiento.COMPRA, dia(12, 20)).conAportacion(15_000, dia(12, 5), serie)

    @Test fun laCompraSaleRellenaYElBancoCortaADosDecimales() {
        val f = rellenado(fondo(plan, dia(10, 6)), serie)
        assertEquals(dia(12, 5), f.dia); assertEquals(Modo.CALCULADA, f.modo); assertEquals("150,00", f.importe); assertEquals("13,4012", f.otro)
        val o = vistaDe(f, dia(12, 20), "n").operacion!!
        // 150 / 13,4012 = 11,1930…
        assertEquals(BigDecimal("11.19"), o.cantidad); assertEquals(BigDecimal("13.4012"), o.precio)
    }

    @Test fun loRellenadoSePuedeCorregirConElImporteNetoDeLaOrden() {
        val f = rellenado(fondo(plan, dia(10, 6)), serie).con(Modo.TOTAL)
        assertEquals("11,19", f.cantidad); assertEquals("149,96", f.importe)
        val o = vistaDe(f.copy(cantidad = "11,18", importe = "149,99"), dia(12, 20), "n").operacion!!
        assertEquals(14_999L, o.cantidad.multiply(o.precio).movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).toLong())
    }

    @Test fun sinPrecioDeEseDiaQuedaPorPoner() {
        for (s in listOf(null, serie.copy(divisa = "USD"))) {
            val f = rellenado(fondo(plan, dia(10, 6)), s)
            assertEquals("150,00", f.importe); assertEquals("", f.otro); assertNull(vistaDe(f, dia(12, 20), "n").operacion)
        }
    }
}
