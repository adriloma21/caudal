package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.pantallas.Capitulo
import com.suscripciones.calendario.pantallas.PARADAS
import com.suscripciones.calendario.pantallas.siguienteCapitulo
import com.suscripciones.calendario.patrimonio.Cifrador
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class CajaDelTour : Caja {
    val cosas = LinkedHashMap<String, String>()
    override fun leer(clave: String) = cosas[clave]
    override fun escribir(clave: String, valor: String?): Boolean { if (valor == null) cosas.remove(clave) else cosas[clave] = valor; return true }
}

private class AparatoDelTour : Aparato {
    override val caja = CajaDelTour()
    override val prueba = false
    override val version = "4.3"
    override fun cifrador(nombre: String): Cifrador = CifradorDePrueba()
    override fun enDisco(hacer: () -> Unit) = hacer()
    override val disco: CoroutineContext = Dispatchers.Unconfined
    override fun enPantalla(hacer: () -> Unit) = hacer()
    override val red: CoroutineContext = Dispatchers.Unconfined
    override fun reloj() = 0L
    override fun ponerFuera(): String? = null
    override fun quitarAviso(id: Int) {}
    override fun permisoDrive(correo: String): suspend (caducado: String?) -> String = { "" }
    override fun drive(permiso: suspend (caducado: String?) -> String): Drive = throw IllegalStateException("sin Drive")
    override fun alVolverLaRed(hacer: () -> Unit) {}
    override fun notas() = "[]"
    override fun cerrar() {}
}

/** El tour sale solo la primera vez, se enseña sobre el ejemplo y no deja nada tocado. */
class TourTest {
    private val aparato = AparatoDelTour()
    private fun modelo() = Modelo(aparato, CoroutineScope(Dispatchers.Unconfined))
    private fun Modelo.ir(i: Int) = irEnElTour(i, PARADAS[i].pestana, PARADAS[i].deVerdad, PARADAS[i].abre)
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
        modelo().apply { estrenar(); ir(2) }
        val m = modelo(); m.estrenar()
        assertEquals(0, m.tour)
    }

    @Test fun cadaParadaEnSuPestanaYLosAjustesEnLoDeVerdad() {
        val m = modelo(); m.estrenar()
        for (i in 1..PARADAS.lastIndex) {
            val p = PARADAS[i]; m.ir(i)
            if (p.deVerdad) { assertNull(m.ejemploAbierto); assertEquals(p.pestana, m.pestana) }
            else { assertEquals(p.pestana, m.ejemploAbierto!!.pestana); assertEquals(Pestana.CALENDARIO, m.pestana) }
        }
        // y atrás vuelve al ejemplo
        m.ir(primeraDe(Capitulo.AJUSTES) - 1)
        assertEquals(Pestana.PATRIMONIO, m.ejemploAbierto!!.pestana)
        m.ir(PARADAS.lastIndex); m.acabarTour()
        assertNull(m.tour); assertEquals(Pestana.CALENDARIO, m.pestana)
    }

    @Test fun cadaParadaAbreLoSuyoYQuitaLoDeAntes() {
        val m = modelo(); m.estrenar()
        fun abierto(clave: String): Abierta? {
            m.ir(PARADAS.indexOfFirst { clave in it.senala })
            val visto = m.ejemploAbierto ?: m
            assertTrue(visto.pila.size <= 1)
            return visto.abierta
        }
        assertNull(abierto("calendario"))
        assertEquals("series", (abierto("ficha-acciones") as Abierta.Detalle).id)
        assertEquals(Abierta.Buscar, abierto("varias"))
        assertTrue(abierto("formulario") is Abierta.Rellenar)
        assertNull(abierto("cuotas"))
        assertEquals(Abierta.Estadisticas, abierto("pagado"))
        assertEquals(Abierta.Tope, abierto("tope"))
        assertEquals(Abierta.Pagos, abierto("pagos"))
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
        assertEquals(0, m.tour); m.ir(3); m.acabarTour()
        assertEquals(Pestana.AJUSTES, m.pestana); assertNull(m.ejemploAbierto)
    }

    @Test fun conElEjemploYaAbiertoEmpiezaDeNuevo() {
        val m = modelo(); m.verEjemplo(); val antes = m.ejemploAbierto
        m.empezarTour()
        assertTrue(m.ejemploAbierto !== antes); assertEquals(Pestana.CALENDARIO, m.ejemploAbierto!!.pestana)
    }
}
