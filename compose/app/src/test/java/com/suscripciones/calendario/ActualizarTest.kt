package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Actualizar
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.Publicada
import com.suscripciones.calendario.datos.comparar
import com.suscripciones.calendario.datos.leerPublicada
import com.suscripciones.calendario.datos.queHacer
import com.suscripciones.calendario.datos.tocaPreguntarVersion
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.patrimonio.Cifrador
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.*
import org.junit.Test

private class CajaDeVersiones : Caja {
    val cosas = LinkedHashMap<String, String>()
    override fun leer(clave: String) = cosas[clave]
    override fun escribir(clave: String, valor: String?): Boolean { if (valor == null) cosas.remove(clave) else cosas[clave] = valor; return true }
}

private class AparatoDeVersiones(override val version: String, override val caja: CajaDeVersiones = CajaDeVersiones(), var responde: String? = null) : Aparato {
    var preguntas = 0
    override suspend fun versionPublicada(): String? { preguntas++; return responde }
    override val prueba = false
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

/** El aviso de que hay una versión nueva y, solo si se marca, la obligación de instalarla. */
class ActualizarTest {
    private fun texto(ultima: String, minima: String, motivo: String = "") = """{"ultima":"$ultima","minima":"$minima","motivo":"$motivo"}"""
    private fun modelo(a: Aparato) = Modelo(a, CoroutineScope(Dispatchers.Unconfined))

    @Test fun lasVersionesSeComparanNumeroANumero() {
        assertTrue(comparar("4.10", "4.9")!! > 0); assertTrue(comparar("4.8.2", "4.9")!! < 0); assertTrue(comparar("5.0", "4.99")!! > 0)
        assertEquals(0, comparar("4.9", "4.9.0")); assertEquals("una de prueba vale por la suya", 0, comparar("4.10-alpha.1", "4.10"))
        for (mala in listOf("", "4.", "cuatro", "4.x", "-1", "99999999999")) assertNull(mala, comparar(mala, "4.9"))
    }

    @Test fun soloObligaPorDebajoDeLaMinima() {
        val p = Publicada("4.12", "4.10")
        assertEquals(Actualizar.OBLIGAR, queHacer("4.9", p, null)); assertEquals(Actualizar.AVISAR, queHacer("4.10", p, null))
        assertEquals(Actualizar.NADA, queHacer("4.12", p, null)); assertEquals("una sin publicar todavía", Actualizar.NADA, queHacer("4.13", p, null))
        assertEquals(Actualizar.NADA, queHacer("4.9", null, null)); assertEquals(Actualizar.NADA, queHacer("rara", p, null))
    }

    @Test fun ahoraNoValeHastaLaSiguienteYNoLibraDeLaObligatoria() {
        assertEquals(Actualizar.NADA, queHacer("4.10", Publicada("4.11", "4.8"), "4.11"))
        assertEquals(Actualizar.AVISAR, queHacer("4.10", Publicada("4.12", "4.8"), "4.11"))
        assertEquals(Actualizar.OBLIGAR, queHacer("4.10", Publicada("4.11", "4.11"), "4.11"))
    }

    @Test fun unArchivoMalEscritoNoDejaFueraANadie() {
        assertEquals(Publicada("4.11", "4.10", "Falla la copia."), leerPublicada(texto("4.11", "4.10", " Falla la copia. ")))
        assertEquals("sin motivo también vale", Publicada("4.11", "4.8"), leerPublicada("""{"ultima":"4.11","minima":"4.8"}"""))
        for (malo in listOf(null, "", "<html>", "[]", "{}", """{"ultima":"4.11"}""", """{"ultima":4.11,"minima":4.8}""", texto("4.11", "4.12"), texto("4.x", "4.8"))) assertNull("$malo", leerPublicada(malo))
    }

    @Test fun sePreguntaUnaVezAlDia() {
        val dia = 86_400_000L
        assertTrue(tocaPreguntarVersion(null, 5 * dia)); assertFalse(tocaPreguntarVersion("${5 * dia}", 5 * dia + 1000)); assertTrue(tocaPreguntarVersion("${5 * dia}", 6 * dia))
        assertTrue("se ha atrasado el reloj", tocaPreguntarVersion("${5 * dia}", 4 * dia)); assertTrue(tocaPreguntarVersion("x", dia))
    }

    @Test fun avisaYSeDejaParaLaSiguiente() {
        val a = AparatoDeVersiones("4.10", responde = texto("4.11", "4.8")); val m = modelo(a)
        assertEquals(Actualizar.NADA, m.actualizar)
        m.alVolver(Permiso.SI); assertEquals(Actualizar.AVISAR, m.actualizar)
        m.alVolver(Permiso.SI); assertEquals("el mismo día no se repite", 1, a.preguntas)
        m.dejarVersion(); assertEquals(Actualizar.NADA, m.actualizar)
        assertEquals("y al abrirla otra vez tampoco sale", Actualizar.NADA, modelo(AparatoDeVersiones("4.10", a.caja)).actualizar)
    }

    @Test fun sinConexionSigueComoEstabaYVuelveAPreguntar() {
        val a = AparatoDeVersiones("4.10"); val m = modelo(a)
        m.alVolver(Permiso.SI); m.alVolver(Permiso.SI)
        assertEquals(2, a.preguntas); assertEquals(Actualizar.NADA, m.actualizar)
        a.responde = "<html>"; m.alVolver(Permiso.SI); assertNull(m.publicada)
    }

    @Test fun laObligatoriaSoloDejaGuardarUnaCopia() {
        val a = AparatoDeVersiones("4.10", responde = texto("4.11", "4.11", "Falla la copia.")); val m = modelo(a)
        m.alVolver(Permiso.SI); assertTrue(m.obligada); assertEquals("Falla la copia.", m.publicada?.motivo)
        m.abrir(Abierta.Buscar); assertNull(m.abierta)
        m.pestana = Pestana.PATRIMONIO; assertEquals(Pestana.CALENDARIO, m.pestana)
        m.dejarVersion(); assertTrue(m.obligada)
        m.guardarCopiaAntesDeActualizar(); assertEquals(Abierta.GuardarCopia, m.abierta)
        assertNotNull("con el patrimonio ya leído, para que pida la huella si hay algo en él", m.patrimonio)
    }

    @Test fun laObligatoriaSeRecuerdaSinConexionYSeLevantaAlActualizarOAlQuitarla() {
        val caja = CajaDeVersiones(); modelo(AparatoDeVersiones("4.10", caja, texto("4.11", "4.11"))).alVolver(Permiso.SI)
        val a = AparatoDeVersiones("4.10", caja); val m = modelo(a)
        assertTrue(m.obligada); m.alVolver(Permiso.SI); assertTrue(m.obligada); assertEquals("se pregunta aunque ya se haya hecho hoy", 1, a.preguntas)
        assertFalse("la nueva ya vale", modelo(AparatoDeVersiones("4.11", caja)).obligada)
        a.responde = texto("4.11", "4.8"); m.alVolver(Permiso.SI); assertEquals(Actualizar.AVISAR, m.actualizar)
    }
}
