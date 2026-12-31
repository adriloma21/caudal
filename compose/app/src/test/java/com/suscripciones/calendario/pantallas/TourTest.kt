package com.suscripciones.calendario.pantallas

import com.suscripciones.calendario.*
import com.suscripciones.calendario.comun.Capitulo
import com.suscripciones.calendario.comun.PARADAS
import com.suscripciones.calendario.comun.siguienteCapitulo
import com.suscripciones.calendario.patrimonio.Apartado
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** El tour sale solo la primera vez, se enseña sobre el ejemplo y no deja nada tocado. */
class TourTest {
    private val aparato = AparatoFalso()
    private fun modelo() = modeloFalso(aparato)
    private fun primeraDe(c: Capitulo) = PARADAS.indexOfFirst { it.capitulo == c }

    @Test fun saleSoloSinNadaGuardado() {
        val m = modelo(); m.estrenar()
        assertEquals(0, m.tour); assertNotNull(m.ejemploAbierto)
        assertTrue(aparato.caja.cosas.isEmpty())
    }

    @Test fun quienYaUsaLaAppNoLoVeAlActualizar() {
        aparato.caja.escribir("data", """{"subs":[],"theme":"dark"}""")
        val m = modelo(); m.estrenar()
        assertNull(m.tour); assertNull(m.ejemploAbierto)
    }

    @Test fun tampocoSiSoloTienePatrimonio() {
        aparato.caja.escribir("wealth", "algo")
        val m = modelo(); m.estrenar()
        assertNull(m.tour)
    }

    @Test fun saltadoNoVuelveASalirSolo() {
        modelo().apply { estrenar(); acabarTour() }
        val m = modelo(); m.estrenar()
        assertNull(m.tour); assertNull(m.ejemploAbierto)
    }

    @Test fun dejadoAMediasSaleOtraVez() {
        modelo().apply { estrenar(); irEnElTour(2) }
        val m = modelo(); m.estrenar()
        assertEquals(0, m.tour)
    }

    @Test fun cadaParadaEnSuPestanaYLosAjustesEnLoDeVerdad() {
        val m = modelo(); m.estrenar()
        for (i in 1..PARADAS.lastIndex) {
            val p = PARADAS[i]; m.irEnElTour(i)
            if (p.deVerdad) { assertNull(m.ejemploAbierto); assertEquals(p.pestana, m.pestana) }
            else { assertEquals(p.pestana, m.ejemploAbierto!!.pestana); assertEquals(Pestana.CALENDARIO, m.pestana) }
        }
        // y atrás vuelve al ejemplo
        m.irEnElTour(primeraDe(Capitulo.AJUSTES) - 1)
        assertEquals(Pestana.PATRIMONIO, m.ejemploAbierto!!.pestana)
        m.irEnElTour(PARADAS.lastIndex); m.acabarTour()
        assertNull(m.tour); assertEquals(Pestana.CALENDARIO, m.pestana)
    }

    @Test fun cadaParadaAbreLoSuyoYQuitaLoDeAntes() {
        val m = modelo(); m.estrenar()
        fun abierto(clave: String): Abierta? {
            m.irEnElTour(PARADAS.indexOfFirst { clave in it.senala })
            val visto = m.ejemploAbierto ?: m
            assertTrue(visto.pila.size <= 1)
            return visto.abierta
        }
        assertNull(abierto("calendario"))
        assertEquals("series", (abierto("ficha-acciones") as Abierta.Detalle).id)
        assertEquals(Abierta.Hoja.BUSCAR, abierto("varias"))
        assertTrue(abierto("precio") is Abierta.Rellenar)
        assertNull(abierto("cuotas"))
        assertEquals(Abierta.Hoja.ESTADISTICAS, abierto("pagado"))
        assertEquals(Abierta.Hoja.TOPE, abierto("tope"))
        assertEquals(Abierta.Hoja.PAGOS, abierto("pagos"))
        assertNull(abierto("patrimonio"))
        for ((clave, hoja) in listOf("inversion" to HojaPatrimonio.Inversion("e1"), "reparto" to HojaPatrimonio.Objetivo, "proyeccion" to HojaPatrimonio.Proyeccion, "comparar" to HojaPatrimonio.Comparar, "inflacion" to HojaPatrimonio.Inflacion))
            assertEquals(Abierta.DePatrimonio(hoja), abierto(clave))
        // la inversión que se enseña está en el ejemplo
        assertTrue(m.ejemploAbierto!!.patrimonio!!.patrimonio.activos.any { it.id == "e1" })
        assertNull(abierto("avisos"))
    }

    @Test fun saltarUnApartadoVaAlPrincipioDelSiguiente() {
        for (c in Capitulo.entries) {
            val siguiente = siguienteCapitulo(primeraDe(c))
            if (c == Capitulo.entries.last()) assertNull(siguiente)
            else assertEquals(primeraDe(Capitulo.entries[c.ordinal + 1]), siguiente)
        }
        // los apartados van seguidos, sin mezclarse
        val orden = PARADAS.drop(1).map { it.capitulo!! }
        assertEquals(orden.sorted(), orden)
    }

    @Test fun repetidoDesdeAjustesAcabaEnAjustes() {
        aparato.caja.escribir("data", """{"subs":[]}""")
        val m = modelo(); m.pestana = Pestana.AJUSTES; m.empezarTour()
        assertEquals(0, m.tour); m.irEnElTour(3); m.acabarTour()
        assertEquals(Pestana.AJUSTES, m.pestana); assertNull(m.ejemploAbierto)
    }

    @Test fun conElEjemploYaAbiertoEmpiezaDeNuevo() {
        val m = modelo(); m.verEjemplo(); val antes = m.ejemploAbierto
        m.empezarTour()
        assertTrue(m.ejemploAbierto !== antes); assertEquals(Pestana.CALENDARIO, m.ejemploAbierto!!.pestana)
    }

    @Test fun elTourEnsenaLasDeudas() {
        assertTrue(PARADAS.any { "deudas" in it.senala && it.dentro == Apartado.TENGO })
    }
}
