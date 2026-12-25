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

/** Cuánto han cambiado las inversiones en el plazo de la gráfica, con números hechos a mano. */
class PatrimonioCambioPlazoTest {
    private val hoy = LocalDate.of(2026, 12, 24)
    private var cuenta = 0
    private fun n(t: String) = BigDecimal(t)
    private fun op(tipo: Movimiento, hace: Long, cantidad: String, precio: String, comision: Long = 0) = Operacion("o${cuenta++}", hoy.minusDays(hace), tipo, n(cantidad), n(precio), comision)
    private fun compra(hace: Long, cantidad: String, precio: String, comision: Long = 0) = op(Movimiento.COMPRA, hace, cantidad, precio, comision)
    private fun venta(hace: Long, cantidad: String, precio: String, comision: Long = 0) = op(Movimiento.VENTA, hace, cantidad, precio, comision)
    private fun activo(vararg ops: Operacion, id: String = "a", dividendos: List<Dividendo> = emptyList()) =
        Activo(id, "Inversión $id", Clase.ETF, Fuente.YAHOO, id, operaciones = ops.toList(), dividendos = dividendos)
    private fun cotiza(precio: String) = Cotizacion(n(precio), "EUR", hoy.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
    private fun serie(vararg p: Pair<Long, String>) = Serie("EUR", p.map { Punto(hoy.minusDays(it.first), n(it.second)) })
    /** La «a» vale 90 hace 200 días, 100 al empezar el último mes y 110 hoy. */
    private val mercado = Mercado(
        0, mapOf(Clave(Fuente.YAHOO, "a") to cotiza("110"), Clave(Fuente.YAHOO, "b") to cotiza("220")),
        mapOf(Clave(Fuente.YAHOO, "a") to serie(200L to "90", 31L to "100", 10L to "105"), Clave(Fuente.YAHOO, "b") to serie(10L to "200")),
    )
    private fun cambio(plazo: Plazo, vararg a: Activo): CambioPlazo? {
        val p = Patrimonio(a.toList())
        return cambioEnPlazo(p, mercado, null, hoy, plazo, evolucion(p, mercado, null, hoy, plazo))
    }

    @Test fun sinMoverDineroEsLaDiferenciaDeValor() {
        val c = cambio(Plazo.MES, activo(compra(200, "10", "90")))!!
        assertEquals(10_000, c.centimos); assertEquals(0.1, c.parte!!, 1e-12); assertFalse(c.movido); assertFalse(c.entero)
    }

    @Test fun loQueSeMeteNoEsGanancia() {
        // de 1.000 € a 1.650 €, pero 527 € los ha puesto la persona (con 2 € de comisión)
        val c = cambio(Plazo.MES, activo(compra(200, "10", "90"), compra(10, "5", "105", 200)))!!
        assertEquals(12_300, c.centimos); assertTrue(c.movido)
        // lo metido a falta de 10 días de 30 solo cuenta por ese rato
        assertEquals(12_300 / (100_000 + 52_700 * 11.0 / 31), c.parte!!, 1e-12)
    }

    @Test fun loQueSeSacaNoEsPerdida() {
        // de 1.000 € a 550 €, pero 525 € se han sacado vendiendo
        val c = cambio(Plazo.MES, activo(compra(200, "10", "90"), venta(10, "5", "105")))!!
        assertEquals(7_500, c.centimos); assertEquals(0.075, c.parte!!, 1e-12); assertTrue(c.movido)
    }

    @Test fun desdeElPrincipioEsTodoLoGanado() {
        val a = activo(compra(200, "10", "90"), venta(10, "5", "105"))
        for (plazo in listOf(Plazo.TODO, Plazo.ANO)) {
            val c = cambio(plazo, a)!!
            // 550 € que quedan más 525 € cobrados, por 900 € puestos
            assertEquals(17_500, c.centimos); assertEquals(17_500.0 / 90_000, c.parte!!, 1e-12); assertTrue(c.entero)
        }
    }

    @Test fun venderloTodoDejaLoGanado() {
        val c = cambio(Plazo.MES, activo(compra(200, "10", "90"), venta(10, "10", "105")))!!
        assertEquals(5_000, c.centimos); assertEquals(0.05, c.parte!!, 1e-12)
    }

    @Test fun unTraspasoNoEsMeterNiSacar() {
        val sale = op(Movimiento.SALIDA, 10, "10", "105")
        val llega = op(Movimiento.ENTRADA, 10, "5.25", "200").copy(id = sale.id, origen = listOf(Origen(hoy.minusDays(200), n("10"), n("900"))))
        val a = activo(compra(200, "10", "90"), sale); val b = activo(llega, id = "b")
        // juntos: de 1.000 € a 1.155 €
        val c = cambio(Plazo.MES, a, b)!!
        assertEquals(15_500, c.centimos); assertEquals(0.155, c.parte!!, 1e-12); assertFalse(c.movido)
        // cada fondo por su lado: a uno le entra y del otro sale lo que valía
        assertEquals(10_500, cambio(Plazo.TODO, b)!!.centimos)
        assertEquals(5_000, cambio(Plazo.MES, a)!!.centimos)
    }

    @Test fun elDividendoCobradoCuentaYElDeAntesDelPlazoNo() {
        val a = activo(compra(200, "10", "90"), dividendos = listOf(Dividendo("d1", hoy.minusDays(60), 900), Dividendo("d2", hoy.minusDays(5), 700)))
        assertEquals(10_700, cambio(Plazo.MES, a)!!.centimos)
        assertEquals(21_600, cambio(Plazo.TODO, a)!!.centimos)
    }

    @Test fun unRegaloEsGanancia() {
        val c = cambio(Plazo.MES, activo(compra(200, "10", "90"), op(Movimiento.REGALO, 10, "1", "105")))!!
        assertEquals(21_000, c.centimos); assertFalse(c.movido)
    }

    @Test fun loQueNoTienePrecioNoCuenta() {
        val c = cambio(Plazo.MES, activo(compra(200, "10", "90")), activo(compra(10, "3", "50"), id = "sinprecio"))!!
        assertEquals(10_000, c.centimos); assertFalse(c.movido)
    }

    @Test fun sinDiasParaDibujarNoHayCambio() {
        assertNull(cambio(Plazo.MES, activo(compra(0, "10", "90"))))
    }
}
