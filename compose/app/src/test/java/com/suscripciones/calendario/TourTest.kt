package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.pantallas.PARADAS
import com.suscripciones.calendario.patrimonio.Cifrador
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
    private fun Modelo.ir(i: Int) = irEnElTour(i, PARADAS[i].pestana, PARADAS[i].deVerdad)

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

    @Test fun cadaParadaEnSuPestanaYLaUltimaEnLoDeVerdad() {
        val m = modelo(); m.estrenar()
        for (i in 1 until PARADAS.lastIndex) { m.ir(i); assertEquals(PARADAS[i].pestana, m.ejemploAbierto!!.pestana); assertEquals(Pestana.CALENDARIO, m.pestana) }
        m.ir(PARADAS.lastIndex)
        assertNull(m.ejemploAbierto); assertEquals(Pestana.AJUSTES, m.pestana)
        // y atrás vuelve al ejemplo
        m.ir(PARADAS.lastIndex - 1)
        assertEquals(PARADAS[PARADAS.lastIndex - 1].pestana, m.ejemploAbierto!!.pestana)
        m.ir(PARADAS.lastIndex); m.acabarTour()
        assertNull(m.tour); assertEquals(Pestana.CALENDARIO, m.pestana)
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
