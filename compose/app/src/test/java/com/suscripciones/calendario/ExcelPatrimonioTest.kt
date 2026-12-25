package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

class ExcelPatrimonioTest {
    private val enero = LocalDate.of(2026, 1, 10); private val marzo = LocalDate.of(2026, 3, 5); private val mayo = LocalDate.of(2026, 5, 20)
    private fun n(t: String) = BigDecimal(t)
    private val fondo = Activo(
        "f", "Fondo A & <B>", Clase.FONDO, Fuente.A_MANO, isin = "IE00B4L5Y983",
        operaciones = listOf(
            Operacion("c", enero, Movimiento.COMPRA, n("10"), n("100"), 200),
            Operacion("v", marzo, Movimiento.VENTA, n("4"), n("120"), 100),
            Operacion("t", mayo, Movimiento.SALIDA, n("2"), n("110")),
        ),
        dividendos = listOf(Dividendo("d", marzo, 810, 190)),
    )
    private val otro = Activo("o", "Fondo C", Clase.FONDO, Fuente.A_MANO, operaciones = listOf(Operacion("t", mayo, Movimiento.ENTRADA, n("5"), n("44"))))
    private val cripto = Activo("x", "Bitcoin", Clase.CRIPTO, Fuente.A_MANO, operaciones = listOf(Operacion("b", marzo, Movimiento.COMPRA, n("0.00125000"), n("61200.5"), lugar = Lugar("ledger"))))
    private val hojas = hojasDelPatrimonio(Patrimonio(listOf(fondo, otro, cripto)))

    @Test fun lasTresHojas() = assertEquals(listOf("Compras y ventas", "Ganado al vender", "Dividendos"), hojas.map { it.nombre })

    @Test fun movimientos() {
        val filas = hojas[0].filas
        assertEquals(hojas[0].columnas.size, filas[0].size)
        // lo más reciente arriba
        assertEquals(listOf(mayo, mayo, marzo, marzo, enero), filas.map { it[0] })
        assertEquals(listOf("Traspaso a Fondo C", "Traspaso desde Fondo A & <B>", "Compra", "Venta", "Compra"), filas.map { it[3] })
        assertEquals(listOf(enero, "Fondo A & <B>", "Fondo", "Compra", n("10"), n("100"), 200L, 100_200L, null, "IE00B4L5Y983"), filas[4])
        // en una venta, la comisión se resta de lo cobrado
        assertEquals(47_900L, filas[3][7])
        assertEquals("Ledger", filas[2][8])
    }

    @Test fun ganadoAlVender() = assertEquals(listOf(listOf(marzo, "Fondo A & <B>", n("4"), 47_900L, 40_080L, 7_820L, "IE00B4L5Y983")), hojas[1].filas.map { f -> f.map { if (it is BigDecimal) it.stripTrailingZeros() else it } })

    @Test fun dividendos() = assertEquals(listOf(listOf(marzo, "Fondo A & <B>", 810L, 190L, 1_000L, "IE00B4L5Y983")), hojas[2].filas)

    @Test fun elArchivoSeAbre() {
        val dentro = LinkedHashMap<String, String>()
        ZipInputStream(libroDelPatrimonio(Patrimonio(listOf(fondo, otro, cripto))).inputStream()).use { z -> generateSequence { z.nextEntry }.forEach { dentro[it.name] = String(z.readBytes()) } }
        for ((nombre, xml) in dentro) DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xml.byteInputStream()).also { assertTrue(nombre, it.documentElement != null) }
        val primera = dentro.getValue("xl/worksheets/sheet1.xml")
        // las cantidades de una cripto van enteras, como número y sin ceros de más
        assertTrue(primera.contains("<v>0.00125</v>")); assertTrue(primera.contains("<v>61200.5</v>"))
        assertTrue(primera.contains("Fondo A &amp; &lt;B&gt;"))
    }

    @Test fun nadaQueExportar() {
        assertFalse(hayQueExportar(Patrimonio(cuentas = listOf(Cuenta("b", "bbva", null, 100, enero)))))
        assertTrue(hayQueExportar(Patrimonio(listOf(fondo))))
    }
}
