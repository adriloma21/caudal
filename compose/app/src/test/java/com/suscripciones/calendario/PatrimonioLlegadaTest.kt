package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Cambios
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.patrimonio.*
import java.io.IOException
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class CajaEnMemoria : Caja {
    private val cosas = LinkedHashMap<String, String>()
    override fun leer(clave: String) = cosas[clave]
    override fun escribir(clave: String, valor: String?): Boolean { if (valor == null) cosas.remove(clave) else cosas[clave] = valor; return true }
}

private class AparatoQuieto(override val caja: Caja, private val cifra: Cifrador) : Aparato {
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
    override fun drive(permiso: suspend (caducado: String?) -> String) = throw IllegalStateException("sin Drive")
    override fun alVolverLaRed(hacer: () -> Unit) {}
    override fun notas() = "[]"
    override fun cerrar() {}
}

private class CasaSola : Casa {
    override val hoy: LocalDate = LocalDate.parse("2026-12-24")
    override val cambios: Cambios? = null
    override val cuenta: String? = null
    override val copiaPorRecuperar = false
    override fun recuperarCopia() {}
    override fun alCambiar() {}
    override fun alRestaurar() {}
    override val avisarSaldos = false
    override val saldosAplazados: LocalDate? = null
    override fun aplazarSaldos() {}
    override fun alPonerSaldo() {}
    override fun alMirar() {}
    override fun pedirCambios() {}
    override fun abrir(h: HojaPatrimonio) {}
    override fun cerrar() {}
    override val cerrando = false
    override fun fallo(texto: String) {}
}

/** Los precios, mientras van llegando. */
class PatrimonioLlegadaTest {
    private val uno = Clave(Fuente.YAHOO, "UNO"); private val dos = Clave(Fuente.YAHOO, "DOS")
    private val segundo = CompletableDeferred<Unit>()

    private fun respuesta(precio: Int): Consulta {
        val t = Instant.parse("2026-12-23T12:00:00Z").epochSecond
        return Consulta(200, """{"chart":{"result":[{"meta":{"currency":"EUR","regularMarketPrice":$precio,"regularMarketTime":$t,"exchangeTimezoneName":"Europe/Madrid"},"timestamp":[$t],"indicators":{"quote":[{"close":[$precio]}]}}]}}""")
    }
    private fun activo(c: Clave) = Activo(c.codigo, c.codigo, Clase.ETF, c.fuente, c.codigo)

    @Test fun elPrimeroSeVeSinEsperarAlSegundoYLoBorradoNoVuelve() {
        val red = Mercados({ url -> when { "UNO" in url -> respuesta(10); "DOS" in url -> { segundo.await(); respuesta(20) }; else -> throw IOException("sin red") } })
        val m = ModeloPatrimonio(CasaSola(), Boveda(CajaEnMemoria(), CifradorDePrueba()), LoGuardado(Patrimonio(listOf(activo(uno), activo(dos))), Mercado(), false),
            CoroutineScope(Dispatchers.Unconfined), AparatoQuieto(CajaEnMemoria(), CifradorDePrueba()), red)
        m.actualizar()
        assertEquals(BigDecimal("10"), m.mercado.cotizaciones[uno]!!.precio); assertNull(m.mercado.cotizaciones[dos]); assertTrue(m.actualizando)
        m.borrar(m.patrimonio.activos.first())
        segundo.complete(Unit)
        assertFalse(m.actualizando); assertNull(m.mercado.cotizaciones[uno]); assertNotNull(m.mercado.cotizaciones[dos])
    }
}
