package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate

class PatrimonioInflacionTest {
    /** Lo que contestó el INE el 2026-12-25. */
    private val delIne = """{"COD":"IPC290750","Nombre":"Nacional. Índice general. Variación anual. ","FK_Unidad":135,"FK_Escala":1,"Data":[{"Fecha":1793487600000,"FK_TipoDato":1,"FK_Periodo":11,"Anyo":2026,"Valor":4.0,"Secreto":false}]}"""

    @Test fun leeElDatoDelIne() = assertEquals(Ipc(4.0, 2026, 11), leerIpc(delIne))

    @Test fun loQueNoSeEntiendeNoVale() {
        for (t in listOf("", "<html>", "[]", "{}", """{"Data":[]}""", delIne.replace("4.0", "null"), delIne.replace("4.0", "400"), delIne.replace("\"FK_Periodo\":11", "\"FK_Periodo\":13")))
            assertNull(t, leerIpc(t))
    }

    @Test fun pedirNoFallaSinRed(): Unit = runBlocking<Unit> {
        var pedida = ""
        assertEquals(Ipc(4.0, 2026, 11), pedirIpc { pedida = it; Consulta(200, delIne) })
        assertTrue(pedida, pedida.startsWith("https://servicios.ine.es/"))
        assertNull(pedirIpc { Consulta(500, "") })
        assertNull(pedirIpc { throw IOException("sin red") })
    }

    @Test fun loQueSePuedeComprar() {
        // 10.000 € con los precios subiendo un 4 %
        assertEquals(961_538L, compraDentroDe(1_000_000, 4.0))
        assertEquals(1_040_000L, haraFalta(1_000_000, 4.0))
        assertEquals(821_927L, compraDentroDe(1_000_000, 4.0, 5))
        assertEquals(675_564L, compraDentroDe(1_000_000, 4.0, 10))
        assertEquals(1_000_000L, compraDentroDe(1_000_000, 0.0, 10))
        assertEquals(1_010_101L, compraDentroDe(1_000_000, -1.0))
    }

    @Test fun loQuePaganLasCuentas() {
        fun cuenta(id: String, saldo: Long, tae: String?) = Cuenta(id, null, id, saldo, LocalDate.parse("2026-12-25"), tae?.let(::BigDecimal))
        assertEquals(20_200L, interesAlAno(listOf(cuenta("a", 1_000_000, "2.02"), cuenta("b", 500_000, null))))
        assertEquals(0L, interesAlAno(emptyList()))
    }

    @Test fun laInflacionEscritaAMano() {
        assertEquals(3.5, leerInflacion(" 3,5 % ")!!, 0.0)
        assertEquals(-0.3, leerInflacion("-0.3")!!, 0.0)
        for (t in listOf("", "abc", "100", "3,5,1", "-60")) assertNull(t, leerInflacion(t))
    }
}
