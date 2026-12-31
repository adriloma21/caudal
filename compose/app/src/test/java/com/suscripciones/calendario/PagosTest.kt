package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Periodo
import com.suscripciones.calendario.cobros.Persona
import com.suscripciones.calendario.cobros.Reparto
import com.suscripciones.calendario.cobros.Situacion
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.Tipo
import com.suscripciones.calendario.cobros.Tramo
import com.suscripciones.calendario.cobros.crear
import com.suscripciones.calendario.cobros.editar
import com.suscripciones.calendario.cobros.formasDePago
import com.suscripciones.calendario.cobros.formularioDe
import com.suscripciones.calendario.cobros.marcar
import com.suscripciones.calendario.cobros.salidas
import com.suscripciones.calendario.cobros.situar
import com.suscripciones.calendario.cobros.vistaDe
import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.objetoDe
import com.suscripciones.calendario.datos.leerJson
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

private val HOY = LocalDate.of(2026, 3, 10)

private fun sub(nombre: String, centimos: Long, ancla: String, pago: String? = null, cada: String = "month", tipo: Tipo = Tipo.RENUEVA, reparto: Reparto? = null) =
    LocalDate.parse(ancla).let { Suscripcion(nombre, nombre, Aspecto(), listOf(Tramo(it, it, Periodo.de(cada), centimos, tipo, reparto)), pago = pago) }

/** De qué tarjeta o cuenta sale cada suscripción. */
class PagosTest {
    @Test fun seGuardaYSeVuelveALeer() {
        val s = sub("Netflix", 999, "2026-01-05", "Visa")
        assertEquals("Visa", leerJson<Suscripcion>(objetoDe(s))!!.pago)
    }

    @Test fun loGuardadoAntesSeAbreSinElla() {
        val viejo = """{"id":"a","name":"A","category":"other","look":{"color":"#000000"},"remind":null,"terms":[{"from":"2026-01-01","anchor":"2026-01-01","every":"month","cents":100}],"gaps":[],"marks":{}}"""
        val s = leerJson<Suscripcion>(analizar(viejo)!!)
        assertNotNull(s); assertNull(s!!.pago)
        assertEquals(false, "paidWith" in objetoDe(s).keys)
    }

    @Test fun seEscribeEnElFormularioYSeConservaAlEditar() {
        val s = sub("Netflix", 999, "2026-01-05", "Visa")
        val f = formularioDe(s, false, HOY)
        assertEquals("Visa", f.pago)
        val b = vistaDe(f.copy(pago = "  Cuenta nómina "), emptyList(), null, null, HOY).borrador!!
        assertEquals("Cuenta nómina", editar(s, b, HOY).pago)
        assertEquals("Cuenta nómina", crear("x", b).pago)
        assertNull(editar(s, vistaDe(f.copy(pago = " "), emptyList(), null, null, HOY).borrador!!, HOY).pago)
    }

    @Test fun losNombresSeReutilizanSinRepetirse() {
        val subs = listOf(sub("A", 1, "2026-01-01", "visa"), sub("B", 1, "2026-01-01", "Visa"), sub("C", 1, "2026-01-01", "Visa"), sub("D", 1, "2026-01-01", "Nómina"), sub("E", 1, "2026-01-01"))
        assertEquals(listOf("Nómina", "Visa"), formasDePago(subs + situar(sub("F", 1, "2026-01-01", "Antigua"), Situacion.CANCELADA, HOY), HOY))
    }

    @Test fun sumaLoQueSaleDeCadaUnaEnTreintaDias() {
        val r = salidas(listOf(
            sub("Gimnasio", 3000, "2026-01-15", "Visa"), sub("Música", 1100, "2026-01-10", "visa"),
            sub("Luz", 5000, "2026-01-20", "Nómina"), sub("Seguro", 30000, "2025-09-01", "Nómina", "year"),
            sub("Nube", 299, "2026-01-12"),
        ), HOY)
        assertEquals(listOf("Nómina", "Visa", null), r.map { it.nombre })
        assertEquals(listOf(5000L, 4100L, 299L), r.map { it.total })
        // primero lo que antes sale; lo que no cae en estos días se enseña igual, porque también hay que cambiarlo
        assertEquals(listOf("Música", "Gimnasio"), r[1].lineas.map { it.sub.nombre })
        assertEquals(listOf("Luz", "Seguro"), r[0].lineas.map { it.sub.nombre })
        assertEquals(0L, r[0].lineas[1].centimos)
        assertEquals(LocalDate.of(2026, 9, 1), r[0].lineas[1].dia)
    }

    @Test fun sonTreintaDiasContandoHoy() {
        // del 10 de marzo al 8 de abril
        val r = salidas(listOf(sub("Dentro", 100, "2026-04-08", "A"), sub("Fuera", 200, "2026-04-09", "A"), sub("Semanal", 10, "2026-03-10", "A", "week")), HOY)
        assertEquals(100L + 10 * 5, r.single().total)
    }

    @Test fun loYaPagadoNoVuelveASalir() {
        val s = marcar(sub("Hoy", 700, "2026-02-10", "A"), HOY, Estado.PAGADO)
        val r = salidas(listOf(s), HOY).single()
        assertEquals(0L, r.total)
        assertEquals(LocalDate.of(2026, 4, 10), r.lineas.single().dia)
    }

    @Test fun lasQueYaNoSeCobranNoHayQueCambiarlas() {
        val baja = situar(sub("Baja", 500, "2026-01-15", "A"), Situacion.CANCELADA, HOY)
        val gastado = sub("Gastado", 500, "2026-01-15", "A", "year", Tipo.UNICO)
        val pausa = situar(sub("Pausa", 500, "2026-01-15", "A"), Situacion.PAUSADA, HOY)
        val prueba = sub("Prueba", 800, "2026-03-20", "A", tipo = Tipo.PRUEBA)
        val r = salidas(listOf(baja, gastado, pausa, prueba), HOY).single()
        assertEquals(listOf("Prueba", "Pausa"), r.lineas.map { it.sub.nombre })
        assertEquals(800L, r.total)
        assertNull(r.lineas[1].dia)
    }

    @Test fun deLasCompartidasCuentaTuParte() {
        val r = salidas(listOf(sub("Series", 500, "2026-01-15", "A", reparto = Reparto(1499, 3))), HOY).single()
        assertEquals(500L, r.total)
    }

    @Test fun siLaPagasTuSaleElReciboEnteroYSiNoTuParte() {
        fun sale(laPago: Boolean?) = salidas(listOf(sub("Series", 500, "2026-01-15", "A", reparto = Reparto(1499, 3)).copy(laPago = laPago)), HOY).single().total
        assertEquals(1499L, sale(true))
        assertEquals(500L, sale(false))
    }

    @Test fun conGenteApuntadaSaleElReciboEntero() {
        val s = sub("Series", 500, "2026-01-15", "A", reparto = Reparto(1499, 3)).copy(gente = listOf(Persona("Ana", HOY)))
        assertEquals(1499L, salidas(listOf(s), HOY).single().total)
    }
}
