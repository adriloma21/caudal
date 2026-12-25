package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Contenido
import com.suscripciones.calendario.pantallas.patrimonio.anosDeVentas
import com.suscripciones.calendario.pantallas.patrimonio.queEs
import com.suscripciones.calendario.pantallas.patrimonio.tituloDelHistorial
import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

/** Los regalos de criptos y en qué exchange o wallet está cada una. */
class PatrimonioRegalosTest {
    private val hoy = LocalDate.of(2026, 12, 24); private val bitvavo = Lugar("bitvavo"); private val ledger = Lugar("ledger")
    private fun n(t: String) = BigDecimal(t)
    private fun igual(esperado: String, real: BigDecimal?) = assertTrue("esperaba $esperado y es $real", real != null && n(esperado).compareTo(real) == 0)
    private fun op(id: String, hace: Long, tipo: Movimiento, cantidad: String, precio: String, lugar: Lugar? = null, comision: Long = 0) = Operacion(id, hoy.minusDays(hace), tipo, n(cantidad), n(precio), comision, lugar = lugar)
    private fun btc(vararg ops: Operacion) = Activo("b", "Bitcoin", Clase.CRIPTO, Fuente.COINGECKO, "bitcoin", sigla = "BTC", operaciones = ops.toList())
    private fun a(precio: String) = Mercado(0, mapOf(Clave(Fuente.COINGECKO, "bitcoin") to Cotizacion(n(precio), "EUR", hoy.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())))
    private fun posicion(b: Activo, precio: String) = posicionDe(b, a(precio), null, hoy)
    private fun ids(): () -> String { var i = 0; return { "t${i++}" } }
    private val regalo = op("r", 100, Movimiento.REGALO, "0.001", "50000", bitvavo)

    @Test fun unRegaloNoSumaALoPuesto() {
        // el caso de Bitvavo: 50 € en BTC, que ahora valen 80
        val solo = posicion(btc(regalo), "80000"); assertEquals(0, solo.puesto); assertEquals(8_000L, solo.valor); assertEquals(8_000L, solo.ganancia); assertNull(solo.rentabilidad); assertNull(solo.alAno)
        val con = posicion(btc(op("c", 400, Movimiento.COMPRA, "0.001", "60000", comision = 100), regalo), "80000")
        assertEquals(6_100, con.puesto); assertEquals(16_000L, con.valor); assertEquals(9_900L, con.ganancia); igual("30500", con.medio)
        val r = resumenDe(Patrimonio(listOf(btc(regalo))), a("80000"), null, hoy); assertEquals(0, r.puesto); assertEquals(8_000, r.ganancia)
        assertEquals("el mismo tanto que sin contar cuándo llegó", 160.0 / 61, Math.pow(1 + con.alAno!!, 400 / 365.0), 1e-6)
    }

    @Test fun alVenderloTodoEsGanancia() {
        val b = btc(regalo, op("c", 50, Movimiento.COMPRA, "0.001", "60000"), op("v", 1, Movimiento.VENTA, "0.0015", "80000")); val p = Patrimonio(listOf(b))
        val v = ventasDe(p, 2026).single(); assertEquals(12_000, v.cobrado); assertEquals("primero el regalo, que llegó antes", 3_000, v.coste); assertEquals(9_000, posicion(b, "80000").realizado); assertEquals(3_000, posicion(b, "80000").puesto)
        val r = regalosDe(p, 2026).single(); assertEquals(5_000, r.valor); assertTrue(regalosDe(p, 2025).isEmpty())
        assertEquals(2025..2026, anosDeVentas(Patrimonio(listOf(btc(op("r", 400, Movimiento.REGALO, "1", "1")))), hoy))
    }

    @Test fun laGraficaCuentaElRegaloSinPonerDinero() {
        val dias = evolucion(Patrimonio(listOf(btc(regalo))), a("80000"), null, hoy, Plazo.TODO); assertEquals(5_000, dias.first().valor); assertEquals(8_000, dias.last().valor); assertTrue(dias.all { it.puesto == 0L })
    }

    @Test fun apuntarUnRegalo() {
        val h = Hallazgo("Bitcoin", Clase.CRIPTO, Clave(Fuente.COINGECKO, "bitcoin"), "BTC")
        val f = FormularioInversion(hallazgo = h, nombre = h.nombre, clase = h.clase, dia = hoy).conTipo(Movimiento.REGALO); assertEquals(Modo.TOTAL, f.modo)
        val vacio = vistaDe(f, hoy, "x"); assertNull(vacio.operacion); assertNotNull(vacio.falloCantidad); assertEquals("Escribe lo que valía el regalo, por ejemplo 50", vacio.falloImporte)
        // la comisión que se escribió antes de elegirlo no cuenta
        val lleno = f.copy(cantidad = "0,00062", importe = "50", comision = "2", sitio = SitioEscrito(ClaseDeSitio.EXCHANGE, "bitvavo")); assertEquals("Te regalaron 50,00\u00a0€", vistaDe(lleno, hoy, "x").calculo)
        val p = apuntar(Patrimonio(), lleno, hoy, ids()); val o = p.activos.single().operaciones.single()
        assertEquals(Movimiento.REGALO, o.tipo); assertEquals(0, o.comision); assertEquals(bitvavo, o.lugar); assertEquals(5_000, regalosDe(p, 2026).single().valor); assertEquals("Regalo", queEs(o, null))
        // corregir sin tocar nada lo deja igual, y puede pasar a ser una compra
        val g = formularioDe(p.activos[0], o.tipo, hoy, o, p); assertEquals(p, apuntar(p, g, hoy, ids()))
        assertEquals(5_000, posicion(apuntar(p, g.conTipo(Movimiento.COMPRA), hoy, ids()).activos[0], "80000").puesto)
        // con el total y el precio de ese día se calcula cuánto llegó
        igual("0.000625", vistaDe(lleno.copy(modo = Modo.CALCULADA, otro = "80000", decimales = 8), hoy, "x").operacion!!.cantidad)
    }

    @Test fun noSePuedeQuitarUnRegaloYaVendido() { val b = btc(regalo, op("v", 1, Movimiento.VENTA, "0.001", "80000")); assertNull(sinOperacion(b, "r")); assertNotNull(sinOperacion(b, "v")) }

    @Test fun elegirDondeEsta() {
        val c = op("c", 10, Movimiento.COMPRA, "1", "10"); val p = Patrimonio(listOf(btc(c))); val f = formularioDe(p.activos[0], c.tipo, hoy, c, p); assertNull("las de antes, sin indicar", f.sitio.clase)
        fun con(s: SitioEscrito) = vistaDe(f.copy(sitio = s), hoy, "x")
        assertEquals("Elige en qué exchange", con(SitioEscrito(ClaseDeSitio.EXCHANGE)).falloSitio); assertEquals("Elige en qué wallet", con(SitioEscrito(ClaseDeSitio.WALLET)).falloSitio); assertNull(con(SitioEscrito(ClaseDeSitio.WALLET)).operacion)
        assertEquals("Ponle un nombre", con(SitioEscrito(ClaseDeSitio.WALLET, "wallet", " ")).falloSitio); assertEquals(Lugar("wallet", "La azul"), con(SitioEscrito(ClaseDeSitio.WALLET, "wallet", " La azul ")).operacion!!.lugar)
        assertEquals("el nombre de otro no se queda en uno de la lista", ledger, con(SitioEscrito(ClaseDeSitio.WALLET, "ledger", "La azul")).operacion!!.lugar); assertEquals(c, con(SitioEscrito()).operacion)
        // de un fondo no se guarda, aunque se hubiera elegido antes de cambiar la clase
        assertNull(vistaDe(FormularioInversion(nombre = "x", clase = Clase.FONDO, dia = hoy, cantidad = "1", importe = "1", sitio = SitioEscrito(ClaseDeSitio.WALLET)), hoy, "x").operacion!!.lugar)
        for (l in listOf(ledger, Lugar("exchange", "Otro mío"), Lugar("uno-nuevo"), null)) assertEquals(l, escritoDe(l).lugar)
        assertEquals("Ledger", nombreDe(ledger)); assertEquals("Otro mío", nombreDe(Lugar("exchange", "Otro mío"))); assertEquals("Otro sitio", nombreDe(Lugar("uno-nuevo")))
        assertEquals(Sitio.entries.size, (Sitio.entries.map { it.clave } - ClaseDeSitio.entries.map { it.clave }.toSet()).toSet().size)
    }

    @Test fun elSitioQueSePropone() {
        val b = btc(op("1", 30, Movimiento.COMPRA, "5", "10", ledger), op("2", 10, Movimiento.COMPRA, "1", "10", bitvavo)); val p = Patrimonio(listOf(b)); val otra = b.copy(id = "e", codigo = "ethereum", operaciones = listOf(op("3", 1, Movimiento.COMPRA, "1", "1")))
        assertEquals(bitvavo, lugarProbable(p, b, Movimiento.COMPRA)); assertEquals("de donde hay más", ledger, lugarProbable(p, b, Movimiento.VENTA)); assertEquals(bitvavo, lugarProbable(p, null, Movimiento.REGALO)); assertEquals(bitvavo, lugarProbable(p, otra, Movimiento.COMPRA))
        assertNull(lugarProbable(Patrimonio(), null, Movimiento.COMPRA)); assertEquals("bitvavo", formularioDe(b, Movimiento.COMPRA, hoy, null, p).sitio.cual)
    }

    @Test fun cuantasHayEnCadaSitio() {
        val b = btc(op("1", 30, Movimiento.COMPRA, "5", "10", ledger), op("2", 20, Movimiento.REGALO, "1", "10", bitvavo), op("3", 15, Movimiento.COMPRA, "2", "10"), op("4", 5, Movimiento.VENTA, "2", "10", ledger))
        val r = porLugar(b); assertEquals(listOf(ledger, null, bitvavo), r.partes.map { it.first }); igual("3", r.partes[0].second); assertFalse(r.descuadra)
        // una venta desde Bitvavo de más se descuenta de las que no dicen dónde están; si no llegan, se avisa
        val mas = porLugar(b.copy(operaciones = b.operaciones + op("5", 1, Movimiento.VENTA, "2", "10", bitvavo))); assertEquals(listOf(ledger, null), mas.partes.map { it.first }); igual("1", mas.partes[1].second); assertFalse(mas.descuadra)
        assertTrue(porLugar(b.copy(operaciones = b.operaciones + op("5", 1, Movimiento.VENTA, "4", "10", bitvavo))).descuadra)
    }

    @Test fun seGuardaYSeLee() {
        val p = Patrimonio(listOf(btc(regalo, op("c", 5, Movimiento.COMPRA, "1", "10", Lugar("wallet", "La azul")), op("d", 4, Movimiento.COMPRA, "1", "10")))); val t = escribirPatrimonio(p); assertTrue(t.startsWith("{\"format\":4")); assertEquals(p, leerPatrimonio(t))
        assertEquals(p, leerContenido(escribirContenido(Contenido("s", "2026-12-24T10:00:00Z", null, p)))!!.patrimonio); assertEquals(p, leerEnlace(escribirEnlace(EnlacePatrimonio(base = p)))!!.base)
        assertTrue("sin nada nuevo se sigue guardando como antes", escribirPatrimonio(Patrimonio(listOf(btc(op("c", 5, Movimiento.COMPRA, "1", "10"))))).let { it.startsWith("{\"format\":1") && "place" !in it })
        assertNull(leerPatrimonio(t.replaceFirst("\"format\":4", "\"format\":6"))); assertNull(leerPatrimonio(t.replaceFirst("{\"id\":\"bitvavo\"}", "\"bitvavo\"")))
    }

    @Test fun elTituloDelHistorial() {
        val c = op("c", 1, Movimiento.COMPRA, "1", "1"); assertEquals("Compras y ventas", tituloDelHistorial(listOf(c))); assertEquals("Compras, ventas y regalos", tituloDelHistorial(listOf(c, regalo)))
        assertEquals("Compras, ventas y traspasos", tituloDelHistorial(listOf(c.copy(tipo = Movimiento.SALIDA))))
    }
}
