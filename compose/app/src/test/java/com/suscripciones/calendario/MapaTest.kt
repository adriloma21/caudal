package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class MapaTest {
    private val hoy = LocalDate.parse("2026-12-24")

    @Test fun sumaLoMismoQueElGastoMensual() {
        val subs = ejemplo(hoy); val g = gastosAlMes(subs, hoy)
        assertEquals(gastoMensual(subs, hoy), Math.round(g.sumOf { it.second }))
        assertEquals("Movistar", g.first().first.nombre)
        assertFalse("la prueba gratis aún no cuesta", g.any { enPrueba(it.first, hoy) })
        assertTrue(gastosAlMes(subs.map { situar(it, Situacion.PAUSADA, hoy) }, hoy).isEmpty())
    }

    @Test fun llenaTodoSinPisarseYSeDejaTocar() {
        val azar = Random(7)
        for (n in 1..40) repeat(20) {
            // de céntimos a cientos de euros, que es donde un mapa se rompe
            val v = List(n) { Math.pow(10.0, azar.nextDouble(1.0, 5.0)) }.sortedDescending(); val alto = altoDelMapa(n)
            for (ancho in listOf(284f, 354f, 464f)) {
                val p = repartir(v, ancho, alto)
                assertEquals((0 until n).toList(), p.map { it.i })
                assertEquals(1f, p.sumOf { it.ancho.toDouble() * it.alto }.toFloat() / (ancho * alto), .001f)
                for (a in p) {
                    assertTrue("$a", a.x > -.1f && a.y > -.1f && a.x + a.ancho < ancho + .1f && a.y + a.alto < alto + .1f)
                    assertTrue("n=$n $a", minOf(a.ancho, a.alto) >= 36f)
                    for (b in p) if (b.i > a.i) assertFalse("$a $b", a.x + a.ancho > b.x + .1f && b.x + b.ancho > a.x + .1f && a.y + a.alto > b.y + .1f && b.y + b.alto > a.y + .1f)
                }
            }
        }
        assertTrue(repartir(emptyList(), 300f, 0f).isEmpty())
    }

    @Test fun masCaraMasGrande() {
        val p = repartir(listOf(50.0, 30.0, 20.0), 300f, 300f); val area = p.map { it.ancho * it.alto / 90000 }
        assertEquals(.5f, area[0], .001f); assertEquals(.3f, area[1], .001f); assertEquals(.2f, area[2], .001f)
    }

    /** Lo que se ve en el móvil: 1040, 299, 219, 139, 66 y 1 €. El oro y Solana salían como Bitcoin, y Bitcoin sin letras. */
    @Test fun unaInversionMenorNuncaSaleMayor() {
        val p = repartir(listOf(104006.0, 29929.0, 21897.0, 13937.0, 6563.0, 124.0), 368f, 376f); val area = p.map { it.ancho * it.alto }
        for (k in 1 until p.size) assertTrue("$k: $area", area[k] < area[k - 1] * .9f)
        assertEquals("todas con nombre e importe", p.size, conLetras(p, 1f))
    }

    @Test fun seLeeDeMayorAMenor() {
        val azar = Random(11)
        for (n in 1..40) repeat(20) {
            val v = List(n) { Math.pow(10.0, azar.nextDouble(1.0, 5.0)) }.sortedDescending()
            for (ancho in listOf(284f, 354f, 464f)) {
                val p = repartir(v, ancho, altoDelMapa(n))
                for ((a, b) in p.zipWithNext()) {
                    assertTrue("n=$n $a $b", b.ancho * b.alto <= a.ancho * a.alto * 1.001f)
                    // el siguiente va a su derecha, en la misma fila, o empieza la fila de debajo
                    assertTrue("n=$n $a $b", if (b.x > .1f) b.y == a.y && b.x > a.x else b.y > a.y)
                }
            }
        }
    }
}
