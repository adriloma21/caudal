package com.suscripciones.calendario

import com.suscripciones.calendario.ui.tintaSobre
import androidx.compose.ui.graphics.Color
import com.suscripciones.calendario.pantallas.patrimonio.logoDe
import com.suscripciones.calendario.pantallas.patrimonio.Logotipo
import com.suscripciones.calendario.pantallas.patrimonio.*
import com.suscripciones.calendario.patrimonio.*
import com.suscripciones.calendario.ui.CLARA
import com.suscripciones.calendario.ui.OSCURA
import com.suscripciones.calendario.ui.contraste
import com.suscripciones.calendario.ui.tintaSobre
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PatrimonioPantallasTest {
    private val hoy = LocalDate.parse("2026-12-24")
    private fun fondo(id: String, codigo: String? = null, vararg o: Operacion) = Activo(id, "Fondo $id", Clase.FONDO, if (codigo != null) Fuente.YAHOO else Fuente.A_MANO, codigo, operaciones = o.toList())
    private fun dia(d: String, valor: Long, puesto: Long) = Dia(LocalDate.parse(d), valor, puesto)
    private fun op(dia: String, tipo: Movimiento, cantidad: String = "3", precio: String = "10.555", comision: Long = 100) = Operacion(dia, LocalDate.parse(dia), tipo, BigDecimal(cantidad), BigDecimal(precio), comision)

    @Test fun losImportesLlevanSuSigno() {
        assertEquals("+12,30\u00a0€", eurosConSigno(1230)); assertEquals("-0,05\u00a0€", eurosConSigno(-5)); assertEquals("0,00\u00a0€", eurosConSigno(0))
        assertEquals("-12.345,67\u00a0€", euros(-1234567))
    }
    @Test fun losTantosPorCientoRedondeanAntesDePonerElSigno() {
        assertEquals("+12,30\u00a0%", tanto(.123)); assertEquals("-4,56\u00a0%", tanto(-.04561)); assertEquals("0,00\u00a0%", tanto(-.00001))
        assertEquals("+12.345,0\u00a0%", tanto(123.45, 1)); assertEquals("—", tanto(Double.NaN)); assertEquals("—", tanto(Double.POSITIVE_INFINITY))
        assertEquals("45,0\u00a0%", peso(.45)); assertEquals("<0,1\u00a0%", peso(.0001)); assertEquals("0,0\u00a0%", peso(0.0))
    }
    @Test fun tapadoNoDejaVerNiLeerNingunImporte() {
        val textos = listOf(euros(123456, true), eurosConSigno(-123456, true), cantidadDe(BigDecimal("12.5"), true), precioDe(BigDecimal("45170"), true), textoVariacion(123456, null, true), variacionLeida(123456, null, true))
        for (t in textos) assertFalse(t, t.any(Char::isDigit))
        // los porcentajes sí se ven
        assertEquals("••• (+4,50\u00a0%)", textoVariacion(1230, .045, true)); assertEquals("Ganancia de 4,50\u00a0%", variacionLeida(1230, .045, true))
        assertEquals("Ese día no tenías tantas.", falloTapado("Solo tenías 3,5", true)); assertEquals("Solo tenías 3,5", falloTapado("Solo tenías 3,5", false)); assertNull(falloTapado(null, true))
    }
    @Test fun laVariacionSeLeeSinSignos() {
        assertEquals("Pérdida de 12,30\u00a0€, 4,50\u00a0%", variacionLeida(-1230, -.045, false)); assertEquals("Sin cambios", variacionLeida(0, 0.0, false))
        assertEquals("+4,50\u00a0%", textoVariacion(null, .045, false)); assertEquals(-1, sentido(-1, .5)); assertEquals(1, sentido(null, .5)); assertEquals(0, sentido(null, null))
        assertEquals(.1, parteDeHoy(1100, 100)!!, 1e-9); assertNull(parteDeHoy(100, 100))
    }
    @Test fun venderTodoSeEscribeSinPuntosDeMiles() {
        assertEquals("1234", escrita(BigDecimal("1234.000"))); assertEquals("0,00000012", escrita(BigDecimal("0.00000012"))); assertEquals("1000", escrita(BigDecimal("1E+3"))); assertEquals("0", escrita(BigDecimal("0.00")))
    }
    @Test fun losPreciosDeUnFinDeSemanaNoSonViejos() {
        assertFalse(atrasado(hoy.minusDays(4), hoy)); assertTrue(atrasado(hoy.minusDays(5), hoy))
        assertEquals("Precio de hoy", textoDelPrecio(EnEuros(BigDecimal.ONE, hoy, false), hoy)); assertEquals("Precio que pusiste, de ayer", textoDelPrecio(EnEuros(BigDecimal.ONE, hoy.minusDays(1), true), hoy))
        assertTrue(cuandoEs(LocalDate.parse("2025-03-01"), hoy).endsWith("2025"))
    }
    @Test fun elTotalLlevaLaComision() {
        assertEquals(3267L, totalDe(op("2026-01-01", Movimiento.COMPRA))); assertEquals(3067L, totalDe(op("2026-01-01", Movimiento.VENTA)))
    }
    @Test fun losAnosDeVentas() {
        assertEquals(2026..2026, anosDeVentas(Patrimonio(listOf(fondo("a", null, op("2020-01-01", Movimiento.COMPRA)))), hoy))
        assertEquals(2024..2026, anosDeVentas(Patrimonio(listOf(fondo("a", null, op("2025-01-01", Movimiento.VENTA), op("2024-01-01", Movimiento.VENTA)))), hoy))
    }
    @Test fun loQueCambiaAlVolverAUnaVersion() {
        val a = fondo("a"); val b = fondo("b"); val c = fondo("c")
        val d = comparar(Patrimonio(listOf(a, b)), Patrimonio(listOf(b.copy(nombre = "Otro"), c)))
        assertEquals(listOf("c"), d.vuelven.map { it.id }); assertEquals(listOf("a"), d.seVan.map { it.id }); assertEquals(listOf("b"), d.cambian.map { it.id })
        assertTrue(comparar(Patrimonio(listOf(a)), Patrimonio(listOf(a))).ninguna)
    }

    @Test fun laEscalaDejaTodoDentro() {
        val dias = listOf(dia("2026-01-01", 10_000, 10_000), dia("2026-01-05", 8_000, 15_000), dia("2026-02-01", 21_000, 15_000)); val e = escalaDe(dias)
        for (d in dias) for (v in listOf(d.valor, d.puesto)) assertTrue(e.y(v) > 0f && e.y(v) < 1f)
        assertTrue("lo que vale más va más arriba", e.y(21_000) < e.y(8_000))
        for (v in listOf(0L, 1L, 5_000_000L)) { val igual = escalaDe(listOf(dia("2026-01-01", v, v), dia("2026-01-02", v, v))); assertTrue(igual.y(v) in 0f..1f); assertTrue(igual.abajo >= 0) }
    }
    @Test fun elDedoEncuentraElDiaMasCercano() {
        // faltan días: manda la fecha, no el orden
        val dias = listOf(dia("2026-01-01", 1, 1), dia("2026-01-02", 1, 1), dia("2026-01-11", 1, 1))
        assertEquals(.1f, lugarDe(dias[1].dia, dias), 1e-6f); assertEquals(0, masCerca(dias, 0f)); assertEquals(1, masCerca(dias, .4f)); assertEquals(2, masCerca(dias, .6f)); assertEquals(2, masCerca(dias, 1f))
        assertEquals(0f, lugarDe(dias[0].dia, dias.take(1)), 0f)
        assertEquals(.5, gananciaDe(dia("2026-01-01", 150, 100))!!, 1e-9); assertNull(gananciaDe(dia("2026-01-01", 150, 0)))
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
    @Test fun losBancos() {
        assertTrue(Banco.entries.size >= 20); assertEquals(Banco.entries.size, Banco.entries.map { it.clave }.toSet().size)
        for (b in Banco.entries) { assertTrue(b.nombre, b.conLogo || b.iniciales.length == 2); for (p in listOf(CLARA, OSCURA)) { val c = colorDelBanco(b, p.fondo, p.texto); assertTrue(b.nombre, contraste(c, p.fondo) >= 1.3f); assertTrue(b.nombre, contraste(tintaDelBanco(b, c), c) >= if (b == Banco.ING) 3f else 4.5f) } }
        assertEquals("BBVA", nombreDe(Cuenta("a", "bbva", "Nómina", 1, java.time.LocalDate.MIN))); assertEquals("Caja", nombreDe(Cuenta("a", null, "Caja", 1, java.time.LocalDate.MIN)))
    }
    @Test fun elRepartoCuentaLosBancos() {
        val r = repartoCon(listOf(Parte(Clase.FONDO, 7_500, 1.0)), 2_500); assertEquals(listOf("Fondos" to .75, "Bancos" to .25), r.map { it.nombre to it.peso })
        assertEquals(listOf("Fondos"), repartoCon(listOf(Parte(Clase.FONDO, 100, 1.0)), 0).map { it.nombre }); assertTrue(repartoCon(emptyList(), 0).isEmpty())
        val c = Cuenta("c", "ing", null, 100, java.time.LocalDate.of(2026, 1, 1)); val d = comparar(Patrimonio(cuentas = listOf(c)), Patrimonio(cuentas = listOf(c.copy(saldo = 200)))); assertEquals(listOf("ING"), d.cambian.map { it.nombre })
        assertEquals("0 inversiones y 1 cuenta", contenidoDe(Patrimonio(cuentas = listOf(c))))
    }
    @Test fun losLogosQueSeConocen() {
        assertEquals(Logotipo.ISHARES, logoDe(fondo("a").copy(nombre = "iShares Core MSCI World UCITS ETF"))); assertEquals(Logotipo.VANGUARD, logoDe(fondo("a").copy(nombre = "Vanguard FTSE All-World UCITS ETF")))
        assertEquals(Logotipo.BITCOIN, logoDe(Activo("a", "Bitcoin", Clase.CRIPTO, Fuente.COINGECKO, "bitcoin"))); assertEquals(Logotipo.SOLANA, logoDe(Activo("a", "Mis solanas", Clase.CRIPTO, Fuente.A_MANO, sigla = "sol")))
        assertEquals(Logotipo.SOLANA, logoDe(Activo("a", " Solana", Clase.CRIPTO, Fuente.A_MANO))); assertNull(logoDe(Activo("a", "Wrapped Solana", Clase.CRIPTO, Fuente.COINGECKO, "wrapped-solana", sigla = "SOL")))
        assertNull(logoDe(fondo("a"))); assertNull(logoDe(fondo("a").copy(nombre = "Vanguard Drilling", clase = Clase.ACCION)))
        for (l in Logotipo.entries) for (f in listOf(CLARA.fondo, OSCURA.fondo)) assertTrue("$l ${contraste(Color(l.color), f)}", contraste(Color(l.color), f) >= 2.2f)
        for (l in Logotipo.entries) assertTrue("$l", contraste(tintaSobre(Color(l.color)), Color(l.color)) >= 4.5f)
    }
    @Test fun elSelloEsLaSiglaOLasIniciales() {
        assertEquals("IWDA", selloDe("IWDA.AS", "iShares Core MSCI World")); assertEquals("BTC", selloDe("btc", "Bitcoin"))
        assertEquals("FM", selloDe("0P0001CLDK.F", "Fidelity MSCI World")); assertEquals("VG", selloDe(null, "Vanguard de Global Stock")); assertEquals("O", selloDe(null, "oro")); assertEquals("?", selloDe(null, "  "))
    }
}
