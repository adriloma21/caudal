package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AnoTest {
    private val hoy = LocalDate.parse("2026-12-24")
    private val subs = ejemplo(hoy)
    private fun una(nombre: String) = subs.first { it.nombre == nombre }

    @Test fun docemesesYLoPagado() {
        for (s in subs) {
            val a = anoDe(s, hoy) ?: continue
            assertEquals("EFMAMJJASOND", a.casillas.joinToString("") { it.letra })
            val pagado = pagadoEn(listOf(s), 2026, null, hoy).total
            assertEquals(s.nombre, "Pagado este año: ${dinero(pagado)}", a.titulo)
        }
        assertTrue(anoDe(una("Movistar"), hoy)!!.casillas.any { it.estado == Estado.PAGADO })
    }

    @Test fun elFallidoManda() {
        val s = una("Movistar"); val dia = ultimoCobrado(s, hoy)!!
        val a = anoDe(marcar(s, dia, Estado.FALLIDO), hoy)!!
        assertEquals(Estado.FALLIDO, a.casillas[dia.monthValue - 1].estado)
        assertTrue(a.leido, "Falló: ${nombreMes(dia.month)}" in a.leido)
    }

    @Test fun quePagar() {
        assertNull("la prueba gratis aún no se paga", diaPorPagar(subs.first { enPrueba(it, hoy) }, null, hoy))
        assertNull("falta casi un año", diaPorPagar(una("PlayStation Plus"), null, hoy))
        val s = una("Movistar"); val dia = proximoCobro(s, hoy)!!.dia
        assertEquals(dia, diaPorPagar(s, null, hoy))
        assertEquals("primero lo que falló", LocalDate.parse("2026-12-20"), diaPorPagar(una("ChatGPT"), null, hoy))
        assertEquals(LocalDate.parse("2026-11-01"), diaPorPagar(s, LocalDate.parse("2026-11-01"), hoy))
    }
}
