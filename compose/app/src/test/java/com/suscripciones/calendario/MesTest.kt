package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class MesTest {
    private val hoy = LocalDate.parse("2026-12-24"); private val mes = YearMonth.from(hoy)
    private val subs = ejemplo(hoy)

    @Test fun elProximoEsElPrimeroSinPagar() {
        val primero = proximoDeTodas(subs, hoy)!!
        assertEquals("Audible" to hoy, primero.sub.nombre to primero.dia)
        val luego = proximoDeTodas(subs.map { if (it.id == primero.sub.id) marcar(it, hoy, Estado.PAGADO) else it }, hoy)!!
        assertEquals("Netflix" to LocalDate.parse("2026-12-28"), luego.sub.nombre to luego.dia)
        assertNull(proximoDeTodas(emptyList(), hoy))
        assertNull(proximoDeTodas(subs.map { situar(it, Situacion.PAUSADA, hoy) }, hoy))
    }

    @Test fun cuando() {
        val dichos = mapOf(0L to "Se cobra hoy", 1L to "Se cobra mañana", 4L to "Se cobra el lunes, en 4 días", 6L to "Se cobra el miércoles, en 6 días", 7L to "Se cobra el 31 de diciembre", 8L to "Se cobra el 1 de enero de 2027")
        for ((n, dicho) in dichos) assertEquals(dicho, cuandoSeCobra(hoy.plusDays(n), hoy))
    }

    @Test fun lasTandasSumanElMes() {
        val cobros = cobrosDelMes(subs, mes, hoy); val tandas = tandasDelMes(cobros, mes, hoy)
        assertEquals("Revisa este cobro", tandas.first().titulo)
        assertTrue(tandas[1].titulo.startsWith("Quedan ")); assertTrue(tandas.last().titulo.startsWith("Pagado, "))
        assertEquals(cobros.toSet(), tandas.flatMap { it.cobros }.toSet()); assertEquals(cobros.size, tandas.sumOf { it.cobros.size })
        assertTrue(tandasDelMes(cobrosDelMes(subs, mes.plusMonths(1), hoy), mes.plusMonths(1), hoy).any { it.titulo.startsWith("Por pagar, ") })
        assertEquals(emptyList<Tanda>(), tandasDelMes(emptyList(), mes, hoy))
    }
}
