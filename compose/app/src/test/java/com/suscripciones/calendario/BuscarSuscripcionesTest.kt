package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.listadoDe
import com.suscripciones.calendario.pantallas.filtrar
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class BuscarSuscripcionesTest {
    private val hoy = LocalDate.of(2026, 3, 10)
    private val filas = listadoDe(ejemplo(hoy), hoy, null).let { it.activas + it.caducadas + it.paradas }
    private fun halladas(texto: String) = filtrar(filas, texto).map { it.sub.nombre }

    @Test fun sinNadaEscritoSalenTodas() {
        assertEquals(filas, filtrar(filas, ""))
        assertEquals(filas, filtrar(filas, "   "))
    }

    @Test fun bastaUnTrozoDelNombreSinMirarMayusculas() = assertEquals(listOf("Netflix"), halladas("tFLi"))

    @Test fun noImportanLasTildes() = assertEquals(listOf("Spotify"), halladas("spótífy"))

    @Test fun cadaPalabraCuentaEnCualquierOrden() {
        val premium = filas.first().let { it.copy(sub = it.sub.copy(nombre = "YouTube Premium")) }
        assertEquals(listOf(premium), filtrar(listOf(premium), " premium   you "))
        assertEquals(emptyList<Any>(), filtrar(listOf(premium), "you music"))
    }

    @Test fun loQueNoEstaNoSale() = assertEquals(emptyList<String>(), halladas("zzz"))
}
