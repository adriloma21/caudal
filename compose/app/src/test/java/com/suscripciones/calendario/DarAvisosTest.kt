package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.fuera.Bandeja
import com.suscripciones.calendario.fuera.Toque
import com.suscripciones.calendario.fuera.darAvisos
import com.suscripciones.calendario.patrimonio.*
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Test

/** Los avisos que se dan de verdad, en el móvil y en la web. */
class DarAvisosTest {
    private val dia = LocalDate.of(2026, 12, 20)
    private val caja = CajaFalsa(); private val apuntes = CajaFalsa(); private val cifrador = CifradorDePrueba()
    private val dados = mutableListOf<Toque>(); private val quitados = mutableListOf<Int>(); private var sePagan = 0
    private val bandeja = object : Bandeja {
        override fun dar(id: Int, titulo: String, texto: String, lleva: Toque, sePaga: Boolean) { dados += lleva; if (sePaga) sePagan++ }
        override fun quitar(id: Int) { quitados += id }
    }
    private fun a(hora: Int, d: LocalDate = dia) = d.atTime(hora, 0)
    private fun dar(ahora: LocalDateTime) = darAvisos(caja, cifrador, apuntes, bandeja, ahora)
    /** Se cobra cada mes el 21 y avisa un día antes: el 20 a las diez. */
    private val gimnasio = crear("g", formularioNuevo(Inicio("Gimnasio", Categoria.DEPORTE, Aspecto(dibujo = "dumbbell")), dia).copy(importe = "30", dia = dia.plusDays(1), aviso = 1).let { vistaDe(it, emptyList(), null, null, dia).borrador!! })
    private fun guardar(d: Datos) = assertTrue(Almacen(caja).guardar(d))
    private fun conBanco(del: LocalDate) = Boveda(caja, cifrador).guardar(Patrimonio(cuentas = listOf(Cuenta("a", "ing", null, 100_00, del))))

    @Test fun unCobroSeAvisaUnaSolaVez() {
        guardar(Datos(listOf(gimnasio)))
        assertEquals("aún no toca, y dice cuándo", a(10), dar(a(9))); assertEquals(emptyList<Toque>(), dados)
        dar(a(11)); dar(a(12)); assertEquals(listOf(Toque.UnCobro("g", dia.plusDays(1))), dados); assertEquals(1, sePagan)
    }
    @Test fun sinPermisoNoSeAcumulan() {
        guardar(Datos(listOf(gimnasio))); dar(a(9))
        assertNull(darAvisos(caja, cifrador, apuntes, null, a(11)))
        dar(a(12)); assertEquals("los de mientras no había permiso ya no se dan", emptyList<Toque>(), dados)
    }
    @Test fun losSaldosUnaVezAlMesYSeQuitanAlPonerlosAlDia() {
        guardar(Datos()); conBanco(dia.minusMonths(2))
        assertEquals(a(10, dia.plusMonths(1)), dar(a(11))); dar(a(12)); assertEquals(listOf<Toque>(Toque.Saldos), dados)
        quitados.clear(); conBanco(dia); dar(a(13)); assertTrue(1 in quitados); assertEquals(1, dados.size)
    }
    @Test fun elRepasoNoSeJuntaConLosSaldos() {
        guardar(Datos(listOf(gimnasio.copy(aviso = null)), repasoDesde = dia.minusMonths(6))); conBanco(dia.minusMonths(2))
        assertEquals(a(10, dia.plusDays(3)), dar(a(11))); assertEquals(listOf<Toque>(Toque.Saldos), dados)
        dar(a(11, dia.plusDays(3))); assertEquals(listOf(Toque.Saldos, Toque.Repaso), dados)
    }
}
