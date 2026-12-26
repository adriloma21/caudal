package com.suscripciones.calendario

import com.suscripciones.calendario.patrimonio.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.math.BigDecimal
import java.net.URLDecoder
import java.time.Instant
import java.time.LocalDate

/** Con respuestas de verdad del 2026-12-24, recortadas. */
class PatrimonioPreciosTest {
    private val pedidas = ArrayList<String>()
    private var reloj = Instant.parse("2026-12-24T20:31:00Z").toEpochMilli()
    private val iwda = Clave(Fuente.YAHOO, "IWDA.AS"); private val fondo = Clave(Fuente.YAHOO, "0P0001CLDK.F")
    private val bitcoin = Clave(Fuente.COINGECKO, "bitcoin"); private val pepe = Clave(Fuente.COINGECKO, "pepe")

    private fun dia(t: String) = LocalDate.parse(t)
    private fun n(t: String) = BigDecimal(t)
    private fun leer(archivo: String) = javaClass.getResource("/precios/$archivo.json")!!.readText()
    /** Contesta con el primer par cuyo texto esté en la dirección; el valor es un archivo o un código de error. */
    private fun mercados(vararg pares: Pair<String, Any>) = Mercados({ url ->
        assertTrue(url, url.startsWith("https://")); assertFalse(url, ' ' in url); val u = URLDecoder.decode(url, "UTF-8"); pedidas += u
        when (val r = pares.firstOrNull { it.first in u }?.second) {
            null -> throw IOException("sin red"); is Int -> Consulta(r, "<html>"); is Consulta -> r; else -> Consulta(200, leer("$r"))
        }
    }, { reloj })
    private inline fun falla(hacer: () -> Unit) = try { hacer(); fail("tenía que fallar") } catch (_: SinPrecios) {}
    private fun codigos(l: List<Hallazgo>) = l.map { it.clave.codigo }

    @Test fun `el digito de control del ISIN`(): Unit = runBlocking<Unit> {
        for (t in listOf("IE00B4L5Y983", "IE00BYX5NX33", "US0378331005", "ES0113900J37", "LU0996182563")) assertTrue(t, esIsin(t))
        for (t in listOf("IE00B4L5Y984", "IE00B4L5Y98", "ie00b4l5y983", "IWDA", "", "1E00B4L5Y983")) assertFalse(t, esIsin(t))
    }

    @Test fun `por ISIN salen primero las bolsas en euros`(): Unit = runBlocking<Unit> {
        val l = mercados("q=IE00B4L5Y983" to "isin-iwda", "q=iShares Core" to "nombre-iwda", "/spark" to "spark-iwda").buscar(" ie00 b4l5y983 ")
        assertEquals(listOf("IWDA.AS", "EUNL.DE", "SWDA.MI", "IWDA.L"), codigos(l))
        assertEquals(Hallazgo("iShares Core MSCI World UCITS ETF USD (Acc)", Clase.ETF, iwda, "IWDA", "IE00B4L5Y983", "Ámsterdam"), l[0])
        assertTrue(l.all { it.isin == "IE00B4L5Y983" }); assertTrue(pedidas.none { "coingecko" in it }); assertEquals(3, pedidas.size)
    }
    @Test fun `la que se llama igual pero cotiza en dolares no se cuela`(): Unit = runBlocking<Unit> {
        val l = mercados("q=LU1681043599" to "isin-cw8", "q=Amundi" to "nombre-cw8", "/spark" to "spark-cw8").buscar("LU1681043599")
        assertEquals(listOf("CW8.PA", "CW8.MI", "AMEW.DE"), codigos(l))
    }
    @Test fun `sin comprobar el precio no se asegura el ISIN`(): Unit = runBlocking<Unit> {
        val l = mercados("q=IE00B4L5Y983" to "isin-iwda", "q=iShares Core" to "nombre-iwda", "/spark" to 500).buscar("IE00B4L5Y983")
        assertEquals(listOf("IWDA.L", "IWDA.AS", "EUNL.DE", "SWDA.MI"), codigos(l)); assertEquals(listOf("IE00B4L5Y983", null, null, null), l.map { it.isin })
        assertEquals(listOf("IWDA.L"), codigos(mercados("q=IE00B4L5Y983" to "isin-iwda", "q=iShares Core" to 429).buscar("IE00B4L5Y983")))
    }
    @Test fun `dos acciones de la misma empresa no comparten ISIN`(): Unit = runBlocking<Unit> {
        assertEquals(listOf("VOW3.DE"), codigos(mercados("q=DE0007664039" to "isin-vw", "q=Volkswagen" to "nombre-vw").buscar("DE0007664039")))
        val l = mercados("q=US0378331005" to "isin-aapl", "q=Apple" to "nombre-aapl").buscar("US0378331005")
        assertEquals(listOf("AAPL" to "US0378331005", "APC.DE" to null), l.map { it.clave.codigo to it.isin })
    }
    @Test fun `un fondo por su ISIN`(): Unit = runBlocking<Unit> {
        val l = mercados("q=IE00BYX5NX33" to "isin-fondo").buscar("IE00BYX5NX33")
        assertEquals(Hallazgo("Fidelity MSCI World Index EUR P Acc", Clase.FONDO, fondo, null, "IE00BYX5NX33", "Fráncfort"), l[0])
        assertEquals("Fidelity MSCI World Index EUR P Acc", l[1].nombre); assertNull(l[1].sigla); assertEquals(1, pedidas.size)
        // en Stuttgart, Yahoo llama fondo a un ETF
        assertTrue(mercados("q=IE00BK5BQT80" to "isin-vwce").buscar("IE00BK5BQT80").all { it.clase == Clase.ETF })
    }
    @Test fun `por sigla, sin plataformas repetidas`(): Unit = runBlocking<Unit> {
        val l = mercados("q=iwda" to "sigla-iwda", "/search?query=iwda" to Consulta(200, """{"coins":[]}""")).buscar("iwda")
        assertEquals(listOf("IWDA.AS", "IWDA.L", "IWDAN.MX", "IWDA1.SN"), codigos(l)); assertTrue(l.all { it.isin == null })
    }
    @Test fun `las criptos salen de CoinGecko y pocas`(): Unit = runBlocking<Unit> {
        val l = mercados("finance/search" to "bitcoin-yahoo", "query=bitcoin" to "bitcoin-gecko").buscar("bitcoin")
        assertEquals(listOf("bitcoin", "BTCC-B.TO", "BTCC-U.TO", "IBIT", "bitcoin-cash", "bitcoin-cash-sv", "dog-go-to-the-moon-rune"), codigos(l))
        assertEquals(Hallazgo("Bitcoin", Clase.CRIPTO, bitcoin, "BTC"), l[0])
        val vacio = Consulta(200, """{"quotes":[]}""")
        assertEquals(listOf("cardano"), codigos(mercados("finance/search" to vacio, "query=ada" to "ada-gecko").buscar("ada")))
        // de las que están lejos en la lista, solo una y porque su sigla es justo lo escrito
        assertEquals(listOf("dog-with-apple-in-mouth"), codigos(mercados("finance/search" to vacio, "query=apple" to "apple-gecko").buscar("apple")))
        assertEquals(emptyList<String>(), codigos(mercados("finance/search" to vacio, "query=appl" to "apple-gecko").buscar("appl")))
    }
    @Test fun `buscar con una fuente caida`(): Unit = runBlocking<Unit> {
        assertEquals("bitcoin", mercados("query=bitcoin" to "bitcoin-gecko").buscar("bitcoin")[0].clave.codigo)
        assertEquals(3, mercados("finance/search" to "bitcoin-yahoo", "coingecko" to 429).buscar("bitcoin").size)
        falla { mercados().buscar("bitcoin") }; falla { mercados("" to 500).buscar("bitcoin") }; falla { mercados("" to Consulta(200, "<html>")).buscar("IE00B4L5Y983") }
        falla { mercados("" to Consulta(200, "[]")).buscar("algo") }
        pedidas.clear(); assertEquals(emptyList<Hallazgo>(), mercados().buscar("  ")); assertEquals(0, pedidas.size)
    }

    @Test fun `precio, cierre anterior y serie`(): Unit = runBlocking<Unit> {
        val m = mercados("/chart/IWDA.AS" to "grafica-iwda").poner(mapOf(iwda to dia("2025-12-26")), Mercado())
        assertEquals(Cotizacion(n("132.06"), "EUR", 1798117365000, n("131.27")), m.cotizaciones[iwda]); assertEquals(reloj, m.consultado)
        val s = m.series[iwda]!!
        // sin los nulos ni el de hoy, que aún se mueve, y sin el ruido de los decimales
        assertEquals(listOf("2025-12-24", "2025-12-29", "2025-12-30", "2025-12-31", "2026-12-17", "2026-12-22", "2026-12-23").map(::dia), s.puntos.map { it.dia })
        assertEquals(n("111.565"), s.puntos[1].precio); assertEquals(n("131.27"), s.puntos.last().precio); assertEquals("EUR", s.divisa)
    }
    @Test fun `un fondo va con retraso`(): Unit = runBlocking<Unit> {
        val c = mercados("/chart/" to "grafica-fondo").poner(mapOf(fondo to dia("2026-12-01")), Mercado()).cotizaciones[fondo]!!
        assertEquals(Cotizacion(n("14.5568"), "EUR", Instant.parse("2026-12-22T21:00:00Z").toEpochMilli(), n("14.5789")), c)
    }
    @Test fun `el valor de un fondo que ya esta en la serie manda sobre el resumen atrasado`(): Unit = runBlocking<Unit> {
        // Yahoo publica antes el del día 23 en la serie que en el resumen, que sigue en el 22
        val r = leer("grafica-fondo").replace("14.55679988861084,null]", "14.55679988861084,14.70680046081543]")
        val c = mercados("/chart/" to Consulta(200, r)).poner(mapOf(fondo to dia("2026-12-01")), Mercado()).cotizaciones[fondo]!!
        assertEquals(n("14.7068"), c.precio); assertEquals(n("14.5568"), c.anterior)
        assertEquals(dia("2026-12-23"), Instant.ofEpochMilli(c.momento).atZone(java.time.ZoneId.of("Europe/Madrid")).toLocalDate())
    }
    @Test fun `los peniques pasan a libras y Nueva York lleva su dia`(): Unit = runBlocking<Unit> {
        val vod = Clave(Fuente.YAHOO, "VOD.L"); val aapl = Clave(Fuente.YAHOO, "AAPL")
        val m = mercados("VOD.L" to "grafica-vod", "AAPL" to "grafica-aapl").poner(mapOf(vod to dia("2026-12-20"), aapl to dia("2026-12-20")), Mercado())
        assertEquals(Cotizacion(n("1.2705"), "GBP", 1798116488000, n("1.267")), m.cotizaciones[vod]); assertEquals("GBP", m.series[vod]!!.divisa); assertEquals(n("1.267"), m.series[vod]!!.puntos.last().precio)
        assertEquals(n("342.43"), m.cotizaciones[aapl]!!.anterior); assertEquals(dia("2026-12-23"), m.series[aapl]!!.puntos.last().dia)
    }
    @Test fun `sin historia vale el precio`(): Unit = runBlocking<Unit> {
        val sg = Clave(Fuente.YAHOO, "IE00BYX5NX33.SG"); val m = mercados("/chart/" to "grafica-sin-historia").poner(mapOf(sg to dia("2020-01-01")), Mercado())
        assertEquals(n("14.55"), m.cotizaciones[sg]!!.precio); assertNull(m.cotizaciones[sg]!!.anterior); assertNull(m.series[sg]); assertEquals(1, pedidas.size)
    }
    @Test fun `lo de hace mas de un ano, por semanas y una sola vez`(): Unit = runBlocking<Unit> {
        val x = mercados("interval=1wk" to "semanal-iwda", "interval=1d" to "grafica-iwda"); val claves = mapOf(iwda to dia("2022-01-03"))
        val m = x.poner(claves, Mercado()); val s = m.series[iwda]!!.puntos
        assertEquals(2, pedidas.size); assertEquals(Punto(dia("2021-12-24"), n("78.43")), s[0])
        assertEquals("cada día una vez y en orden", s.map { it.dia }.distinct().sorted(), s.map { it.dia })
        pedidas.clear(); assertEquals(s, x.poner(claves, m).series[iwda]!!.puntos); assertEquals(1, pedidas.size)
        // al día, solo pide las últimas semanas
        assertTrue(pedidas[0], "period1=${dia("2026-12-10").toEpochDay() * 86400}&" in pedidas[0])
    }
    @Test fun `si faltan los tramos viejos se vuelve a intentar`(): Unit = runBlocking<Unit> {
        val claves = mapOf(iwda to dia("2022-01-03")); val m = mercados("interval=1wk" to 500, "interval=1d" to "grafica-iwda").poner(claves, Mercado())
        assertEquals(dia("2025-12-24"), m.series[iwda]!!.puntos[0].dia)
        assertEquals(dia("2021-12-24"), mercados("interval=1wk" to "semanal-iwda", "interval=1d" to "grafica-iwda").poner(claves, m).series[iwda]!!.puntos[0].dia)
    }
    @Test fun `lo guardado no se pierde y lo muy viejo se aligera`(): Unit = runBlocking<Unit> {
        val lunes = dia("2024-01-01"); val vieja = Serie("EUR", (0L..13).map { Punto(lunes.plusDays(it), n("90")) } + Punto(dia("2026-12-16"), n("127")))
        val s = mercados("/chart/" to "grafica-iwda").poner(mapOf(iwda to lunes), Mercado(1, series = mapOf(iwda to vieja))).series[iwda]!!.puntos.map { it.dia }
        assertEquals(listOf("2024-01-07", "2024-01-14").map(::dia), s.take(2)); assertTrue(dia("2026-12-16") in s); assertEquals(dia("2026-12-23"), s.last())
        // si ahora cotiza en otra moneda, lo de antes no vale
        val otra = mercados("/chart/" to "grafica-iwda").poner(mapOf(iwda to lunes), Mercado(1, series = mapOf(iwda to vieja.copy(divisa = "USD")))).series[iwda]!!
        assertEquals("EUR", otra.divisa); assertFalse(dia("2026-12-16") in otra.puntos.map { it.dia })
    }

    @Test fun `las criptos, juntas y con todos sus decimales`(): Unit = runBlocking<Unit> {
        val x = mercados("/simple/price" to "cripto-precios", "/market_chart" to "cripto-historia"); val claves = mapOf(bitcoin to dia("2026-12-20"), pepe to dia("2026-12-20"))
        val m = x.poner(claves, Mercado())
        assertEquals(1, pedidas.count { "/simple/price" in it }); assertTrue("ids=bitcoin,pepe&" in pedidas[0]); assertEquals(3, pedidas.size)
        val c = m.cotizaciones[pepe]!!; assertEquals(n("0.000003596085648341778"), c.precio); assertEquals("EUR", c.divisa); assertEquals(1798144644000, c.momento)
        assertEquals(3.596085648341778e-6 / (1 - 0.021484882892028634), c.anterior!!.toDouble(), 1e-12)
        // la medianoche del 24 es el cierre del 23, y el último es de ahora mismo
        val s = m.series[pepe]!!.puntos; assertEquals(dia("2026-12-14") to dia("2026-12-23"), s.first().dia to s.last().dia); assertEquals(n("0.0000036370494"), s.last().precio)
        pedidas.clear(); val otra = x.poner(claves, m); assertEquals("la serie ya está", 1, pedidas.size); assertEquals(m.series, otra.series)
        // al día siguiente solo falta lo nuevo
        reloj += 86_400_000; pedidas.clear(); x.poner(claves, m); assertEquals(3, pedidas.size); assertTrue(pedidas[1], "days=3&" in pedidas[1])
    }
    @Test fun `una cripto no se pide sin fin aunque no haya tanta historia`(): Unit = runBlocking<Unit> {
        val x = mercados("/simple/price" to "cripto-precios", "/market_chart" to "cripto-historia"); val claves = mapOf(bitcoin to dia("2020-01-01"))
        val m = x.poner(claves, Mercado()); assertTrue(pedidas[1], "days=365&" in pedidas[1]); pedidas.clear(); x.poner(claves, m); assertEquals(1, pedidas.size)
        pedidas.clear(); x.poner(mapOf(bitcoin to dia("2019-01-01")), m); assertEquals("una compra más antigua sí la pide", 2, pedidas.size)
    }
    @Test fun `al volver a abrir, la historia de una cripto no se vuelve a pedir entera`(): Unit = runBlocking<Unit> {
        val ayer = dia("2026-12-23"); val guardado = Mercado(series = mapOf(bitcoin to Serie("EUR", listOf(Punto(ayer.minusDays(364), n("1")), Punto(ayer, n("2"))))))
        mercados("/simple/price" to "cripto-precios", "/market_chart" to "cripto-historia").poner(mapOf(bitcoin to dia("2020-01-01")), guardado)
        assertEquals("solo el precio de ahora", 1, pedidas.size)
    }
    @Test fun `notacion cientifica y precios imposibles`(): Unit = runBlocking<Unit> {
        suspend fun precio(t: String) = runCatching { mercados("/simple/price" to Consulta(200, """{"bitcoin":{"eur":$t,"last_updated_at":1798144644}}"""), "/market_chart" to 429).poner(mapOf(bitcoin to dia("2026-12-20")), Mercado()).cotizaciones[bitcoin] }.getOrNull()
        assertEquals(n("0.0000036"), precio("3.6e-06")!!.precio); assertEquals(n("45000"), precio("4.5E4")!!.precio); assertNull(precio("1")!!.anterior)
        for (t in listOf("0", "-1", "null", "NaN", "\"12\"", "1e999999999", "1e-999999", "{}")) assertNull(t, precio(t))
    }

    @Test fun `lo que falla conserva lo viejo`(): Unit = runBlocking<Unit> {
        val raro = Clave(Fuente.YAHOO, "NOEXISTE"); val c = Cotizacion(n("5"), "EUR", 1); val s = Serie("EUR", listOf(Punto(dia("2026-12-01"), n("5"))))
        val viejo = Mercado(1, mapOf(raro to c, bitcoin to c), mapOf(raro to s, bitcoin to s)); val claves = mapOf(raro to dia("2026-12-01"), iwda to dia("2026-12-01"), bitcoin to dia("2026-12-01"))
        val m = mercados("NOEXISTE" to Consulta(404, leer("no-existe")), "IWDA" to "grafica-iwda", "coingecko" to 429).poner(claves, viejo)
        assertEquals(c, m.cotizaciones[raro]); assertEquals(c, m.cotizaciones[bitcoin]); assertEquals(s, m.series[raro]); assertEquals(s, m.series[bitcoin]); assertEquals(n("132.06"), m.cotizaciones[iwda]!!.precio)
        assertEquals(n("45121.08649536447"), mercados("yahoo" to 500, "/simple/price" to "cripto-precios").poner(claves, viejo).cotizaciones[bitcoin]!!.precio)
        for (r in listOf<Any>(429, 500, Consulta(200, "<html>"), Consulta(200, "{}"), Consulta(200, leer("no-existe")))) falla { mercados("" to r).poner(claves, viejo) }
        falla { mercados().poner(claves, viejo) }
    }
    @Test fun `cada precio se cuenta segun llega`(): Unit = runBlocking<Unit> {
        val x = mercados("IWDA" to "grafica-iwda", "/simple/price" to "cripto-precios", "/market_chart" to "cripto-historia")
        val vistos = ArrayList<Mercado>()
        val m = x.poner(mapOf(iwda to dia("2026-12-01"), bitcoin to dia("2026-12-20")), Mercado(7)) { vistos += it }
        // primero las criptos, que vienen juntas; luego cada valor y luego cada historia
        assertEquals(listOf(setOf(bitcoin), setOf(bitcoin, iwda), setOf(bitcoin, iwda)), vistos.map { it.cotizaciones.keys })
        assertEquals(listOf(emptySet(), setOf(iwda), setOf(iwda, bitcoin)), vistos.map { it.series.keys })
        // a medias sigue tocando preguntar
        assertEquals(listOf(7L, 7L, 7L), vistos.map { it.consultado }); assertEquals(reloj, m.consultado)
        assertEquals(m.cotizaciones, vistos.last().cotizaciones); assertEquals(m.series, vistos.last().series)
    }
    @Test fun `si piden parar no se insiste`(): Unit = runBlocking<Unit> {
        val claves = (1..9).associate { Clave(Fuente.YAHOO, "X$it") to dia("2026-12-01") }
        falla { mercados("" to 429).poner(claves, Mercado()) }; assertEquals(1, pedidas.size)
        pedidas.clear(); falla { mercados().poner(claves, Mercado()) }; assertEquals(2, pedidas.size)
        pedidas.clear(); falla { mercados("" to 404).poner(claves, Mercado()) }; assertEquals(9, pedidas.size)
    }
    @Test fun `solo se envia el codigo`(): Unit = runBlocking<Unit> {
        val raro = Clave(Fuente.YAHOO, "A/B?c=1&d é"); var url = ""
        falla { Mercados({ url = it; Consulta(404, "") }, { reloj }).poner(mapOf(raro to dia("2026-12-01")), Mercado()) }
        assertTrue(url, url.startsWith("https://query1.finance.yahoo.com/v8/finance/chart/A%2FB%3Fc%3D1%26d%20%C3%A9?period1="))
        pedidas.clear(); assertEquals(reloj, mercados().poner(emptyMap(), Mercado()).consultado); assertEquals(0, pedidas.size)
    }
    @Test fun `cuando toca volver a preguntar`(): Unit = runBlocking<Unit> {
        val m = Mercado(1_000_000); assertFalse(caducado(m, 1_000_000)); assertFalse(caducado(m, 1_000_000 + 900_000)); assertTrue(caducado(m, 1_000_001 + 900_000)); assertTrue(caducado(m, 999_999)); assertTrue(caducado(Mercado(), reloj))
    }
}
