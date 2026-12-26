package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Habitual
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.cobros.Rapida
import com.suscripciones.calendario.cobros.borradorDe
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VariasTest {
    private val hoy = LocalDate.of(2026, 12, 26)
    private val musica = Inicio("Música", Categoria.MUSICA, Aspecto(dibujo = "music"))

    @Test fun conImporteYDiaBasta() {
        val b = borradorDe(Rapida(musica, "10,99", dia = hoy.plusDays(3)), hoy)!!
        assertEquals("Música", b.nombre); assertEquals(1099L, b.centimos); assertEquals("month", b.cada.texto)
        assertEquals(hoy.plusDays(3), b.dia); assertEquals(Categoria.MUSICA, b.categoria); assertEquals(1, b.aviso)
    }
    @Test fun puedeSerDeOtroPeriodo() = assertEquals("year", borradorDe(Rapida(musica, "99", Habitual.ANO, hoy), hoy)!!.cada.texto)
    @Test fun sinImporteNoSeGuarda() {
        assertNull(borradorDe(Rapida(musica, "", dia = hoy), hoy))
        assertNull(borradorDe(Rapida(musica, "abc", dia = hoy), hoy))
    }
}

/** En el buscador, delante solo van las escritas a mano: las demás ya están en su sitio. */
class PropiasTest {
    @Test fun soloLasEscritasAMano() {
        val servicios = com.suscripciones.calendario.ui.buscarServicios("")
        val mia = Inicio("Clases de cerámica", Categoria.OTROS, Aspecto(dibujo = "card"))
        // los genéricos (Gimnasio, Internet) tampoco tienen marca, y salían dos veces
        assertEquals(listOf(mia), com.suscripciones.calendario.pantallas.propiasDe(servicios.take(3) + mia))
    }
}
