package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PatrimonioTotalTest {
    private val hoy = LocalDate.parse("2026-12-25")
    private fun compra(dia: LocalDate, cantidad: String, precio: String) = Operacion("$dia", dia, Movimiento.COMPRA, BigDecimal(cantidad), BigDecimal(precio))
    private fun fondo(vararg o: Operacion) = Activo("a", "Fondo", Clase.FONDO, Fuente.A_MANO, operaciones = o.toList(), aMano = PrecioAMano(hoy, BigDecimal("10")))
    private fun cuenta(id: String, saldo: Long, dia: LocalDate, vararg antes: Saldo) = Cuenta(id, null, id, saldo, dia, antes = antes.toList())
    private fun total(p: Patrimonio, plazo: Plazo = Plazo.TODO) = totalEnElTiempo(p, Mercado(), null, hoy, plazo)
    private fun List<DiaTotal>.el(dia: LocalDate) = single { it.dia == dia }

    @Test fun sumaLoInvertidoYElSaldoQueHabiaEseDia() {
        val compra = hoy.minusDays(300); val cambio = hoy.minusDays(77)
        val p = Patrimonio(listOf(fondo(compra(compra, "100", "10"))), listOf(cuenta("b", 500_00, cambio, Saldo(compra, 200_00))))
        val d = total(p)
        assertEquals(compra, d.first().dia); assertEquals(1_200_00L, d.first().total)
        // el día en que se apuntó otro saldo está en la gráfica, y el de antes sigue siendo el anterior
        assertEquals(1_500_00L, d.el(cambio).total); assertEquals(500_00L, d.el(cambio).bancos); assertEquals(1_000_00L, d.el(cambio).invertido)
        assertTrue(d.filter { it.dia < cambio }.all { it.bancos == 200_00L && it.total == 1_200_00L })
    }
    @Test fun deCuandoNoSeSabiaElSaldoDeTodosNoSeDibujaNada() {
        val compra = hoy.minusDays(400); val primero = hoy.minusDays(90); val segundo = hoy.minusDays(30)
        val p = Patrimonio(listOf(fondo(compra(compra, "100", "10"))), listOf(cuenta("b1", 500_00, primero), cuenta("b2", 300_00, segundo)))
        val d = total(p)
        assertEquals(segundo, d.first().dia); assertEquals(segundo, completoDesde(p.cuentas))
        assertTrue(d.all { it.bancos == 800_00L && it.total == 1_800_00L })
    }
    @Test fun conLosBancosRecienApuntadosNoSeDibujanLosMesesDeSoloInversiones() {
        val ayer = hoy.minusDays(1)
        val p = Patrimonio(listOf(fondo(compra(hoy.minusMonths(11), "100", "10"))), listOf(cuenta("b1", 20_000_00, hoy, Saldo(ayer, 20_000_00)), cuenta("b2", 5_000_00, ayer)))
        for (plazo in Plazo.entries) {
            val d = total(p, plazo)
            assertEquals(listOf(ayer, hoy), d.map { it.dia })
            assertTrue(d.all { it.total == 26_000_00L })
        }
    }
    @Test fun elPlazoRecortaYArrancaConElSaldoQueYaHabia() {
        val p = Patrimonio(cuentas = listOf(cuenta("b", 900_00, hoy.minusDays(5), Saldo(hoy.minusMonths(8), 100_00), Saldo(hoy.minusMonths(3), 400_00))))
        val d = total(p, Plazo.MES)
        assertEquals(hoy.minusMonths(1), d.first().dia); assertEquals(400_00L, d.first().total)
        assertEquals(hoy, d.last().dia); assertEquals(900_00L, d.last().total)
    }
    @Test fun elUltimoDiaEsElTotalDeArriba() {
        val p = patrimonioDeEjemplo(hoy)
        val r = resumenDe(p, Mercado(), null, hoy)
        for (plazo in Plazo.entries) assertEquals(r.valor + p.enBancos, total(p, plazo).last().total)
    }
    @Test fun unaCompraDeHoySoloCuentaHoy() {
        val p = Patrimonio(listOf(fondo(compra(hoy, "100", "10"))), listOf(cuenta("b", 500_00, hoy, Saldo(hoy.minusDays(10), 1_500_00))))
        val d = total(p)
        assertEquals(1_500_00L, d.first().total); assertEquals(0L, d.first().invertido); assertEquals(1_500_00L, d.last().total); assertEquals(1_000_00L, d.last().invertido)
    }
    @Test fun sinBancosOSinDosDiasNoHayGrafica() {
        assertNull(completoDesde(emptyList()))
        assertTrue(total(Patrimonio(listOf(fondo(compra(hoy.minusDays(50), "1", "10"))))).isEmpty())
        assertTrue(total(Patrimonio(cuentas = listOf(cuenta("b", 500_00, hoy)))).isEmpty())
        // ni con historia de las inversiones o de otro banco, si de uno solo se sabe desde hoy
        assertTrue(total(Patrimonio(listOf(fondo(compra(hoy.minusDays(50), "1", "10"))), listOf(cuenta("b", 500_00, hoy)))).isEmpty())
        assertTrue(total(Patrimonio(cuentas = listOf(cuenta("b1", 500_00, hoy, Saldo(hoy.minusDays(60), 100_00)), cuenta("b2", 300_00, hoy)))).isEmpty())
    }
}
