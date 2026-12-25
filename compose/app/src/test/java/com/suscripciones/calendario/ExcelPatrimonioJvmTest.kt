package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/** Lo que necesita una máquina de Java: la web no tiene lector de XML. */
class ExcelPatrimonioJvmTest {
    @Test fun cadaHojaEsXmlValido() {
        val fondo = Activo(
            "f", "Fondo A & <B>", Clase.FONDO, Fuente.A_MANO,
            operaciones = listOf(Operacion("c", LocalDate.of(2026, 1, 10), Movimiento.COMPRA, BigDecimal("10"), BigDecimal("100"), 200)),
        )
        ZipInputStream(libroDelPatrimonio(Patrimonio(listOf(fondo))).inputStream()).use { z ->
            generateSequence { z.nextEntry }.forEach { val xml = String(z.readBytes()); assertTrue(it.name, DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream()).documentElement != null) }
        }
    }
}
