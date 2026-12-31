package com.suscripciones.calendario

import com.suscripciones.calendario.comun.Curva
import com.suscripciones.calendario.pantallas.patrimonio.momentoDe
import com.suscripciones.calendario.patrimonio.*
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

/** Cuánto se podría llegar a tener: las cuentas del interés compuesto y lo que se propone aportar. */
class PatrimonioProyeccionTest {
    private val hoy = LocalDate.of(2026, 12, 25)

    private fun op(dia: LocalDate, tipo: Movimiento, euros: String) = Operacion("$dia$tipo$euros", dia, tipo, BigDecimal.ONE, BigDecimal(euros))
    private fun activo(vararg ops: Operacion, plan: Plan? = null, id: String = "a") = Activo(id, "Fondo", Clase.FONDO, Fuente.A_MANO, operaciones = ops.toList(), plan = plan)
    private fun cuenta(saldo: Long, tae: String? = null) = Cuenta("c$saldo", null, "Banco", saldo, hoy, tae?.let(::BigDecimal))

    @Test fun sinGanarNadaSoloSeSumaLoAportado() {
        val anos = proyectar(100_00, emptyList(), 10_00, 0.0, 2)
        assertEquals(listOf(Futuro(0, 100_00, 100_00), Futuro(1, 220_00, 220_00), Futuro(2, 340_00, 340_00)), anos)
    }

    @Test fun loInvertidoCreceSobreLoYaCrecido() {
        val anos = proyectar(1000_00, emptyList(), 0, 10.0, 2)
        assertEquals(listOf(1000_00L, 1100_00L, 1210_00L), anos.map { it.total })
        assertEquals(210_00, anos.last().crecido)
    }

    @Test fun loDeCadaMesCreceDesdeQueEntra() {
        // al 12 % al año, doce aportaciones de 100 € a fin de mes
        val ano = proyectar(0, emptyList(), 100_00, 12.0, 1).last()
        assertEquals(1264_65, ano.total)
        assertEquals(1200_00, ano.puesto)
    }

    @Test fun loDelBancoNoSeInvierteSoloDaSuInteres() {
        val ano = proyectar(0, listOf(cuenta(1000_00, "2"), cuenta(500_00)), 0, 10.0, 1).last()
        assertEquals(1520_00, ano.total)
        assertEquals(1500_00, ano.puesto)
        assertEquals(20_00, ano.crecido)
    }

    @Test fun seProponeLaSumaDeLasAportacionesDeCadaMes() {
        val p = Patrimonio(listOf(activo(plan = Plan(150_00, 1, hoy), id = "a"), activo(plan = Plan(50_00, 5, hoy), id = "b"), activo(id = "c")))
        assertEquals(AlMes(200_00, DeDonde.PLAN), aporteDe(p, hoy))
    }

    @Test fun sinAportacionesApuntadasSeProponeLaMediaDeLoInvertido() {
        val p = Patrimonio(listOf(activo(
            op(hoy.minusDays(365), Movimiento.COMPRA, "5000"), // de donde se partía
            op(hoy.minusDays(200), Movimiento.COMPRA, "1500"),
            op(hoy.minusDays(100), Movimiento.VENTA, "300"),
            op(hoy.minusDays(50), Movimiento.REGALO, "999"),
            op(hoy.minusDays(40), Movimiento.ENTRADA, "999"),
        )))
        assertEquals(AlMes(100_07, DeDonde.MEDIA, 12), aporteDe(p, hoy))
    }

    @Test fun conMenosDeDosMesesNoHayMedia() {
        val p = Patrimonio(listOf(activo(op(hoy.minusDays(40), Movimiento.COMPRA, "100"), op(hoy.minusDays(10), Movimiento.COMPRA, "100"))))
        assertEquals(AlMes(0, DeDonde.NADA), aporteDe(p, hoy))
    }

    @Test fun siSeHaSacadoMasDeLoMetidoNoHayMedia() {
        val p = Patrimonio(listOf(activo(op(hoy.minusDays(300), Movimiento.COMPRA, "900"), op(hoy.minusDays(10), Movimiento.VENTA, "500"))))
        assertEquals(AlMes(0, DeDonde.NADA), aporteDe(p, hoy))
        assertEquals(AlMes(0, DeDonde.NADA), aporteDe(Patrimonio(), hoy))
    }

    @Test fun laRentabilidadEscrita() {
        assertEquals(5.0, leerRentabilidad("5")!!, 0.0)
        assertEquals(4.5, leerRentabilidad(" 4,5 % ")!!, 0.0)
        assertEquals(0.0, leerRentabilidad("0")!!, 0.0)
        assertEquals(20.0, leerRentabilidad("20")!!, 0.0)
        for (mal in listOf("", "abc", "-1", "25", "1,2,3")) assertNull(mal, leerRentabilidad(mal))
    }

    @Test fun elAnoQueQuedaBajoElDedo() {
        val anos = (0..10).map { it / 10f }.let { Curva(it, it) }
        assertEquals(0, anos.cerca(0f))
        assertEquals(10, anos.cerca(1f))
        assertEquals(3, anos.cerca(.26f))
        // fuera de la gráfica se queda en el extremo
        assertEquals(0, anos.cerca(-.3f))
        assertEquals(10, anos.cerca(1.4f))
    }

    @Test fun cadaPuntoDiceEnQueAnoCae() {
        assertEquals("Hoy", momentoDe(0, hoy))
        assertEquals("Dentro de 1 año, en 2027", momentoDe(1, hoy))
        assertEquals("Dentro de 10 años, en 2036", momentoDe(10, hoy))
    }
}
