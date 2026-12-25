package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** Lo que se guarda de nuevo en la 4.0, y que lo de antes se sigue escribiendo igual. */
class PatrimonioNovedadesTest {
    private val hoy = LocalDate.of(2026, 12, 25)
    private val btc = Activo("b", "Bitcoin", Clase.CRIPTO, Fuente.COINGECKO, "bitcoin", operaciones = listOf(Operacion("c", hoy.minusDays(9), Movimiento.COMPRA, BigDecimal("1"), BigDecimal("10"))))

    @Test fun idaYVuelta() {
        val a = btc.copy(
            dividendos = listOf(Dividendo("d", hoy, 1234, 234)), mudanzas = listOf(Mudanza("m", hoy, BigDecimal("0.5"), Lugar("bitvavo"), Lugar("otraWallet", "Mía"), BigDecimal("0.001"))),
            plan = Plan(10_000, 5, hoy, hoy.minusMonths(1)), objetivo = 40,
        )
        val p = Patrimonio(listOf(a), listOf(Cuenta("x", "bbva", null, 100, hoy, BigDecimal("2.5"), listOf(Saldo(hoy.minusDays(3), 90)))), Meta(5_000_000, hoy.plusYears(2), "Casa"))
        val texto = escribirPatrimonio(p)
        assertTrue(texto.startsWith("{\"format\":5")); assertEquals(p, leerPatrimonio(texto))
    }

    @Test fun sinNadaNuevoSeEscribeComoAntes() {
        val texto = escribirPatrimonio(Patrimonio(listOf(btc)))
        assertTrue(texto.startsWith("{\"format\":1")); assertFalse("dividends" in texto || "goal" in texto)
    }

    @Test fun elSaldoDeOtroDiaSeConserva() {
        val vieja = conSaldo(null, "x", "bbva", null, 100, null, hoy.minusDays(2)); assertTrue(vieja.antes.isEmpty())
        val hoyMismo = conSaldo(vieja, "x", "bbva", null, 150, null, hoy)
        assertEquals(listOf(Saldo(hoy.minusDays(2), 100)), hoyMismo.antes)
        assertEquals("corregirlo el mismo día no añade otro", hoyMismo.antes, conSaldo(hoyMismo, "x", "bbva", null, 160, null, hoy).antes)
    }
}
