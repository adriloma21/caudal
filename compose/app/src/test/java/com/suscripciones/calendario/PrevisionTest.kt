package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PrevisionTest {
    private val hoy = LocalDate.parse("2026-12-25")
    private fun sub(nombre: String, centimos: Long, dia: String, cada: String = "month", tipo: Tipo = Tipo.RENUEVA) =
        LocalDate.parse(dia).let { Suscripcion(nombre, nombre, Aspecto(), listOf(Tramo(it, it, Periodo.de(cada), centimos, tipo))) }

    @Test fun doceMesesDesdeElQueViene() {
        val p = previsionDe(listOf(sub("Mensual", 1000, "2026-01-10")), hoy)!!
        assertEquals(12, p.meses.size)
        assertEquals("Enero 2027", p.meses.first().nombre)
        assertEquals("Diciembre 2027", p.meses.last().nombre)
        assertEquals(dinero(12000), p.total)
        assertNull("este mes ya está cobrada", p.resto)
    }

    @Test fun losPagosAnualesSalenEnSuMesYConNombre() {
        val p = previsionDe(listOf(sub("Mensual", 1000, "2026-01-10"), sub("Anual", 5000, "2026-03-05", "year")), hoy)!!
        val marzo = p.meses[2]
        assertEquals(dinero(6000), marzo.total)
        assertEquals(listOf("Anual ${dinero(5000)}"), marzo.sueltos)
        assertEquals(1f, marzo.lleno)
        assertEquals(1000f / 6000, p.meses[0].lleno)
        assertTrue(p.meses.filterIndexed { i, _ -> i != 2 }.all { it.sueltos.isEmpty() })
    }

    @Test fun loQueQuedaDeEsteMesVaAparte() {
        val p = previsionDe(listOf(sub("Fin", 700, "2026-01-28")), hoy)!!
        assertEquals("Lo que queda de diciembre: ${dinero(700)}", p.resto)
        assertEquals(dinero(8400), p.total)
    }

    @Test fun niPausadasNiCanceladas() {
        val s = sub("Parada", 1000, "2026-01-10")
        assertNull(previsionDe(listOf(situar(s, Situacion.PAUSADA, hoy), situar(s, Situacion.CANCELADA, hoy)), hoy))
        assertNull(previsionDe(emptyList(), hoy))
    }

    @Test fun laPruebaGratisCuentaYSeAvisa() {
        val p = previsionDe(listOf(sub("Prueba", 1399, "2027-02-04", tipo = Tipo.PRUEBA)), hoy)!!
        assertEquals("nada en enero", dinero(0), p.meses[0].total)
        assertEquals(dinero(1399), p.meses[1].total)
        assertTrue(p.conPruebas)
    }

    @Test fun unPagoUnicoYaHechoNoVuelve() {
        assertNull(previsionDe(listOf(sub("Unico", 8900, "2026-01-10", "3y", Tipo.UNICO)), hoy))
    }

    @Test fun loMarcadoComoPagadoPorAdelantadoNoCuenta() {
        val s = marcar(sub("Mensual", 1000, "2026-01-10"), LocalDate.parse("2027-01-10"), Estado.PAGADO)
        assertEquals(dinero(11000), previsionDe(listOf(s), hoy)!!.total)
    }
}
