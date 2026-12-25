package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PatrimonioMetaTest {
    private val hoy = LocalDate.parse("2026-12-25")
    private fun op(dia: LocalDate, tipo: Movimiento, cantidad: String, precio: String, comision: Long = 0) = Operacion("$dia-$tipo", dia, tipo, BigDecimal(cantidad), BigDecimal(precio), comision)
    private fun fondo(vararg o: Operacion) = Activo("a", "Fondo", Clase.FONDO, Fuente.A_MANO, operaciones = o.toList())
    private fun cuenta(saldo: Long, dia: LocalDate = hoy, vararg antes: Saldo) = Cuenta("c", null, "Banco", saldo, dia, antes = antes.toList())
    private val haceUnAno = hoy.minusMonths(12)

    @Test fun elRitmoSumaLoMetidoYLoQueSubenLosBancos() {
        val p = Patrimonio(
            listOf(fondo(op(haceUnAno.minusDays(1), Movimiento.COMPRA, "100", "10"), op(hoy.minusDays(100), Movimiento.COMPRA, "100", "10", 500), op(hoy.minusDays(10), Movimiento.VENTA, "10", "12"))),
            listOf(cuenta(400_000, hoy, Saldo(haceUnAno.minusDays(3), 300_000))),
        )
        val r = ritmoDeAhorro(p, hoy)!!
        // 1.005 € metidos, 120 € sacados y 1.000 € más en el banco, en 12 meses; lo de hace más de un año no cuenta
        assertEquals(12, r.meses); assertEquals((100_500L - 12_000 + 100_000) / 12.0, r.alMes.toDouble(), 20.0)
    }
    @Test fun loQueYaHabiaAlEmpezarNoCuentaComoAhorro() {
        // primera compra hace cuatro meses y un banco que se apunta hoy: ni una cosa ni la otra es ahorro de estos meses
        val desde = hoy.minusMonths(4)
        val r = ritmoDeAhorro(Patrimonio(listOf(fondo(op(desde, Movimiento.COMPRA, "1000", "10"))), listOf(cuenta(2_000_000))), hoy)!!
        assertEquals(4, r.meses); assertEquals(0L, r.alMes)
    }
    @Test fun unBancoCuentaDesdeSuPrimerSaldo() {
        val p = Patrimonio(cuentas = listOf(cuenta(500_000, hoy, Saldo(hoy.minusMonths(6), 200_000)), cuenta(900_000).copy(id = "otra")))
        val r = ritmoDeAhorro(p, hoy)!!
        assertEquals(6, r.meses); assertEquals(50_000.0, r.alMes.toDouble(), 500.0)
    }
    @Test fun unBancoSinTocarEnMasDeUnAnoNoHaCambiado() {
        val vieja = cuenta(500_000, hoy.minusMonths(20), Saldo(hoy.minusMonths(30), 100_000))
        assertEquals(0L, ritmoDeAhorro(Patrimonio(cuentas = listOf(vieja)), hoy)!!.alMes)
    }
    @Test fun unRegaloYUnTraspasoNoSonAhorro() {
        val p = Patrimonio(listOf(fondo(op(haceUnAno.minusDays(5), Movimiento.COMPRA, "1", "1"), op(hoy.minusDays(9), Movimiento.REGALO, "5", "100"), op(hoy.minusDays(8), Movimiento.ENTRADA, "5", "100"), op(hoy.minusDays(7), Movimiento.SALIDA, "5", "100"))))
        assertEquals(0L, ritmoDeAhorro(p, hoy)!!.alMes)
    }
    @Test fun conPocoTiempoNoHayRitmo() {
        assertNull(ritmoDeAhorro(Patrimonio(), hoy))
        assertNull(ritmoDeAhorro(Patrimonio(cuentas = listOf(cuenta(500_000, hoy, Saldo(hoy.minusDays(59), 1)))), hoy))
    }

    @Test fun cuantoFaltaCuandoSeLlegaYCuantoHaceFaltaAlMes() {
        val a = avanceDe(Meta(3_000_000, LocalDate.parse("2028-12-25")), 1_200_000, Ritmo(100_000, 12), hoy)
        assertEquals(1_800_000L, a.falta); assertEquals(40, a.tanto); assertEquals(LocalDate.parse("2028-06-25"), a.prevista)
        assertEquals(75_000L, a.hacenFalta); assertEquals(false, a.tarde)
    }
    @Test fun elTantoYLosMesesNoSeQuedanCortos() {
        val a = avanceDe(Meta(100_000, hoy.plusDays(3)), 99_999, Ritmo(100_000, 12), hoy)
        assertEquals(99, a.tanto); assertEquals(hoy.plusMonths(1), a.prevista)
        // queda menos de un mes: hace falta todo ya
        assertEquals(1L, a.hacenFalta); assertEquals(true, a.tarde)
    }
    @Test fun conseguida() {
        val a = avanceDe(Meta(100_000, hoy.minusDays(1)), 150_000, Ritmo(-5, 12), hoy)
        assertTrue(a.conseguida); assertEquals(100, a.tanto); assertEquals(1f, a.parte, 0f); assertEquals(0L, a.falta); assertNull(a.prevista); assertNull(a.hacenFalta)
    }
    @Test fun sinRitmoOConLaFechaPasadaNoSeInventaNada() {
        for (r in listOf(null, Ritmo(0, 5), Ritmo(-100, 5))) assertNull(avanceDe(Meta(100_000), 0, r, hoy).prevista)
        assertNull(avanceDe(Meta(100_000, hoy), 0, null, hoy).hacenFalta)
        // a más de cincuenta años no se da una fecha
        val lejos = avanceDe(Meta(1_000_000_000), 0, Ritmo(1, 12), hoy)
        assertNull(lejos.prevista); assertTrue(lejos.muyLejos)
    }
}
