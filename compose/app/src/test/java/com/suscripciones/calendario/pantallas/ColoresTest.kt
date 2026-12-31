package com.suscripciones.calendario.pantallas

import androidx.compose.ui.graphics.Color
import com.suscripciones.calendario.pantallas.patrimonio.*
import com.suscripciones.calendario.patrimonio.*
import com.suscripciones.calendario.ui.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColoresTest {
    private fun fondo(id: String, codigo: String? = null) = Activo(id, "Fondo $id", Clase.FONDO, if (codigo != null) Fuente.YAHOO else Fuente.A_MANO, codigo)

    @Test fun elColorVivo() {
        assertEquals(0xFFE50914, masVivo(0xFF0D0D0D, 0xFFE50914)); assertEquals(0xFF0070D1, masVivo(0xFF0070D1, 0xFFFFFFFF))
        assertNull(masVivo(0xFF181717, 0xFFFFFFFF)); assertNull(masVivo(0xFF2A2826))
    }
    /** Encima de cualquier marca, y de blanco o casi negro, se tiene que poder leer texto pequeño. */
    @Test fun todoSeLee() {
        val fondos = MARCAS.values.mapNotNull { masVivo(it.fondo, it.tinta) }.map { Color(it) } + (0..255).map { Color(it, it, it) }
        for (f in fondos) assertTrue("$f: ${contraste(tintaSobre(f), f)}", contraste(tintaSobre(f), f) >= 4.49f)
    }

    @Test fun cadaInversionTieneSiempreElMismoColor() {
        assertEquals(colorDe(fondo("a", "IWDA.AS")), colorDe(fondo("b", "IWDA.AS").copy(nombre = "Otro")))
        assertEquals("el mismo al buscarla que ya apuntada", colorDe(fondo("a", "IWDA.AS")), colorDe(Hallazgo("x", Clase.FONDO, Clave(Fuente.YAHOO, "IWDA.AS"))))
        assertEquals(Color(0xFFF7931A), colorDe(Activo("a", "Bitcoin", Clase.CRIPTO, Fuente.COINGECKO, "bitcoin"))); assertEquals(Color(0xFFF7931A), colorDe(Activo("a", "Mis bitcoins", Clase.CRIPTO, Fuente.A_MANO, sigla = "btc")))
        assertTrue("no salen casi todas iguales", (1..60).map { colorDe(fondo("id$it")) }.toSet().size >= 12)
    }
    @Test fun losColoresSeVenEnLosDosTemas() {
        for (c in VARIADOS) for (f in listOf(CLARA.fondo, OSCURA.fondo)) assertTrue("$c ${contraste(c, f)}", contraste(c, f) >= 3f)
        for ((nombre, _, c) in CONOCIDAS) for (f in listOf(CLARA.fondo, OSCURA.fondo)) assertTrue("$nombre ${contraste(Color(c), f)}", contraste(Color(c), f) >= 2.2f)
        for (c in VARIADOS + CONOCIDAS.map { Color(it.third) }) assertTrue("$c", contraste(tintaSobre(c), c) >= 4.5f)
    }
    @Test fun losBancosYLosLogosSeVen() {
        for (b in Banco.entries) { assertTrue(b.nombre, b.conLogo || b.iniciales.length == 2); for (p in listOf(CLARA, OSCURA)) { val c = colorDelBanco(b, p.fondo, p.texto); assertTrue(b.nombre, contraste(c, p.fondo) >= 1.3f); assertTrue(b.nombre, contraste(tintaDelBanco(b, c), c) >= if (b == Banco.ING) 3f else 4.5f) } }
        for (l in Logotipo.entries) for (f in listOf(CLARA.fondo, OSCURA.fondo)) assertTrue("$l ${contraste(Color(l.color), f)}", contraste(Color(l.color), f) >= 2.2f)
        for (l in Logotipo.entries) assertTrue("$l", contraste(tintaSobre(Color(l.color)), Color(l.color)) >= 4.5f)
    }
}
