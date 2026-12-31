package com.suscripciones.calendario

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** El ojo de Patrimonio, de una vez que se abre la app a la siguiente. */
class PatrimonioOjoTest {
    private val caja = CajaFalsa(); private val cifrador = CifradorDePrueba()
    private fun abrirLaApp(): ModeloPatrimonio {
        val m = modeloFalso(AparatoFalso(caja, cifrador))
        m.abrirBoveda()
        return m.patrimonio!!
    }

    @Test fun laPrimeraVezSeVen() = assertFalse(abrirLaApp().tapado)

    @Test fun loTapadoSigueTapadoAlVolverAEntrar() {
        abrirLaApp().tapar(true)
        assertTrue(abrirLaApp().tapado)
    }

    @Test fun alVolverAMostrarTambienSeRecuerda() {
        abrirLaApp().tapar(true)
        abrirLaApp().tapar(false)
        assertFalse(abrirLaApp().tapado)
    }
}
