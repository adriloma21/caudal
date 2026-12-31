package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Ajustes
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.fuera.Toque
import com.suscripciones.calendario.patrimonio.Cuenta
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** El móvil pide la llave y contesta lo que se le diga. */
private class MovilQueContesta(var respuesta: Respuesta, private val otro: Movil = MovilQueAbre()) : Movil by otro {
    var veces = 0
    override fun pedirLlave(titulo: String, alResponder: (Respuesta) -> Unit) { veces++; alResponder(respuesta) }
}

/** Lo que no se puede hacer sin la huella o el PIN. */
class BloqueoDeAppTest {
    private val hoy = LocalDate.now()
    private fun modelo() = Modelo(AparatoDeSaldos(CajaDeSaldos(), CifradorDePrueba()), CoroutineScope(Dispatchers.Unconfined)).also { it.abrirBoveda() }
    private fun conGimnasio() = modelo().also { m -> m.nueva(Inicio("Mi gimnasio", Categoria.DEPORTE, Aspecto(dibujo = "dumbbell"))); m.escribir(m.formulario!!.copy(importe = "30")); m.guardarFormulario(); m.cerrada() }

    @Test fun pagadoConLaAppBloqueadaEsperaALaLlave() {
        val m = conGimnasio(); val id = m.datos.subs.single().id; val movil = MovilQueContesta(Respuesta.NO)
        m.cambiar { it.copy(ajustes = Ajustes(bloqueo = true)) }; assertTrue(m.tapada)
        val antes = m.datos
        m.atender(Toque(id, hoy, 7)); m.desbloquear(movil); assertEquals(antes, m.datos)
        movil.respuesta = Respuesta.SI; m.desbloquear(movil); assertFalse(m.tapada)
        assertEquals(Estado.PAGADO, m.datos.subs.single().marcas[hoy])
    }

    @Test fun pagadoSinBloqueoSeApuntaAlMomento() {
        val m = conGimnasio(); m.atender(Toque(m.datos.subs.single().id, hoy, 7))
        assertEquals(Estado.PAGADO, m.datos.subs.single().marcas[hoy])
    }

    @Test fun laContrasenaDeLaCopiaPideLaLlaveSiHayPatrimonio() {
        val m = modelo(); val movil = MovilQueContesta(Respuesta.NO)
        m.abrirContrasena(movil); assertEquals("sin nada que proteger no pregunta", 0, movil.veces); assertEquals(Abierta.Contrasena, m.abierta)
        m.cerrar(); m.cerrada(); assertNull(m.abierta)
        m.patrimonio!!.guardar { it.copy(cuentas = listOf(Cuenta("a", "ing", null, 100_00, hoy))) }
        m.abrirContrasena(movil); assertEquals(1, movil.veces); assertNull(m.abierta)
        movil.respuesta = Respuesta.SI; m.abrirContrasena(movil); assertEquals(Abierta.Contrasena, m.abierta)
    }

    @Test fun loAbiertoDesdeUnApartadoDeAjustesVuelveAEl() {
        val m = modelo(); m.abrir(Abierta.DeAjustes.DRIVE); m.abrirContrasena(MovilQueContesta(Respuesta.SI))
        assertEquals(listOf(Abierta.DeAjustes.DRIVE, Abierta.Contrasena), m.pila)
        m.cerrar(); m.cerrada(); assertEquals(Abierta.DeAjustes.DRIVE, m.abierta)
        m.verVersiones(MovilQueContesta(Respuesta.SI)); m.cerrar(); m.cerrada(); assertEquals(Abierta.DeAjustes.DRIVE, m.abierta)
        m.cerrar(); m.cerrada(); assertNull(m.abierta)
    }

    @Test fun elAvisoDeLaCopiaLlevaDondeSeArregla() {
        val m = modelo(); m.verCopiaDeDrive()
        assertEquals(Pestana.AJUSTES, m.pestana); assertEquals(Abierta.DeAjustes.DRIVE, m.abierta)
    }
}
