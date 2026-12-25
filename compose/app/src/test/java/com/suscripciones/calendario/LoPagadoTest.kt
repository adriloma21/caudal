package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class LoPagadoTest {
    private val hoy = LocalDate.parse("2026-12-25")
    private fun dia(texto: String) = LocalDate.parse(texto)
    private fun una(desde: String, centimos: Long = 1000, cada: String = "month", tipo: Tipo = Tipo.RENUEVA) =
        Suscripcion("x", "Prueba", Aspecto(), listOf(Tramo(dia(desde), dia(desde), Periodo.de(cada), centimos, tipo)))

    @Test fun sumaLoCobradoYDiceDesdeCuando() {
        val g = loPagadoDe(una("2026-10-01"), hoy)
        assertEquals(dinero(3000), g.total)
        assertEquals("En 3 pagos, desde el 1 de octubre", g.detalle)
        assertEquals("Si la das de baja, te ahorras ${dinero(12000)} al año.", g.ahorro)
    }

    @Test fun deOtroAnoSeDiceElAno() = assertEquals("En 14 pagos, desde el 1 de noviembre de 2025", loPagadoDe(una("2025-11-01"), hoy).detalle)

    @Test fun niFallidosNiElDeHoySinConfirmar() {
        val s = una("2026-10-25")
        assertEquals(dinero(2000), loPagadoDe(s, hoy).total)
        assertEquals(dinero(3000), loPagadoDe(marcar(s, hoy, Estado.PAGADO), hoy).total)
        val sinPrimero = loPagadoDe(marcar(s, dia("2026-10-25"), Estado.FALLIDO), hoy)
        assertEquals("Un pago, el 25 de noviembre", sinPrimero.detalle)
    }

    @Test fun elPagadoPorAdelantadoCuenta() {
        val s = marcar(una("2026-12-31"), dia("2026-12-31"), Estado.PAGADO)
        assertEquals("Un pago, el 31 de diciembre", loPagadoDe(s, hoy).detalle)
    }

    @Test fun sinPagosTodavia() {
        val g = loPagadoDe(una("2027-01-10"), hoy)
        assertNull(g.total)
        assertEquals("Todavía no hay ningún pago apuntado.", g.detalle)
    }

    @Test fun cuentaLosPreciosDeCadaEpocaYAhorraElDeAhora() {
        val s = una("2026-10-01").let { it.copy(tramos = it.tramos + it.tramo.copy(desde = dia("2026-12-01"), centimos = 1500)) }
        val g = loPagadoDe(s, hoy)
        assertEquals(dinero(3500), g.total)
        assertEquals("Si la das de baja, te ahorras ${dinero(18000)} al año.", g.ahorro)
    }

    @Test fun enPausaOCanceladaNoHayNadaQueAhorrar() {
        for (s in listOf(Situacion.PAUSADA, Situacion.CANCELADA)) assertNull(loPagadoDe(situar(una("2026-10-01"), s, hoy), hoy).ahorro)
    }

    @Test fun unPagoUnicoNoSeRenueva() = assertNull(loPagadoDe(una("2026-10-01", cada = "year", tipo = Tipo.UNICO), hoy).ahorro)

    @Test fun enPruebaElAhorroEsAntesDelPrimerCobro() =
        assertEquals("Si la cancelas antes del primer cobro, te ahorras ${dinero(12000)} al año.", loPagadoDe(una("2027-01-10", tipo = Tipo.PRUEBA), hoy).ahorro)

    @Test fun cadaVariosAnosEsDeMedia() =
        assertEquals("Si la das de baja, te ahorras ${dinero(3333)} al año de media.", loPagadoDe(una("2026-10-01", centimos = 10000, cada = "3y"), hoy).ahorro)

    @Test fun enOtraMonedaEsAproximado() {
        val s = una("2026-10-01").let { it.copy(tramos = listOf(it.tramo.copy(divisa = Divisa("USD", 1100, cambio = 1.1, dia = hoy)))) }
        assertEquals("Si la das de baja, te ahorras unos ${dinero(12000)} al año.", loPagadoDe(s, hoy).ahorro)
    }
}
