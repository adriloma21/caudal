package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.patrimonio.Cifrador
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lo que queda al cerrar la app es lo que haya en la caja. */
private class Cajon : Caja {
    private val cosas = LinkedHashMap<String, String>()
    override fun leer(clave: String) = cosas[clave]
    override fun escribir(clave: String, valor: String?): Boolean { if (valor == null) cosas.remove(clave) else cosas[clave] = valor; return true }
}

/** Todo en el acto y en el mismo hilo. */
private class AparatoEnElActo(override val caja: Caja, private val cifra: Cifrador) : Aparato {
    override val prueba = false
    override val version = "0"
    override fun cifrador(nombre: String) = cifra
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

/** El ojo de Patrimonio, de una vez que se abre la app a la siguiente. */
class PatrimonioOjoTest {
    private val caja = Cajon(); private val cifrador = CifradorDePrueba()
    private fun abrirLaApp(): ModeloPatrimonio {
        val m = Modelo(AparatoEnElActo(caja, cifrador), CoroutineScope(Dispatchers.Unconfined))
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
