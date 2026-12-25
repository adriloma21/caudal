package com.suscripciones.calendario

import com.suscripciones.calendario.pantallas.patrimonio.estadoDelReparto
import com.suscripciones.calendario.pantallas.patrimonio.textoDesvio
import com.suscripciones.calendario.pantallas.patrimonio.textoSuma
import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** El reparto que se quiere, con números hechos a mano. */
class PatrimonioObjetivoTest {
    private val hoy = LocalDate.of(2026, 12, 24)

    /** Una inversión que hoy vale `euros` (a mano, a 1 € la unidad). null: sin precio. 0: ya vendida. */
    private fun activo(id: String, euros: Int?, objetivo: Int? = null): Activo {
        val compra = Operacion("c$id", hoy.minusDays(9), Movimiento.COMPRA, BigDecimal(if (euros == null || euros == 0) 1 else euros), BigDecimal.ONE)
        val venta = compra.copy(id = "v$id", dia = hoy.minusDays(5), tipo = Movimiento.VENTA)
        return Activo(
            id, "Inversión $id", Clase.ETF, Fuente.A_MANO, operaciones = if (euros == 0) listOf(compra, venta) else listOf(compra),
            aMano = euros?.let { PrecioAMano(hoy, BigDecimal.ONE) }, objetivo = objetivo,
        )
    }
    private fun reparto(vararg a: Activo): RepartoObjetivo {
        val p = Patrimonio(a.toList())
        return repartoObjetivo(resumenDe(p, Mercado(), null, hoy), porcentajesDe(p))
    }
    private fun RepartoObjetivo.fila(id: String) = filas.single { it.activo.id == id }
    private fun meter(o: RepartoObjetivo, euros: Long) = dondeMeter(o, euros * 100).associate { it.activo.id to it.meter }
    /** 6.000 €, 3.000 € y 1.000 €, queriendo 50, 40 y 10. */
    private fun tres() = reparto(activo("a", 6_000, 50), activo("b", 3_000, 40), activo("c", 1_000, 10))

    @Test fun cuantoSeDesviaCadaUna() {
        val o = tres()
        assertEquals(1_000_000, o.total); assertEquals(100, o.suma)
        assertEquals(.6, o.fila("a").peso!!, 1e-9); assertEquals(10.0, o.fila("a").puntos!!, 1e-9)
        assertEquals(-10.0, o.fila("b").puntos!!, 1e-9); assertEquals(0.0, o.fila("c").puntos!!, 1e-9)
    }

    @Test fun laQueNoTienePorcentajeCuentaEnElTotalPeroNoSeDesvia() {
        val o = reparto(activo("a", 750, 100), activo("b", 250))
        assertEquals(100_000, o.total); assertEquals(.25, o.fila("b").peso!!, 1e-9); assertNull(o.fila("b").puntos)
    }

    @Test fun elDineroVaALaQueMasLeFalta() {
        assertEquals(mapOf("b" to 100_000L), meter(tres(), 1_000))
    }

    @Test fun conMasDineroSeReparteHastaIgualarLoQueLesFalta() {
        // con 1.800 € más, a la b le faltarían 1.720 € y a la c 180 €: se deja a las dos igual de cortas, 50 €
        assertEquals(mapOf("b" to 167_000L, "c" to 13_000L), meter(tres(), 1_800))
    }

    @Test fun conSuficienteSeQuedaJustoEnElReparto() {
        val aportes = dondeMeter(tres(), 1_000_000)
        assertEquals(mapOf("a" to 400_000L, "b" to 500_000L, "c" to 100_000L), aportes.associate { it.activo.id to it.meter })
        assertEquals(listOf(.4 to "b", .5 to "a", .1 to "c").sortedBy { it.second }, aportes.map { it.peso to it.activo.id }.sortedBy { it.second })
    }

    @Test fun noSePierdeNiSeInventaUnCentimo() {
        val o = reparto(activo("a", 100, 33), activo("b", 100, 33), activo("c", 100, 34))
        for (cuanto in listOf(1L, 2L, 100L, 10_001L, 99_999_999L)) assertEquals(cuanto, dondeMeter(o, cuanto).sumOf { it.meter })
        assertTrue(dondeMeter(o, 1).all { it.meter > 0 })
    }

    @Test fun nadaVaALoQueNoSeQuiere() {
        val o = reparto(activo("a", 100, 100), activo("b", 100, 0), activo("c", 100))
        assertEquals(mapOf("a" to 5_000_000L), meter(o, 50_000))
    }

    @Test fun unaYaVendidaConPorcentajeTambienRecibe() {
        val o = reparto(activo("a", 1_000, 50), activo("b", 0, 50))
        assertEquals(0.0, o.fila("b").peso!!, 1e-9); assertEquals(mapOf("b" to 100_000L), meter(o, 1_000))
    }

    @Test fun sinSumarCienNoSeDiceDondeMeter() {
        val o = reparto(activo("a", 100, 50), activo("b", 100, 30))
        assertEquals(80, o.suma); assertFalse(o.sirve); assertTrue(dondeMeter(o, 10_000).isEmpty()); assertNull(siguienteDe(o))
        val de_mas = reparto(activo("a", 100, 80), activo("b", 100, 30))
        assertEquals(110, de_mas.suma); assertTrue(dondeMeter(de_mas, 10_000).isEmpty())
    }

    @Test fun siFaltaElPrecioDeUnaQueSeQuiereNoSeDiceDondeMeter() {
        val o = reparto(activo("a", 100, 50), activo("b", null, 50))
        assertNull(o.fila("b").peso); assertEquals(listOf("b"), o.sinPrecio.map { it.id }); assertFalse(o.sirve); assertTrue(dondeMeter(o, 10_000).isEmpty())
        // sin precio pero sin porcentaje no estorba
        assertTrue(reparto(activo("a", 100, 100), activo("b", null)).sirve)
    }

    @Test fun laSiguienteEsLaQueMasDineroLeFalta() {
        assertEquals("b", siguienteDe(tres())!!.activo.id)
    }

    @Test fun cuandoYaEstaComoSeQueriaSeDice() {
        val o = reparto(activo("a", 501, 50), activo("b", 499, 50))
        assertTrue(o.cuadrado); assertNull(siguienteDe(o))
        assertFalse(tres().cuadrado)
        // lo que no tiene porcentaje y pesa, descuadra
        assertFalse(reparto(activo("a", 500, 100), activo("b", 500)).cuadrado)
    }

    @Test fun sinNadaInvertidoLoPrimeroSeReparteTalCual() {
        val o = reparto(activo("a", 0, 60), activo("b", 0, 40))
        assertEquals(mapOf("a" to 60_000L, "b" to 40_000L), meter(o, 1_000)); assertFalse(o.cuadrado)
    }

    @Test fun guardarPoneYQuitaPorcentajes() {
        val p = Patrimonio(listOf(activo("a", 1, 40), activo("b", 1)))
        val q = ponerObjetivos(p, mapOf("b" to 100))
        assertEquals(listOf(null, 100), q.activos.map { it.objetivo }); assertEquals(p.cuentas, q.cuentas)
        assertEquals(mapOf("b" to 100), porcentajesDe(q)); assertTrue(porcentajesDe(ponerObjetivos(q, emptyMap())).isEmpty())
    }

    @Test fun losPorcentajesSonEnterosDeCeroACien() {
        assertEquals(40, leerPorcentaje(" 40 ")); assertEquals(0, leerPorcentaje("0")); assertEquals(100, leerPorcentaje("100"))
        assertNull(leerPorcentaje("")); assertNull(leerPorcentaje("101")); assertNull(leerPorcentaje("-1")); assertNull(leerPorcentaje("4,5")); assertNull(leerPorcentaje("+5"))
    }

    @Test fun elDesvioSeDiceEnPuntos() {
        assertEquals("7,9 puntos de menos", textoDesvio(-7.94)); assertEquals("10,0 puntos de más", textoDesvio(10.0))
        assertEquals("justo lo que quieres", textoDesvio(.04)); assertEquals("justo lo que quieres", textoDesvio(-.04))
    }

    @Test fun loQueSumanDiceLoQueFaltaOSobra() {
        assertEquals("Suman 100\u00a0%.", textoSuma(100))
        assertEquals("Suman 80\u00a0%: falta un 20\u00a0% por repartir.", textoSuma(80))
        assertEquals("Suman 110\u00a0%: sobra un 10\u00a0%. Baja alguno para poder guardar.", textoSuma(110))
    }

    @Test fun elResumenDiceQuePasaConElReparto() {
        assertEquals("Lo próximo que metas, mejor a Inversión b para acercarte.", estadoDelReparto(tres()))
        assertEquals("Ahora mismo está como querías.", estadoDelReparto(reparto(activo("a", 500, 50), activo("b", 500, 50))))
        assertEquals("Tus porcentajes suman 80\u00a0%. Tienen que sumar 100 para saber dónde meter dinero.", estadoDelReparto(reparto(activo("a", 100, 50), activo("b", 100, 30))))
        assertEquals("Falta el precio de Inversión b para saber dónde meter dinero.", estadoDelReparto(reparto(activo("a", 100, 50), activo("b", null, 50))))
        assertEquals("Cuando tengas algo invertido verás cuánto se desvía.", estadoDelReparto(reparto(activo("a", 0, 60), activo("b", 0, 40))))
    }
}
