package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.interesAlMes
import com.suscripciones.calendario.patrimonio.leerTae
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal

/** Lo que da al mes una cuenta remunerada. */
class PatrimonioInteresesTest {
    private fun al(saldo: Long, tae: String?) = interesAlMes(saldo, tae?.let(::BigDecimal))

    // La TAE es lo que se gana en un año: el mes es la parte que, doce veces seguidas, da justo eso.
    @Test fun alMesSegunLaTae() {
        assertEquals(517L, al(310_000, "2.02"))
        assertEquals(1668L, al(1_000_000, "2.02"))
        assertEquals(247L, al(100_000, "3"))
    }

    @Test fun sinInteresNoSeDiceNada() {
        assertNull(al(310_000, null)); assertNull(al(310_000, "0")); assertNull(al(0, "2"))
        assertNull("menos de un céntimo", al(100, "2"))
    }

    @Test fun laTaeComoSeEscribe() {
        assertEquals(BigDecimal("2.02"), leerTae("2,02"))
        assertEquals(BigDecimal("2.5"), leerTae(" 2.5 % "))
        assertEquals(BigDecimal("2.277"), leerTae("2,277"))
        assertEquals(BigDecimal("0"), leerTae("0"))
        assertEquals(BigDecimal("20"), leerTae("20"))
    }

    @Test fun loQueNoValeComoTae() {
        for (mal in listOf("", "  ", "%", "abc", "-1", "21", "100", "2,5,1", "2,1234")) assertNull("«$mal»", leerTae(mal))
    }
}
