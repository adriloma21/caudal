package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Actualizar
import com.suscripciones.calendario.datos.Publicada
import com.suscripciones.calendario.datos.comparar
import com.suscripciones.calendario.datos.leerPublicada
import com.suscripciones.calendario.datos.queHacer
import com.suscripciones.calendario.datos.tocaPreguntarVersion
import com.suscripciones.calendario.fuera.Permiso
import org.junit.Assert.*
import org.junit.Test

/** El aviso de que hay una versión nueva y, solo si se marca, la obligación de instalarla. */
class ActualizarTest {
    private fun texto(ultima: String, minima: String, motivo: String = "") = """{"ultima":"$ultima","minima":"$minima","motivo":"$motivo"}"""
    private fun modelo(a: Aparato) = modeloFalso(a)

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

    @Test fun sePreguntaCadaCuatroHoras() {
        val dia = 86_400_000L; val rato = dia / 6
        assertTrue(tocaPreguntarVersion(null, 5 * dia)); assertFalse(tocaPreguntarVersion("${5 * dia}", 5 * dia + rato - 1)); assertTrue(tocaPreguntarVersion("${5 * dia}", 5 * dia + rato))
        assertTrue("se ha atrasado el reloj", tocaPreguntarVersion("${5 * dia}", 4 * dia)); assertTrue(tocaPreguntarVersion("x", dia))
    }

    @Test fun avisaYSeDejaParaLaSiguiente() {
        val a = AparatoFalso(version = "4.10", publicada = texto("4.11", "4.8")); val m = modelo(a)
        assertEquals(Actualizar.NADA, m.actualizar)
        m.alVolver(Permiso.SI); assertEquals(Actualizar.AVISAR, m.actualizar)
        m.alVolver(Permiso.SI); assertEquals("el mismo día no se repite", 1, a.preguntas)
        m.dejarVersion(); assertEquals(Actualizar.NADA, m.actualizar)
        assertEquals("y al abrirla otra vez tampoco sale", Actualizar.NADA, modelo(AparatoFalso(a.caja, version = "4.10")).actualizar)
    }

    @Test fun sinConexionSigueComoEstabaYVuelveAPreguntar() {
        val a = AparatoFalso(version = "4.10"); val m = modelo(a)
        m.alVolver(Permiso.SI); m.alVolver(Permiso.SI)
        assertEquals(2, a.preguntas); assertEquals(Actualizar.NADA, m.actualizar)
        a.publicada = "<html>"; m.alVolver(Permiso.SI); assertNull(m.publicada)
    }

    @Test fun laObligatoriaSoloDejaGuardarUnaCopia() {
        val a = AparatoFalso(version = "4.10", publicada = texto("4.11", "4.11", "Falla la copia.")); val m = modelo(a)
        m.alVolver(Permiso.SI); assertTrue(m.obligada); assertEquals("Falla la copia.", m.publicada?.motivo)
        m.abrir(Abierta.Hoja.BUSCAR); assertNull(m.abierta)
        m.pestana = Pestana.PATRIMONIO; assertEquals(Pestana.CALENDARIO, m.pestana)
        m.dejarVersion(); assertTrue(m.obligada)
        m.guardarCopiaAntesDeActualizar(); assertEquals(Abierta.Hoja.GUARDAR_COPIA, m.abierta)
        assertNotNull("con el patrimonio ya leído, para que pida la huella si hay algo en él", m.patrimonio)
    }

    @Test fun laObligatoriaSeRecuerdaSinConexionYSeLevantaAlActualizarOAlQuitarla() {
        val caja = CajaFalsa(); modelo(AparatoFalso(caja, version = "4.10", publicada = texto("4.11", "4.11"))).alVolver(Permiso.SI)
        val a = AparatoFalso(caja, version = "4.10"); val m = modelo(a)
        assertTrue(m.obligada); m.alVolver(Permiso.SI); assertTrue(m.obligada); assertEquals("se pregunta aunque ya se haya hecho hoy", 1, a.preguntas)
        assertFalse("la nueva ya vale", modelo(AparatoFalso(caja, version = "4.11")).obligada)
        a.publicada = texto("4.11", "4.8"); m.alVolver(Permiso.SI); assertEquals(Actualizar.AVISAR, m.actualizar)
    }
}
