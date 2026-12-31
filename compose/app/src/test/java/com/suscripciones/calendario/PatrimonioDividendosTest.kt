package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

/** Los dividendos: cómo cuentan en la rentabilidad, apuntarlos y verlos por año. */
class PatrimonioDividendosTest {
    private val hoy = LocalDate.of(2026, 12, 24)
    private val compra = Operacion("c", hoy.minusDays(365), Movimiento.COMPRA, BigDecimal("10"), BigDecimal("100"))
    private val etf = Activo("a", "Un ETF", Clase.ETF, Fuente.YAHOO, "a", operaciones = listOf(compra))
    private fun cotiza(precio: String) = Mercado(0, mapOf(Clave(Fuente.YAHOO, "a") to Cotizacion(BigDecimal(precio), "EUR", hoy.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())))
    private fun dividendo(id: String, dia: LocalDate, neto: Long, retencion: Long = 0) = Dividendo(id, dia, neto, retencion)
    private fun vista(neto: String, retencion: String = "", dia: LocalDate = hoy, antes: Dividendo? = null, tapado: Boolean = false) = vistaDividendo(etf, dia, neto, retencion, hoy, "d", antes, tapado)

    @Test fun cuentanEnLaGananciaEnTotal() {
        val p = posicionDe(etf.copy(dividendos = listOf(dividendo("d", hoy.minusDays(100), 5_000, 1_000))), cotiza("110"), null, hoy)
        assertEquals(10_000L, p.ganancia); assertEquals(5_000, p.dividendos) // lo que vale menos lo que costó sigue igual
        assertEquals(15_000L, p.gananciaConDividendos); assertEquals(0.15, p.rentabilidadConDividendos!!, 1e-12)
    }

    @Test fun sinDividendosNadaCambia() {
        val p = posicionDe(etf, cotiza("110"), null, hoy)
        assertEquals(p.ganancia, p.gananciaConDividendos); assertEquals(p.rentabilidad, p.rentabilidadConDividendos)
        val sinPrecio = posicionDe(etf, Mercado(), null, hoy)
        assertNull(sinPrecio.gananciaConDividendos); assertNull(sinPrecio.rentabilidadConDividendos)
    }

    @Test fun cuentanEnElTantoAlAno() {
        // 1.000 € hace un año que hoy valen lo mismo, más 100 € cobrados: un 10 % al año
        val con = etf.copy(dividendos = listOf(dividendo("d", hoy, 10_000)))
        assertEquals(0.10, posicionDe(con, cotiza("100"), null, hoy).alAno!!, 1e-6)
        assertEquals(0.0, posicionDe(etf, cotiza("100"), null, hoy).alAno!!, 1e-6)
        assertEquals(0.10, resumenDe(Patrimonio(listOf(con)), cotiza("100"), null, hoy).alAno!!, 1e-6)
    }

    @Test fun elResumenSoloCuentaLosDeLasQueTienenPrecio() {
        val sinPrecio = etf.copy(id = "b", codigo = "b", dividendos = listOf(dividendo("e", hoy, 700)))
        val r = resumenDe(Patrimonio(listOf(etf.copy(dividendos = listOf(dividendo("d", hoy, 5_000))), sinPrecio)), cotiza("110"), null, hoy)
        assertEquals(5_000, r.dividendos); assertEquals(15_000, r.gananciaConDividendos); assertEquals(0.15, r.rentabilidadConDividendos!!, 1e-12)
    }

    @Test fun loEscritoEnElFormulario() {
        assertEquals(dividendo("d", hoy, 1_250, 290), vista("12,50", "2,90").dividendo)
        assertEquals(0L, vista("12").dividendo!!.retencion); assertEquals(0L, vista("12", "0").dividendo!!.retencion)
        for (mal in listOf("", "0", "doce", "-3")) { assertNotNull(vista(mal).fallos[Dato.IMPORTE]); assertNull(vista(mal).dividendo) }
        assertNotNull(vista("12", "poco").fallos[Dato.RETENCION]); assertNull(vista("12", "poco").dividendo)
    }

    @Test fun elDiaNiAntesDeTenerlaNiEnElFuturo() {
        assertNotNull(vista("5", dia = compra.dia.minusDays(1)).fallos[Dato.DIA]); assertNotNull(vista("5", dia = hoy.plusDays(1)).fallos[Dato.DIA])
        assertNull(vista("5", dia = compra.dia).fallos[Dato.DIA])
        // lo que llegó por un traspaso se tiene desde que se compró en el fondo de origen
        val traspasado = etf.copy(operaciones = listOf(compra.copy(tipo = Movimiento.ENTRADA, origen = listOf(Origen(hoy.minusDays(900), BigDecimal.ONE, BigDecimal.TEN)))))
        assertNull(vistaDividendo(traspasado, hoy.minusDays(800), "5", "", hoy, "d").fallos[Dato.DIA])
    }

    @Test fun alCorregirConLosImportesOcultosElBlancoNoCambiaNada() {
        val antes = dividendo("d", hoy.minusDays(5), 1_250, 290)
        assertEquals(antes, vista("", "", antes.dia, antes, tapado = true).dividendo)
        assertEquals(dividendo("d", antes.dia, 2_000, 0), vista("20", "0", antes.dia, antes, tapado = true).dividendo)
        // con los importes a la vista, borrar la retención es quitarla
        assertEquals(0L, vista("12,50", "", antes.dia, antes).dividendo!!.retencion)
        assertNotNull(vista("", tapado = true).fallos[Dato.IMPORTE])
    }

    @Test fun apuntarCorregirYBorrar() {
        var p = Patrimonio(listOf(etf))
        p = conDividendo(p, "a", dividendo("d", hoy, 100)); p = conDividendo(p, "a", dividendo("e", hoy, 200))
        p = conDividendo(p, "a", dividendo("d", hoy, 150))
        assertEquals(listOf("d" to 150L, "e" to 200L), p.activos.single().dividendos.map { it.id to it.neto })
        p = sinDividendo(p, "a", "d")
        assertEquals(listOf("e"), p.activos.single().dividendos.map { it.id })
        assertEquals(p, leerPatrimonio(escribirPatrimonio(p)))
    }

    @Test fun porAno() {
        val otro = etf.copy(id = "b", nombre = "Otro", dividendos = listOf(dividendo("f", LocalDate.of(2026, 3, 1), 900, 100)))
        val uno = etf.copy(dividendos = listOf(dividendo("d", LocalDate.of(2026, 1, 1), 100, 20), dividendo("e", LocalDate.of(2026, 12, 1), 200, 40), dividendo("g", LocalDate.of(2024, 6, 1), 50)))
        val p = Patrimonio(listOf(uno, otro))
        assertEquals(listOf(CobradoDe(otro, 900, 100, 1), CobradoDe(uno, 300, 60, 2)), dividendosDe(p, 2026))
        assertEquals(emptyList<CobradoDe>(), dividendosDe(p, 2025))
        assertEquals(2024, primerAnoConDividendos(p)); assertNull(primerAnoConDividendos(Patrimonio(listOf(etf))))
    }
}
