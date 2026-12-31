package com.suscripciones.calendario.pantallas

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.comun.propiasDe
import com.suscripciones.calendario.ui.buscarServicios
import org.junit.Assert.assertEquals
import org.junit.Test

/** En el buscador, delante solo van las escritas a mano: las demás ya están en su sitio. */
class PropiasTest {
    @Test fun soloLasEscritasAMano() {
        val servicios = buscarServicios("")
        val mia = Inicio("Clases de cerámica", Categoria.OTROS, Aspecto(dibujo = "card"))
        // los genéricos (Gimnasio, Internet) tampoco tienen marca, y salían dos veces
        assertEquals(listOf(mia), propiasDe(servicios.take(3) + mia))
    }
}
