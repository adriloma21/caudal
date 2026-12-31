package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

class PatrimonioMudanzasTest {
    private val hoy = LocalDate.of(2026, 12, 25)
    private val bitvavo = Lugar("bitvavo"); private val ledger = Lugar("ledger")
    private fun n(t: String) = BigDecimal(t)
    private fun igual(esperado: String, real: BigDecimal?) = assertTrue("esperaba $esperado y es $real", real != null && n(esperado).compareTo(real) == 0)
    private fun op(id: String, hace: Long, tipo: Movimiento, cantidad: String, precio: String, lugar: Lugar? = bitvavo) = Operacion(id, hoy.minusDays(hace), tipo, n(cantidad), n(precio), lugar = lugar)
    private fun compra(cantidad: String = "1", precio: String = "100", hace: Long = 30, id: String = "c", lugar: Lugar? = bitvavo) = op(id, hace, Movimiento.COMPRA, cantidad, precio, lugar)
    private fun mud(cantidad: String, comision: String = "0", hace: Long = 10, de: Lugar? = bitvavo, a: Lugar? = ledger, id: String = "m") = Mudanza(id, hoy.minusDays(hace), n(cantidad), de, a, n(comision))
    private fun btc(vararg ops: Operacion, mudanzas: List<Mudanza> = emptyList()) = Activo("b", "Bitcoin", Clase.CRIPTO, Fuente.COINGECKO, "bitcoin", sigla = "BTC", operaciones = ops.toList(), mudanzas = mudanzas)
    private fun posicion(a: Activo) = posicionDe(a, Mercado(), null, hoy)
    private fun sitios(a: Activo) = porLugar(a).partes.associate { it.first to it.second }

    @Test fun unaCompraSeRepartEntreDosSitios() {
        val a = btc(compra(), mudanzas = listOf(mud("0.4")))
        igual("0.6", sitios(a)[bitvavo]); igual("0.4", sitios(a)[ledger]); igual("1", posicion(a).cantidad)
    }

    @Test fun moverNoEsVender() {
        val a = btc(compra(), mudanzas = listOf(mud("0.5", "0.01")))
        val p = posicion(a)
        assertEquals(0L, p.realizado); assertTrue(ventasDe(Patrimonio(listOf(a)), hoy.year).isEmpty())
    }

    @Test fun laComisionSeQuedaPorElCaminoYLoPuestoNoCambia() {
        val a = btc(compra(), mudanzas = listOf(mud("0.5", "0.01")))
        val p = posicion(a)
        igual("0.99", p.cantidad); assertEquals(10_000L, p.puesto)
        igual("0.5", sitios(a)[bitvavo]); igual("0.49", sitios(a)[ledger])
        assertTrue(!porLugar(a).descuadra)
    }

    @Test fun alVenderloTodoCuentaLoQueCostoEntero() {
        val a = btc(compra(), op("v", 1, Movimiento.VENTA, "0.99", "200", ledger), mudanzas = listOf(mud("1", "0.01")))
        val v = ventasDe(Patrimonio(listOf(a)), hoy.year).single()
        assertEquals(10_000L, v.coste); assertEquals(19_800L, v.cobrado); assertTrue(posicion(a).cerrada)
    }

    @Test fun unaComisionMayorQueLaPrimeraCompraNoPierdeSuCoste() {
        val a = btc(compra("0.001", "1000", 40, "c1"), compra("1", "100", 30, "c2"), mudanzas = listOf(mud("0.5", "0.002")))
        val p = posicion(a)
        igual("0.999", p.cantidad); assertEquals(10_100L, p.puesto)
    }

    @Test fun laComisionDelMismoDiaVaDespuesDeLaCompra() {
        val a = btc(compra(hace = 10), mudanzas = listOf(mud("1", "0.01")))
        igual("0.99", posicion(a).cantidad)
    }

    @Test fun laGraficaBajaPorLaComisionSinTocarLoPuesto() {
        val a = btc(compra(), mudanzas = listOf(mud("0.5", "0.01")))
        val dias = evolucion(Patrimonio(listOf(a)), Mercado(), null, hoy, Plazo.TODO, a.id)
        // sin precio de ahora no hay gráfica
        assertTrue(dias.isEmpty())
        val con = evolucion(Patrimonio(listOf(a.copy(aMano = PrecioAMano(hoy.minusDays(40), n("100"))))), Mercado(), null, hoy, Plazo.TODO, a.id)
        assertEquals(10_000L, con.first().valor); assertEquals(9_900L, con.last().valor); assertEquals(10_000L, con.last().puesto)
    }

    @Test fun noSePuedeVenderLoQueSeQuedoEnComision() {
        val a = btc(compra(), mudanzas = listOf(mud("0.5", "0.01")))
        fun vender(c: String) = vistaDe(formularioDe(a, Movimiento.VENTA, hoy).copy(cantidad = c, importe = "200"), hoy, "v")
        assertNotNull(vender("1").fallos[Dato.CANTIDAD]); igual("0.99", vender("1").disponible)
        assertNotNull(vender("0,99").operacion)
    }

    @Test fun noSePuedeBorrarLaCompraDeLoQuePagoUnaComision() {
        val a = btc(compra(), compra("1", "100", 5, "despues"), mudanzas = listOf(mud("0.5", "0.01")))
        assertNull(sinOperacion(a, "c")); assertNotNull(sinOperacion(a, "despues"))
    }

    @Test fun seProponeSacarDeDondeMasHay() {
        val a = btc(compra("1", id = "c1"), compra("3", id = "c2", lugar = ledger))
        assertEquals(ledger, formularioDeMudanza(a, hoy).de)
    }

    private fun escrito(a: Activo, cantidad: String, destino: Lugar? = ledger, comision: String = "") = formularioDeMudanza(a, hoy).copy(cantidad = cantidad, a = escritoDe(destino), comision = comision)
    private fun vista(a: Activo, f: FormularioMudanza, id: String = "nueva") = vistaDeMudanza(a, f, hoy, id)

    @Test fun apuntarUnaMudanza() {
        val a = btc(compra())
        val v = vista(a, escrito(a, "0,4", comision = "0,0001"))
        assertEquals(Mudanza("nueva", hoy, n("0.4"), bitvavo, ledger, n("0.0001")), v.mudanza)
        igual("0.3999", v.llegan); igual("1", v.disponible)
    }

    @Test fun laComisionSePuedeDejarVaciaOEnCero() {
        val a = btc(compra())
        for (c in listOf("", "0", "0,000")) igual("0", vista(a, escrito(a, "0,4", comision = c)).mudanza?.comision)
        assertNotNull(vista(a, escrito(a, "0,4", comision = "x")).fallos[Dato.COMISION])
    }

    @Test fun laComisionTieneQueSerMenorQueLoQueSeMueve() {
        val a = btc(compra())
        val v = vista(a, escrito(a, "0,4", comision = "0,4"))
        assertNull(v.mudanza); assertNotNull(v.fallos[Dato.COMISION])
    }

    @Test fun hayQueElegirOtroSitio() {
        val a = btc(compra())
        assertNotNull(vista(a, escrito(a, "0,4", destino = null)).fallos[Dato.DESTINO])
        assertNotNull(vista(a, escrito(a, "0,4", destino = bitvavo)).fallos[Dato.DESTINO])
        assertNull(vista(a, escrito(a, "0,4", destino = bitvavo)).mudanza)
        // otro exchange sin nombre
        assertNotNull(vista(a, escrito(a, "0,4").copy(a = SitioEscrito(ClaseDeSitio.EXCHANGE, "exchange"))).fallos[Dato.DESTINO])
    }

    @Test fun noSePuedeMoverMasDeLoQueHayAlli() {
        val a = btc(compra("1", id = "c1"), compra("3", id = "c2", lugar = ledger))
        val v = vista(a, escrito(a, "2", destino = ledger).copy(de = bitvavo))
        assertNull(v.mudanza); assertEquals("Ese día tenías 1 allí: pon 1 o menos", v.fallos[Dato.CANTIDAD])
    }

    @Test fun antesDeComprarNoHabiaNada() {
        val a = btc(compra())
        val v = vista(a, escrito(a, "0,4").copy(dia = hoy.minusDays(40)))
        assertEquals("Ese día no tenías nada allí", v.fallos[Dato.CANTIDAD])
    }

    @Test fun loVendidoDespuesDesdeAlliNoSePuedeMoverAntes() {
        val a = btc(compra(), op("v", 5, Movimiento.VENTA, "0.7", "200"))
        val v = vista(a, escrito(a, "0,5").copy(dia = hoy.minusDays(20)))
        assertEquals("Después salieron de allí: pon 0,3 o menos", v.fallos[Dato.CANTIDAD])
    }

    @Test fun laComisionNoPuedeDejarSinCubrirUnaVentaPosterior() {
        val a = btc(compra(), compra("1", id = "l", lugar = ledger), op("v", 5, Movimiento.VENTA, "2", "200", ledger))
        val v = vista(a, escrito(a, "0,5", comision = "0,01").copy(de = bitvavo, dia = hoy.minusDays(20)))
        assertNull(v.mudanza); assertNotNull(v.fallos[Dato.COMISION])
    }

    @Test fun laFechaNoPuedeSerFutura() {
        val a = btc(compra())
        assertNotNull(vista(a, escrito(a, "0,4").copy(dia = hoy.plusDays(1))).fallos[Dato.DIA])
    }

    @Test fun loQueNoDiceDondeEstaTambienSeMueve() {
        val a = btc(compra(lugar = null))
        val f = escrito(a, "0,4")
        assertNull(f.de)
        val q = conMudanza(Patrimonio(listOf(a)), a.id, vista(a, f).mudanza!!).activos.single()
        igual("0.6", sitios(q)[null]); igual("0.4", sitios(q)[ledger])
    }

    @Test fun corregirNoCuentaLaQueSeCorrige() {
        val m = mud("1", "0.01")
        val a = btc(compra(), mudanzas = listOf(m))
        val f = formularioDeMudanza(a, hoy, m)
        assertEquals("1", f.cantidad); assertEquals("0,01", f.comision); assertEquals(bitvavo, f.de); assertEquals(m.dia, f.dia); assertEquals(ledger, f.a.lugar)
        assertEquals(m, vista(a, f, m.id).mudanza)
        val q = conMudanza(Patrimonio(listOf(a)), a.id, vista(a, f.copy(cantidad = "0,5"), m.id).mudanza!!)
        assertEquals(1, q.activos.single().mudanzas.size); igual("0.5", q.activos.single().mudanzas.single().cantidad)
    }

    @Test fun alBorrarlaTodoVuelveASuSitio() {
        val a = btc(compra(), mudanzas = listOf(mud("0.5", "0.01")))
        val q = sinMudanza(Patrimonio(listOf(a)), a.id, "m").activos.single()
        igual("1", sitios(q)[bitvavo]); assertNull(sitios(q)[ledger]); igual("1", posicion(q).cantidad)
    }

    @Test fun siSeCorrigeLaCompraYNoCuadraSeAvisa() {
        val a = btc(compra("0.2"), mudanzas = listOf(mud("0.5")))
        assertTrue(porLugar(a).descuadra)
    }
}
