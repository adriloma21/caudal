package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.pantallas.crearPropia
import com.suscripciones.calendario.patrimonio.Cuenta
import com.suscripciones.calendario.patrimonio.sobraElAvisoDeSaldos
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RevisionTest {
    private val gym = Inicio("Gym", Categoria.OTROS, Aspecto(dibujo = "card"))

    @Test fun crearUnaQueYaEstabaMarcadaNoLaQuita() {
        val pedidas = mutableListOf<Inicio>()
        crearPropia(listOf(gym), gym) { pedidas += it }
        assertEquals(emptyList<Inicio>(), pedidas)
        crearPropia(emptyList(), gym) { pedidas += it }
        assertEquals(listOf(gym), pedidas)
    }

    private val hoy = LocalDate.of(2026, 12, 27)
    private val viejo = listOf(Cuenta("c", null, "Ahorro", 100_00, hoy.minusMonths(2)))

    @Test fun alDecirAhoraNoSeQuitaElAvisoDeLosSaldos() {
        assertFalse(sobraElAvisoDeSaldos(viejo, null, hoy))
        assertTrue(sobraElAvisoDeSaldos(viejo, hoy, hoy))
        assertTrue(sobraElAvisoDeSaldos(emptyList(), null, hoy))
        assertFalse(sobraElAvisoDeSaldos(viejo, hoy.minusMonths(1), hoy))
    }
}
