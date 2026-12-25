package com.suscripciones.calendario.escritorio

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Aviso
import com.suscripciones.calendario.cobros.Periodo
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.Tramo
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.patrimonio.Cifrador
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Sin Windows: deja los bytes como están, que aquí no se prueba el cifrado. */
object SinCifrar : Cifrador { override fun cifrar(claro: ByteArray) = claro; override fun descifrar(cifrado: ByteArray) = cifrado }

class AvisosTest {
    @get:Rule val temporal = TemporaryFolder()
    private val caja get() = CajaDeArchivos(temporal.root.toPath(), SinCifrar)
    private val dados = mutableListOf<Aviso>()
    private var ahora = LocalDateTime.of(2026, 3, 1, 8, 0)
    private val avisos get() = Avisos(caja, { dados += it }, { ahora })
    private fun guardar() {
        val dia = LocalDate.of(2026, 3, 5)
        val sub = Suscripcion("n", "Netflix", Aspecto("netflix"), listOf(Tramo(dia, dia, Periodo.de("month"), 1299)), aviso = 1)
        Almacen(caja).guardar(Datos(listOf(sub), hora = LocalTime.of(10, 0)))
    }

    @Test fun avisaCuandoTocaYSoloUnaVez() {
        guardar()
        avisos.poner(); assertTrue(dados.isEmpty())
        // el día antes, a la hora elegida
        ahora = LocalDateTime.of(2026, 3, 4, 10, 1)
        avisos.poner(); assertEquals("Mañana se cobra Netflix", dados.single().titulo)
        avisos.poner(); assertEquals(1, dados.size)
    }
    @Test fun loDeAntesDeInstalarNoSeAvisa() {
        guardar(); ahora = LocalDateTime.of(2026, 3, 4, 12, 0)
        avisos.poner(); assertTrue(dados.isEmpty())
    }
    @Test fun conElOrdenadorApagadoElAvisoLlegaAlEncenderlo() {
        guardar(); avisos.poner()
        ahora = LocalDateTime.of(2026, 3, 5, 9, 0)
        avisos.poner(); assertEquals("Hoy se cobra Netflix", dados.single().titulo)
    }
    @Test fun sinDatosNoHaceNada() { avisos.poner(); assertTrue(dados.isEmpty()) }
}
