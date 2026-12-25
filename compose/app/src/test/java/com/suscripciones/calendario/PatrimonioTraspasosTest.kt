package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Contenido
import com.suscripciones.calendario.pantallas.patrimonio.costeDe
import com.suscripciones.calendario.pantallas.patrimonio.queEs
import com.suscripciones.calendario.pantallas.patrimonio.soloTraspasada
import com.suscripciones.calendario.patrimonio.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate
import java.time.ZoneId

/** Los traspasos entre fondos, con números hechos a mano. */
class PatrimonioTraspasosTest {
    private val hoy = LocalDate.of(2026, 12, 24)
    private fun n(t: String) = BigDecimal(t)
    private fun igual(esperado: String, real: BigDecimal?) = assertTrue("esperaba $esperado y es $real", real != null && n(esperado).compareTo(real) == 0)
    private fun op(id: String, hace: Long, tipo: Movimiento, cantidad: String, precio: String = "10", comision: Long = 0) = Operacion(id, hoy.minusDays(hace), tipo, n(cantidad), n(precio), comision)
    private fun compra(id: String, hace: Long, cantidad: String, precio: String = "10", comision: Long = 0) = op(id, hace, Movimiento.COMPRA, cantidad, precio, comision)
    private fun venta(id: String, hace: Long, cantidad: String, precio: String = "10") = op(id, hace, Movimiento.VENTA, cantidad, precio)
    private fun fondo(id: String, vararg ops: Operacion) = Activo(id, "Fondo $id", Clase.FONDO, Fuente.YAHOO, id, operaciones = ops.toList())
    private fun mercado(vararg p: Pair<String, String>) = Mercado(0, p.associate { (id, precio) -> Clave(Fuente.YAHOO, id) to Cotizacion(n(precio), "EUR", hoy.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()) })
    private fun posicion(p: Patrimonio, id: String, m: Mercado = Mercado()) = posicionDe(p.de(id), m, null, hoy)
    private fun Patrimonio.de(id: String) = activos.single { it.id == id }
    private fun ids(): () -> String { var i = 0; return { "t${i++}" } }
    /** Llegan `llegan` a `a` por `neto`. */
    private fun llega(a: Activo, hace: Long, llegan: String, neto: String) = formularioDe(a, Movimiento.ENTRADA, hoy).copy(dia = hoy.minusDays(hace), cantidad = llegan, importe = neto)
    private fun traspasar(p: Patrimonio, de: String, a: String, hace: Long, salen: String, llegan: String, neto: String, id: () -> String = ids()) =
        apuntar(p, llega(p.de(a), hace, llegan, neto).copy(desde = p.de(de), salen = salen), hoy, id).also { assertNotSame("no se ha apuntado", p, it) }

    /** A: 10 a 100 € hace 800 días y 10 a 120 € hace 500. B: 5 a 50 € hace 600. */
    private val dos = Patrimonio(listOf(fondo("A", compra("a1", 800, "10", "100", 100), compra("a2", 500, "10", "120")), fondo("B", compra("b1", 600, "5", "50"))))

    @Test fun desdeUnFondoDeLaAppConservaFechaYCoste() {
        val p = traspasar(dos, "A", "B", 100, "20", "52,37", "3000"); val m = mercado("A" to "150", "B" to "60")
        val a = posicion(p, "A", m); val b = posicion(p, "B", m)
        assertTrue(a.cerrada); assertEquals(0, a.puesto); assertEquals("no es una venta", 0, a.realizado); assertNull(a.alAno)
        igual("57.37", b.cantidad); assertEquals("1.001 + 1.200 + 250", 245_100, b.puesto); assertEquals(344_220L - 245_100, b.ganancia); assertEquals(hoy.minusDays(800), b.primera)
        assertEquals(listOf(hoy.minusDays(800), hoy.minusDays(500)), p.de("B").operaciones[1].origen.map { it.dia })
        assertTrue((2024..2026).all { ventasDe(p, it).isEmpty() }); assertTrue(soloTraspasada(p.de("A"))); assertFalse(soloTraspasada(p.de("B")))
        assertEquals("lo puesto en total no cambia", resumenDe(dos, m, null, hoy).puesto, resumenDe(p, m, null, hoy).puesto)
    }

    @Test fun unaParteSeLlevaLoMasAntiguo() {
        val p = traspasar(dos, "A", "B", 100, "15", "30", "2000"); val a = posicion(p, "A")
        igual("5", a.cantidad); assertEquals(60_000, a.puesto); assertEquals(0, a.realizado)
        val o = p.de("B").operaciones[1].origen; assertEquals(2, o.size); igual("10", o[0].cantidad); igual("1001", o[0].coste); igual("5", o[1].cantidad); igual("600", o[1].coste)
        assertEquals(160_100 + 25_000L, posicion(p, "B").puesto)
    }

    @Test fun alVenderDespuesCuentaLaFechaDeOrigen() {
        // llegan 30: 20 de hace 800 días (1.001 €) y 10 de hace 500 (600 €). La compra de B, de hace 600, va en medio
        val p = traspasar(dos, "A", "B", 100, "15", "30", "2000")
        fun vendiendo(cuantas: String) = p.de("B").let { it.copy(operaciones = it.operaciones + venta("v", 1, cuantas, "70")) }.let { ventasDe(Patrimonio(listOf(it)), 2026).single().coste to posicionDe(it, Mercado(), null, hoy).puesto }
        assertEquals(100_100L to 85_000L, vendiendo("20")); assertEquals(125_100L to 60_000L, vendiendo("25")); assertEquals(155_100L to 30_000L, vendiendo("30")); assertEquals(185_100L to 0L, vendiendo("35"))
    }

    @Test fun loMasAntiguoSePoneDelanteDeUnoYaEmpezado() {
        // B ya había vendido 2 de sus 5 cuando le llega algo más antiguo
        val q = dos.copy(activos = listOf(dos.de("A"), fondo("B", compra("b1", 600, "5", "50"), venta("v1", 200, "2", "60"))))
        val p = traspasar(q, "A", "B", 100, "10", "10", "1500"); assertEquals(115_100, posicion(p, "B").puesto); assertEquals(2_000, posicion(p, "B").realizado)
        val v = p.de("B").let { it.copy(operaciones = it.operaciones + venta("v2", 1, "11", "150")) }
        assertEquals("los 10 que llegaron y otra de las 3 que quedaban", 105_100L, ventasDe(Patrimonio(listOf(v)), 2026).first { it.dia == hoy.minusDays(1) }.coste); assertEquals(10_000, posicionDe(v, Mercado(), null, hoy).puesto)
    }

    @Test fun aManoConUnaCompra() {
        // el caso de «Alta switch»: el fondo de origen no está en la app
        val p = Patrimonio(listOf(fondo("B"))); val f = llega(p.de("B"), 100, "7,31", "1.250,43").copy(compras = listOf(CompraDeOrigen(hoy.minusDays(1000), "900,5")))
        val v = vistaDe(f, hoy, "x"); assertTrue(v.calculo!!, v.calculo.startsWith("Conserva su coste, 900,50\u00a0€, y su fecha, "))
        val q = apuntar(p, f, hoy, ids()); val b = posicion(q, "B", mercado("B" to "180"))
        assertEquals(90_050, b.puesto); assertEquals(131_580L - 90_050, b.ganancia); assertEquals(hoy.minusDays(1000), b.primera); assertEquals("el importe neto", 125_043L, enCentimos(q.de("B").operaciones[0].let { it.cantidad * it.precio }))
        assertNotNull("ya cuenta desde la compra: más de un año", b.alAno)
    }

    @Test fun aManoConVariasSeRepartePorParticipaciones() {
        val p = Patrimonio(listOf(fondo("B")))
        val f = llega(p.de("B"), 100, "10", "700").copy(compras = listOf(CompraDeOrigen(hoy.minusDays(300), "300", "1"), CompraDeOrigen(hoy.minusDays(900), "200", "2")))
        val b = apuntar(p, f, hoy, ids()).de("B"); assertEquals(listOf(hoy.minusDays(900), hoy.minusDays(300)), b.operaciones[0].origen.map { it.dia })
        // dos tercios de 10 no son exactos, pero no se pierde nada: al venderlo todo queda a cero
        val v = b.copy(operaciones = b.operaciones + venta("v", 2, "5", "80") + venta("w", 1, "5", "80")); val s = ventasDe(Patrimonio(listOf(v)), 2026)
        assertEquals("5 de las 6,67 de 200 €", 15_000, s[0].coste); assertEquals(35_000, s[1].coste); assertTrue(posicionDe(v, Mercado(), null, hoy).cerrada)
    }

    @Test fun loQueFaltaEnUnTraspaso() {
        fun falla(f: FormularioInversion) = vistaDe(f, hoy, "x").also { assertNull(it.operacion); assertNull(it.salida) }
        val b = dos.de("B"); val mano = llega(b, 100, "10", "700"); val v = falla(mano).fallosDeOrigen.single(); assertNotNull(v.dia); assertNotNull(v.coste); assertNull(v.cantidad)
        assertNotNull(falla(mano.copy(compras = listOf(CompraDeOrigen(hoy.minusDays(99), "10")))).fallosDeOrigen[0].dia)
        assertNotNull(falla(mano.copy(compras = List(2) { CompraDeOrigen(hoy.minusDays(200), "10") })).fallosDeOrigen[0].cantidad)
        val app = mano.copy(desde = dos.de("A")); assertNotNull(falla(app).falloSalen); assertEquals("Ese día tenías 20: pon 20 o menos", falla(app.copy(salen = "20,01")).falloSalen)
        assertNotNull(falla(app.copy(salen = "1", dia = hoy.minusDays(801))).falloSalen); assertNotNull(falla(app.copy(desde = b, salen = "1")).falloSalen)
        // vendidas después: ya no se pueden traspasar antes
        val vendido = dos.de("A").let { it.copy(operaciones = it.operaciones + venta("v", 50, "18")) }; assertEquals("Después salieron más de ese fondo: pon 2 o menos", falla(app.copy(desde = vendido, salen = "3")).falloSalen)
        assertNotNull(vistaDe(app.copy(salen = "20"), hoy, "x").operacion)
        // un traspaso no lleva comisión, aunque se hubiera escrito antes de elegirlo
        assertEquals(0L, vistaDe(app.copy(salen = "20", comision = "5"), hoy, "x").operacion!!.comision)
    }

    @Test fun unaCompraYaApuntadaPasaASerTraspaso() {
        val alta = compra("alta", 100, "7.31", "171.0574555403556"); val p = Patrimonio(listOf(dos.de("A"), fondo("B", alta))); assertEquals(125_043, posicion(p, "B").puesto)
        val f = formularioDe(p.de("B"), Movimiento.COMPRA, hoy, alta, p).copy(tipo = Movimiento.ENTRADA, desde = p.de("A"), salen = "20")
        val q = apuntar(p, f, hoy, ids()); assertEquals("alta", q.de("B").operaciones.single().id); assertEquals(220_100, posicion(q, "B").puesto); assertTrue(posicion(q, "A").cerrada)
        // y al revés: vuelve a ser una compra y el otro fondo recupera lo suyo
        val e = q.de("B").operaciones[0]; val r = apuntar(q, formularioDe(q.de("B"), e.tipo, hoy, e, q).copy(tipo = Movimiento.COMPRA), hoy, ids()); assertTrue(igual(p, r))
    }

    @Test fun corregirSinTocarNadaLoDejaIgual() {
        val p = traspasar(dos, "A", "B", 100, "15", "30,01", "2000,02"); val e = p.de("B").operaciones[1]; val f = formularioDe(p.de("B"), e.tipo, hoy, e, p)
        assertEquals("A", f.desde!!.id); assertEquals("15", f.salen); assertEquals("2000,02", f.importe); assertEquals(p, apuntar(p, f, hoy, ids()))
        // una de tres con céntimos partidos, ya sin el fondo de origen
        val tres = Patrimonio(listOf(fondo("A", compra("a", 800, "3", "33.333333")), fondo("B"))); val sin = traspasar(tres, "A", "B", 9, "1", "2", "40").let { it.copy(activos = listOf(it.de("B"))) }
        val o = sin.de("B").operaciones[0]; val g = formularioDe(sin.de("B"), o.tipo, hoy, o, sin); assertNull(g.desde); assertEquals("33,33", g.compras.single().coste); assertEquals(sin, apuntar(sin, g, hoy, ids()))
    }

    @Test fun corregirElTraspaso() {
        val c = fondo("C", compra("c1", 700, "8", "20")); val p = traspasar(dos.copy(activos = dos.activos + c), "A", "B", 100, "20", "50", "3000"); val e = p.de("B").operaciones[1]
        val f = formularioDe(p.de("B"), e.tipo, hoy, e, p)
        val menos = apuntar(p, f.copy(salen = "10"), hoy, ids()); assertEquals(120_000, posicion(menos, "A").puesto); assertEquals(125_100, posicion(menos, "B").puesto); assertEquals(1, menos.de("A").operaciones.count { it.tipo == Movimiento.SALIDA })
        val otro = apuntar(p, f.copy(desde = c, salen = "8"), hoy, ids()); assertEquals(dos.de("A"), otro.de("A")); assertTrue(posicion(otro, "C").cerrada); assertEquals(41_000, posicion(otro, "B").puesto)
        val mano = apuntar(p, f.copy(desde = null, compras = listOf(CompraDeOrigen(hoy.minusDays(900), "10"))), hoy, ids()); assertEquals(dos.de("A"), mano.de("A")); assertEquals(26_000, posicion(mano, "B").puesto)
    }

    @Test fun alCorregirElOrigenCambiaLoQueLlego() {
        // A a B, y de B a C: el coste corregido en A llega hasta C
        val id = ids(); val p = Patrimonio(listOf(fondo("A", compra("a1", 800, "10", "100")), fondo("B"), fondo("C")))
        val q = traspasar(traspasar(p, "A", "B", 300, "10", "20", "1100", id), "B", "C", 100, "20", "5", "1200", id)
        assertEquals(100_000, posicion(q, "C").puesto); assertEquals(hoy.minusDays(800), posicion(q, "C").primera)
        val a = q.de("A"); val r = apuntar(q, formularioDe(a, Movimiento.COMPRA, hoy, a.operaciones[0], q).copy(importe = "900", dia = hoy.minusDays(850)), hoy, id)
        assertEquals(90_000, posicion(r, "C").puesto); assertEquals(hoy.minusDays(850), posicion(r, "C").primera)
        // no se puede dejar sin nada a un traspaso ya hecho
        assertSame(q, apuntar(q, formularioDe(a, Movimiento.COMPRA, hoy, a.operaciones[0], q).copy(cantidad = "9"), hoy, id)); assertNull(sinOperacion(q, a, "a1"))
        // de ida y vuelta también acaba
        val vuelta = traspasar(q, "C", "A", 50, "5", "11", "1300", id); assertEquals(100_000, posicion(vuelta, "A").puesto); assertEquals(0, posicion(vuelta, "C").puesto); assertEquals(hoy.minusDays(800), posicion(vuelta, "A").primera)
    }

    @Test fun borrar() {
        val p = traspasar(dos, "A", "B", 100, "20", "50", "3000"); val id = p.de("B").operaciones[1].id
        assertEquals("Fondo A", otroLado(p, p.de("B"), p.de("B").operaciones[1])!!.nombre); assertEquals("Fondo B", otroLado(p, p.de("A"), p.de("A").operaciones[2])!!.nombre); assertNull(otroLado(p, p.de("A"), p.de("A").operaciones[0]))
        // por cualquiera de los dos lados se deshace en los dos
        assertEquals(dos, sinOperacion(p, p.de("B"), id)); assertEquals(dos, sinOperacion(p, p.de("A"), id))
        val gastado = p.copy(activos = p.activos.map { if (it.id == "B") it.copy(operaciones = it.operaciones + venta("v", 1, "40")) else it }); assertNull(sinOperacion(gastado, gastado.de("A"), id))
        val solo = traspasar(dos.copy(activos = listOf(dos.de("A"), fondo("B"))), "A", "B", 100, "20", "50", "3000"); assertEquals(listOf("A"), sinOperacion(solo, solo.de("B"), solo.de("B").operaciones[0].id)!!.activos.map { it.id })
        // sin el fondo de origen, lo que llegó conserva lo suyo
        val sin = p.copy(activos = listOf(p.de("B"))); assertEquals(245_100, posicion(sin, "B").puesto); assertEquals(sin.de("B").operaciones.take(1), sinOperacion(sin, sin.de("B"), id)!!.de("B").operaciones)
    }

    @Test fun laTirCuentaDesdeLaCompraYNoDosVeces() {
        // 1.000 € hace dos años, traspasados hace 100 días: hoy 1.210 €, un 10 % al año
        val p = traspasar(Patrimonio(listOf(fondo("A", compra("a", 730, "10", "100")), fondo("B"))), "A", "B", 100, "10", "20", "1180"); val m = mercado("A" to "1", "B" to "60.5")
        assertEquals(.10, posicion(p, "B", m).alAno!!, 1e-9); assertNull(posicion(p, "A", m).alAno); assertEquals(.10, resumenDe(p, m, null, hoy).alAno!!, 1e-9)
        val media = traspasar(Patrimonio(listOf(fondo("A", compra("a", 730, "10", "100")), fondo("B"))), "A", "B", 100, "5", "10", "590"); val n = mercado("A" to "121", "B" to "60.5")
        for (id in listOf("A", "B")) assertEquals(.10, posicion(media, id, n).alAno!!, 1e-9); assertEquals(.10, resumenDe(media, n, null, hoy).alAno!!, 1e-9)
    }

    @Test fun laGraficaNoSaltaElDiaDelTraspaso() {
        val p = traspasar(Patrimonio(listOf(fondo("A", compra("a", 10, "10", "100")), fondo("B"))), "A", "B", 5, "10", "20", "1000"); val dias = evolucion(p, mercado("A" to "100", "B" to "50"), null, hoy, Plazo.TODO)
        assertEquals(11, dias.size); assertTrue(dias.all { it.valor == 100_000L && it.puesto == 100_000L })
    }

    @Test fun seGuardaYSeLee() {
        val p = traspasar(dos, "A", "B", 100, "15", "30,01", "2000,02"); val t = escribirPatrimonio(p); assertTrue(t.startsWith("{\"format\":3")); assertEquals(p, leerPatrimonio(t)); assertEquals(t, escribirPatrimonio(leerPatrimonio(t)!!))
        val con = p.copy(cuentas = listOf(Cuenta("x", "bbva", null, 100, hoy))); assertEquals(con, leerPatrimonio(escribirPatrimonio(con)))
        assertEquals(p, leerContenido(escribirContenido(Contenido("s", "2026-12-24T10:00:00Z", null, p)))!!.patrimonio); assertEquals(p, leerEnlace(escribirEnlace(EnlacePatrimonio(base = p)))!!.base)
        fun mal(de: String, a: String) { assertTrue(de, de in t); assertNull(de, leerPatrimonio(t.replaceFirst(de, a))) }
        mal("\"origin\"", "\"otra\""); mal("\"cost\":\"1001.00\"", "\"cost\":-1"); mal("\"format\":3", "\"format\":6"); mal("\"kind\":\"in\"", "\"kind\":\"buy\""); assertNull(leerPatrimonio(Regex("\"origin\":\\[.*?]").replace(t, "\"origin\":[]")))
    }

    @Test fun loGuardadoPorLa37SeAbreYNoCambia(): Unit = runBlocking<Unit> {
        // tal cual los escribe la 3.7: sin cuentas y con ellas, y con un precio de la 3.6
        val uno = """{"format":1,"assets":[{"id":"a1","name":"Mi fondo","class":"fund","source":"manual","manual":{"day":"2026-12-01","price":"15"},"moves":[{"id":"o1","day":"2026-01-09","kind":"buy","amount":"0.07","price":"260.44","fee":0},{"id":"o2","day":"2026-02-09","kind":"buy","amount":"0.08","price":"250","fee":150,"quoted":"260.44"},{"id":"o3","day":"2026-03-09","kind":"sell","amount":"0.05","price":"270","fee":0}]}]}"""
        val otro = uno.replace("{\"format\":1,", """{"format":2,"accounts":[{"id":"c1","bank":"bbva","balance":125030,"day":"2026-12-24"}],""")
        for (t in listOf(uno, otro)) {
            val p = leerPatrimonio(t)!!; assertEquals("sin traspasos se sigue guardando igual", t, escribirPatrimonio(p)); assertTrue(p.activos[0].operaciones.all { it.origen.isEmpty() }); assertEquals(p, cuadrarTraspasos(p))
            // 0,05 de 18,2308 € por 0,07; quedan 0,02 de esas y las 0,08 de 21,50
            assertEquals(2_671, posicionDe(p.activos[0], Mercado(), null, hoy).puesto)
            // la copia de Drive, cifrada
            val llave = nuevaLlave("contraseña uno", 1000); val drive = cerrar("""{"format":1,"stamp":"s","savedAt":"2026-12-24T10:00:00Z","wealth":$t}""", llave)
            assertEquals(p, leerContenido(leerSobre(drive).abrir(llave))!!.patrimonio)
        }
    }

    @Test fun losTextos() {
        val p = traspasar(dos, "A", "B", 100, "20", "50", "3000"); val e = p.de("B").operaciones[1]; val s = p.de("A").operaciones[2]
        assertEquals("Traspaso desde Fondo A", queEs(e, "Fondo A")); assertEquals("Traspaso a otro fondo", queEs(s, null)); assertEquals(220_100L, costeDe(e)); igual("150", s.precio)
    }
}
