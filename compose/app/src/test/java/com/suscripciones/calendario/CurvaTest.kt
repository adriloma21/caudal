package com.suscripciones.calendario

import com.suscripciones.calendario.calendario.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurvaTest {
    private val gris = Tono(.5f, .5f, .5f)
    private val luces = Luces(Tono(1f, 1f, 1f), gris, Tono(0f, 0f, 0f), 1f, 1f)

    @Test fun sinLevantarEstaPlanaYSinSombra() {
        val h = Hoja(350f, 392f); h.curvar(0f, -.24f, 0f, luces)
        // la última fila cae en el margen, más allá de la esquina, y ya empieza a curvarse
        for (i in 0 until h.anverso.puntos.size - 4) assertEquals(h.anverso.origen[i], h.anverso.puntos[i], .5f)
        assertEquals(-1, h.anverso.colores[0])
    }

    @Test fun elPapelNoSeRompeAlDoblarse() {
        for (p in 5..430 step 17) for (s in 0..400) {
            val a = avance(s.toFloat(), p.toFloat()) - avance(s + 1f, p.toFloat()); val z = altura(s.toFloat(), p.toFloat()) - altura(s + 1f, p.toFloat())
            assertTrue("p=$p s=$s", a * a + z * z < 1.01f)
        }
    }

    @Test fun laEsquinaSigueAlDedo() {
        for (d in listOf(10f, 30f, 60f)) { val t = tirar(-d / 3, -d, 392f); assertTrue("$d", avance(0f, t.p) in d..d * 1.5f) }
        assertEquals(0f, tirar(20f, 30f, 392f).p, 0f)
    }

    @Test fun lasDosCarasSeUnenEnElCanto() {
        for (p in listOf(20f, 120f, 300f)) {
            val h = Hoja(350f, 392f); h.curvar(p, -.2f, 0f, luces); val fin = h.anverso.puntos.size - 4
            for (i in 0..3) { assertEquals(h.anverso.puntos[fin + i], h.reverso.puntos[i], .01f); assertEquals(h.anverso.origen[fin + i], h.reverso.origen[i], .01f) }
        }
    }

    @Test fun todaLaHojaTieneSitio() {
        val h = Hoja(350f, 392f)
        for (p in listOf(0f, 60f, 200f, 439f)) { h.curvar(p, -.3f, .5f, luces); assertTrue((h.anverso.puntos + h.reverso.puntos + h.anverso.origen + h.reverso.origen).all { it.isFinite() }) }
    }
}
