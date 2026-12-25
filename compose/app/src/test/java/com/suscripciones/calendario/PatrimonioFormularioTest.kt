package com.suscripciones.calendario

import org.junit.Assert.assertFalse
import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.LocalDate

/** Apuntar, corregir y borrar compras y ventas. */
class PatrimonioFormularioTest {
    private val hoy = LocalDate.of(2026, 12, 24)
    private fun n(t: String) = BigDecimal(t)
    private fun igual(esperado: String, real: BigDecimal?) = assertTrue("esperaba $esperado y es $real", real != null && n(esperado).compareTo(real) == 0)
    private fun op(id: String, hace: Long, tipo: Movimiento, cantidad: String, precio: String = "10", comision: Long = 0) = Operacion(id, hoy.minusDays(hace), tipo, n(cantidad), n(precio), comision)
    private fun activo(vararg ops: Operacion) = Activo("a", "Mundo", Clase.ETF, Fuente.YAHOO, "MUNDO.AS", operaciones = ops.toList())
    private val compra = op("c", 20, Movimiento.COMPRA, "10"); private val venta = op("v", 10, Movimiento.VENTA, "6")
    private val mundo = Hallazgo("Mundo", Clase.ETF, Clave(Fuente.YAHOO, "MUNDO.AS"), "MUNDO", "XX0000000001")
    private fun nuevo(cantidad: String = "2", importe: String = "10") = FormularioInversion(hallazgo = mundo, dia = hoy, cantidad = cantidad, importe = importe)
    private fun vista(f: FormularioInversion) = vistaDe(f, hoy, "nueva")
    private fun ids(): () -> String { var i = 0; return { "id${i++}" } }
    private fun f(a: Activo, tipo: Movimiento, cantidad: String, hace: Long = 0) = formularioDe(a, tipo, hoy).copy(cantidad = cantidad, importe = "10", dia = hoy.minusDays(hace))

    @Test fun leer() {
        for ((t, v) in listOf(
            "1.234,56" to "1234.56", "1234,56" to "1234.56", "1234.56" to "1234.56", "0,00012" to "0.00012", "0.00012" to "0.00012", "1.234.567,8" to "1234567.8", " 12 € " to "12", "1\u00a0234,5\u00a0€" to "1234.5",
            // con tres cifras detrás, el punto es de miles, como en leerImporte; salvo que delante haya un cero
            "1.234" to "1234", "12.345" to "12345", "0.123" to "0.123", "1,234" to "1.234", "1.2345" to "1.2345", "0,123456789012345678" to "0.123456789012345678",
        )) igual(v, leerDecimal(t))
        for (t in listOf("", "0", "0,00", "-1", "abc", "1,2,3", "1.23.456", "1,234.56", "12,", "1e5", ".", "9".repeat(40))) assertNull(t, leerDecimal(t))
    }

    @Test fun losSaldos() {
        assertEquals(125_030L, leerSaldo("1.250,30")); assertEquals(0L, leerSaldo("0")); assertEquals(0L, leerSaldo("0,00")); for (t in listOf("", "-5", "x")) assertNull(t, leerSaldo(t))
    }
    @Test fun lasCuentasSeGuardanYLoDeAntesSigueIgual() {
        val a = activo(compra); val sin = escribirPatrimonio(Patrimonio(listOf(a))); assertTrue(sin.startsWith("{\"format\":1,\"assets\"")); assertEquals(Patrimonio(listOf(a)), leerPatrimonio(sin))
        val p = Patrimonio(listOf(a), listOf(Cuenta("x", "bbva", "Nómina", 125_030, hoy), Cuenta("y", null, "Caja", 0, hoy))); val t = escribirPatrimonio(p)
        assertTrue(t.startsWith("{\"format\":2")); assertEquals(p, leerPatrimonio(t)); assertEquals(125_030L, p.enBancos)
        assertNull(leerPatrimonio(t.replace("125030", "-1"))); assertNull(leerPatrimonio(t.replace("\"format\":2", "\"format\":5")))
    }

    @Test fun escribir() {
        assertEquals("12,3456", textoCantidad(n("12.345600"))); assertEquals("100", textoCantidad(n("1E+2"))); assertEquals("0", textoCantidad(n("0.000"))); assertEquals("0,00000001", textoCantidad(n("1E-8"))); assertEquals("1234,5", textoCantidad(n("1234.5"))); assertEquals("12.345,5", textoCantidad(n("12345.5")))
        assertEquals("45.170,00\u00a0€", textoPrecio(n("45170"))); assertEquals("14,5568\u00a0€", textoPrecio(n("14.5568"))); assertEquals("0,00001234\u00a0€", textoPrecio(n("0.00001234"))); assertEquals("14,50\u00a0€", textoPrecio(n("14.5")))
        assertEquals("33,3333\u00a0€", textoPrecio(n("33.3333333333333333"))); assertEquals("1234,57\u00a0€", textoPrecio(n("1234.5678"))); assertEquals("0,00\u00a0€", textoPrecio(n("0"))); assertEquals("0,50\u00a0€", textoPrecio(n("0.5"))); assertEquals("1,00\u00a0€", textoPrecio(n("0.99999")))
    }

    @Test fun compraNueva() {
        val v = vista(nuevo("2,5", "100").copy(comision = "1,50"))
        assertEquals(Operacion("nueva", hoy, Movimiento.COMPRA, n("2.5"), n("100"), 150), v.operacion); assertEquals("Total: 251,50\u00a0€ con comisión", v.calculo); assertNull(v.disponible)
        assertEquals("Total: 20,00\u00a0€", vista(nuevo()).calculo)
        for (c in listOf("", "0", "0,00")) assertEquals(0L, vista(nuevo().copy(comision = c)).operacion!!.comision)
    }

    @Test fun conElTotal() {
        val v = vista(nuevo("3", "100").copy(modo = Modo.TOTAL)); val precio = v.operacion!!.precio
        assertTrue(precio.precision() >= 12); assertTrue((precio * n("3") - n("100")).abs() < n("0.0000001")); assertEquals("Sale a 33,3333\u00a0€ cada una", v.calculo)
        igual("12.5", vista(nuevo("8", "100").copy(modo = Modo.TOTAL)).operacion!!.precio)
    }

    @Test fun conElTotalYElPrecio() {
        fun de(total: String, precio: String, clase: Clase = Clase.FONDO) = FormularioInversion(hallazgo = mundo, clase = clase, dia = hoy, modo = Modo.CALCULADA, importe = total, otro = precio)
        val v = vista(de("236,41", "71,176")); igual("3.32", v.operacion!!.cantidad); assertEquals("Participaciones: 3,32, por 236,30\u00a0€", v.calculo)
        assertEquals("lo que da para 3,32", 23630L, posicionDe(activo(v.operacion!!), Mercado(), null, hoy).puesto)
        igual("3.3215", vista(de("236,41", "71,176").copy(decimales = 4)).operacion!!.cantidad); igual("0.00163385", vista(de("100", "61205", Clase.CRIPTO)).operacion!!.cantidad)
        assertNotNull(vista(de("0,10", "71,176")).falloCantidad); assertNotNull(vista(de("100", "")).falloPrecio); assertNotNull(vista(de("", "10")).falloImporte); assertNull(vista(de("100", "")).operacion)
        assertNull(vista(de("999999999", "0,000000000000000000000000000001").copy(decimales = 8)).operacion)
    }
    @Test fun lasSieteComprasCuadranConElBanco() {
        val ops = listOf("3.32" to "71.176", "1.67" to "71.687", "1.79" to "83.66", "1.82" to "82.383", "0.06" to "81.561", "1.24" to "81.221", "2.39" to "83.392").mapIndexed { i, (q, p) -> op("o$i", 100L - i, Movimiento.COMPRA, q, p) }
        val a = activo(*ops.toTypedArray()); val p = posicionDe(a, Mercado(0, mapOf(a.clave!! to Cotizacion(n("84.6266"), "EUR", 0))), null, hoy)
        igual("12.29", p.cantidad); assertEquals(104006L, p.valor)
    }
    @Test fun alCambiarLoQueSeSabeCadaImporteSigueEnSuSitio() {
        val f = formularioDe(activo(compra), Movimiento.COMPRA, hoy, compra); assertEquals("10", f.importe)
        val t = f.copy(cantidad = "", otro = "").con(Modo.TOTAL); assertEquals("", t.importe); assertEquals("10", t.otro); assertEquals(t.copy(modo = Modo.CALCULADA), t.con(Modo.CALCULADA)); assertEquals(f.copy(cantidad = "", otro = ""), t.con(Modo.CALCULADA).con(Modo.PRECIO))
        // lo apuntado con el total se corrige con el total, y sin tocarlo queda igual
        val o = vista(nuevo("3.32", "236,41").copy(modo = Modo.TOTAL)).operacion!!; val g = formularioDe(activo(o), Movimiento.COMPRA, hoy, o)
        assertEquals(Modo.TOTAL, g.modo); assertEquals("236,41", g.importe); assertEquals(o, vista(g).operacion)
    }
    @Test fun unaCompraDeUnFondoSeCorrigePorElTotal() {
        // 7 € entre 0,02 dan 350 justos: antes se abría por el precio y el total salía vacío
        val fondo = { o: Operacion -> Activo("f", "Fondo", Clase.FONDO, Fuente.A_MANO, operaciones = listOf(o)) }
        val o = op("x", 100, Movimiento.COMPRA, "0.02", "350"); val f = formularioDe(fondo(o), Movimiento.COMPRA, hoy, o)
        assertEquals(Modo.TOTAL, f.modo); assertEquals("7", f.importe); assertEquals("350", f.otro); assertEquals(o, vista(f).operacion)
        val p = f.con(Modo.PRECIO); assertEquals("350", p.importe); assertEquals(f, p.con(Modo.TOTAL)); assertEquals(o, vista(p).operacion)
        // lo que se cambia por un lado se nota en el otro
        assertEquals("250", f.copy(importe = "5").con(Modo.PRECIO).importe); assertEquals("10,5", p.copy(cantidad = "0,03").con(Modo.TOTAL).importe)
        igual("262.5", vista(f.copy(importe = "5,25")).operacion!!.precio)
        // apuntada por el precio, sin tocar nada se queda igual aunque el total se redondee
        val q = op("y", 50, Movimiento.COMPRA, "3.32", "71.176"); val g = formularioDe(fondo(q), Movimiento.COMPRA, hoy, q); assertEquals("236,3", g.importe); assertEquals(q, vista(g).operacion)
    }
    @Test fun avisaSiNoCuadraConElPrecioDeEseDia() {
        val dia = LocalDate.of(2026, 1, 9); val s = Serie("EUR", listOf(Punto(dia.minusDays(1), n("258.26")), Punto(dia, n("258.8399963")), Punto(dia.plusDays(3), n("260.44"))))
        fun o(cantidad: String, total: String, d: LocalDate = dia) = Operacion("x", d, Movimiento.COMPRA, n(cantidad), n(total).divide(n(cantidad), 16, java.math.RoundingMode.HALF_UP))
        igual("258.84", precioQueNoCuadra(o("0.02", "20"), s)); igual("0.0773", cuantasSalen(o("0.02", "20"), n("258.84")))
        // redondeada por el banco, o un precio parecido: no molesta
        assertNull(precioQueNoCuadra(o("0.08", "20"), s)); assertNull(precioQueNoCuadra(o("0.0773", "20"), s)); assertNull(precioQueNoCuadra(o("1", "240"), s)); assertNull(precioQueNoCuadra(o("0.03", "7"), s))
        // un sábado vale lo del viernes; sin precio de esos días, o en otra moneda, no se dice nada
        igual("258.84", precioQueNoCuadra(o("0.02", "20", dia.plusDays(1)), s)); assertNull(precioQueNoCuadra(o("0.02", "20", dia.minusDays(5)), s)); assertNull(precioQueNoCuadra(o("0.02", "20", dia.plusDays(30)), s)); assertNull(precioQueNoCuadra(o("0.02", "20"), s.copy(divisa = "USD"))); assertNull(precioQueNoCuadra(o("0.02", "20"), null))
        // con un toque sale la cantidad
        val f = FormularioInversion(hallazgo = mundo, clase = Clase.FONDO, dia = dia, cantidad = "0,02", modo = Modo.TOTAL, importe = "20").conPrecio(n("258.8400")); assertEquals(Modo.CALCULADA, f.modo); assertEquals("258,84", f.otro)
        igual("0.07", vista(f.copy(decimales = 2)).operacion!!.cantidad); igual("0.0772", vista(f.copy(decimales = 4)).operacion!!.cantidad); assertNull(precioQueNoCuadra(vista(f.copy(decimales = 2)).operacion!!, s))
    }
    @Test fun comoLaOrdenDelBanco() {
        // se piden 20 €; el banco da 0,07 a 260,44 y cobra 18,23
        val fondo = { o: Operacion -> Activo("f", "Fondo", Clase.FONDO, Fuente.A_MANO, operaciones = listOf(o)) }
        fun igualQueElBanco(o: Operacion) { igual("0.07", o.cantidad); igual("260.44", o.visto); assertEquals(1823L, posicionDe(fondo(o), Mercado(), null, hoy).puesto) }
        val f = FormularioInversion(hallazgo = mundo, clase = Clase.FONDO, dia = hoy, modo = Modo.CALCULADA, importe = "20", otro = "260,44", decimales = 2); val o = vista(f).operacion!!
        igualQueElBanco(o); assertEquals("Participaciones: 0,07, por 18,23\u00a0€", vista(f).calculo)
        igualQueElBanco(vista(f.copy(modo = Modo.PRECIO, cantidad = "0,07", importe = "260,44", otro = "")).operacion!!)
        // por cualquier lado sale lo mismo, también dando la vuelta con el neto
        val t = f.con(Modo.TOTAL); assertEquals("0,07", t.cantidad); assertEquals("18,23", t.importe); igualQueElBanco(vista(t).operacion!!); igualQueElBanco(vista(t.con(Modo.CALCULADA)).operacion!!); igualQueElBanco(vista(f.con(Modo.PRECIO)).operacion!!)
        val g = formularioDe(fondo(o), Movimiento.COMPRA, hoy, o); assertEquals(Modo.TOTAL, g.modo); assertEquals("18,23", g.importe); assertEquals(o, vista(g).operacion)
        // solo con las participaciones y el neto
        val neta = vista(f.copy(modo = Modo.TOTAL, cantidad = "0,07", importe = "18,23", otro = "")).operacion!!; assertEquals(1823L, posicionDe(fondo(neta), Mercado(), null, hoy).puesto)
        // la que guardó la 3.6 se lee, se abre como se escribió y al guardarla queda bien
        val v = op("x", 100, Movimiento.COMPRA, "0.08", "250").copy(cotizado = n("260.44")); val p = Patrimonio(listOf(fondo(v))); assertEquals(p, leerPatrimonio(escribirPatrimonio(p)))
        val h = formularioDe(fondo(v), Movimiento.COMPRA, hoy, v); assertEquals(Modo.CALCULADA, h.modo); assertEquals("20", h.importe); assertEquals("260,44", h.otro); assertEquals(2, h.decimales)
        val c = apuntar(p, h, hoy) { "n" }.activos[0].operaciones[0]; igualQueElBanco(c); assertNull(c.cotizado)
    }
    @Test fun avisaSiElImporteEsElPedido() {
        val dia = LocalDate.of(2026, 1, 9); val s = Serie("EUR", listOf(Punto(dia, n("258.8399963")), Punto(dia.plusDays(3), n("260.4400024")), Punto(dia.plusDays(4), n("262.17"))))
        fun o(cantidad: String, precio: String) = Operacion("x", dia, Movimiento.COMPRA, n(cantidad), n(precio))
        val cortada = o("0.07", "285.7142857142857"); assertNull("la cantidad está bien", precioQueNoCuadra(cortada, s)); assertTrue(esElImportePedido(cortada, Clase.FONDO, s))
        val pedida = o("0.08", "250"); assertTrue(esElImportePedido(pedida, Clase.FONDO, s))
        // el neto, unos euros justos que sí salen, más decimales, otra clase, una venta o sin precios: nada
        assertFalse(esElImportePedido(o("0.07", "260.44"), Clase.FONDO, s)); assertFalse(esElImportePedido(o("0.5", "260"), Clase.FONDO, Serie("EUR", listOf(Punto(dia, n("260")))))); assertFalse(esElImportePedido(o("0.0768", "260.4166666666667"), Clase.FONDO, s))
        assertFalse(esElImportePedido(pedida, Clase.ETF, s)); assertFalse(esElImportePedido(pedida.copy(tipo = Movimiento.VENTA), Clase.FONDO, s)); assertFalse(esElImportePedido(pedida, Clase.FONDO, null)); assertFalse(esElImportePedido(pedida, Clase.FONDO, Serie("EUR", emptyList())))
    }
    @Test fun losNombresEnteros() {
        for ((de, a) in listOf(
            "Vanguard Em Mkts Stk Idx € Acc" to "Vanguard Emerging Markets Stock Index EUR Acc", "Vanguard U.S. 500 Stk Idx € Acc" to "Vanguard U.S. 500 Stock Index EUR Acc", "Vanguard €pean Stk Idx € Acc" to "Vanguard European Stock Index EUR Acc",
            "Vanguard € Govt Bd Idx € Acc" to "Vanguard Euro Government Bond Index EUR Acc", "Vanguard Glb Small-Cp Idx € Acc" to "Vanguard Global Small-Cap Index EUR Acc", "Vanguard Global Bd Idx EUR H Acc" to "Vanguard Global Bond Index EUR Hedged Acc",
            "iShares Dev Wld Idx (IE) S Acc EUR" to "iShares Developed World Index (IE) S Acc EUR", "iShares Core MSCI World UCITS ETF USD (Acc)" to "iShares Core MSCI World UCITS ETF USD (Acc)",
        )) { assertEquals(a, nombreEntero(de, Clase.FONDO)); assertEquals(a, nombreEntero(a, Clase.FONDO)) }
        assertEquals("Inv AB", nombreEntero("Inv AB", Clase.ACCION))
        // los ya guardados, también; los que puso la persona, no
        fun leido(fuente: Fuente) = Activo("a", "Mi Stk", Clase.FONDO, fuente, if (fuente == Fuente.YAHOO) "X" else null, operaciones = listOf(compra)).let { leerPatrimonio(escribirPatrimonio(Patrimonio(listOf(it))))!!.activos[0].nombre }
        assertEquals("Mi Stock", leido(Fuente.YAHOO)); assertEquals("Mi Stk", leido(Fuente.A_MANO))
    }
    @Test fun losDecimalesDeCadaClase() {
        assertEquals(2, decimalesDe(Clase.FONDO)); assertEquals(8, decimalesDe(Clase.CRIPTO)); assertEquals(3, decimalesDe(Clase.FONDO, activo(op("x", 1, Movimiento.COMPRA, "1.234")))); assertEquals(8, decimalesDe(Clase.FONDO, activo(op("x", 1, Movimiento.COMPRA, "0.123456789"))))
    }

    @Test fun loQueFalta() {
        val v = vista(FormularioInversion(dia = hoy.plusDays(1), comision = "x"))
        assertNull(v.operacion); assertNull(v.calculo)
        for (fallo in listOf(v.falloNombre, v.falloCantidad, v.falloImporte, v.falloComision, v.falloDia)) assertNotNull(fallo)
        val bien = vista(nuevo()); for (fallo in listOf(bien.falloNombre, bien.falloCantidad, bien.falloImporte, bien.falloComision, bien.falloDia)) assertNull(fallo)
        assertNotNull(vista(nuevo("999999999999999", "999999999999999")).falloImporte)
    }

    @Test fun ventas() {
        val a = activo(compra)
        val v = vista(f(a, Movimiento.VENTA, "4").copy(comision = "1")); assertNotNull(v.operacion); igual("10", v.disponible); assertEquals("Total: 39,00\u00a0€ sin la comisión", v.calculo)
        assertNotNull(vista(f(a, Movimiento.VENTA, "10")).operacion)
        val pasada = vista(f(a, Movimiento.VENTA, "10,0001")); assertNull(pasada.operacion); assertEquals("Ese día tenías 10: pon 10 o menos", pasada.falloCantidad)
        val antes = vista(f(a, Movimiento.VENTA, "1", 21)); assertNull(antes.operacion); igual("0", antes.disponible); assertNotNull(antes.falloCantidad)
        assertNotNull(vista(f(a, Movimiento.VENTA, "1", 20)).operacion)
        assertNotNull(vista(f(a, Movimiento.VENTA, "1").copy(comision = "11")).falloComision)
        assertNull(vista(nuevo().copy(tipo = Movimiento.VENTA)).operacion)
    }

    @Test fun unaVentaAntiguaNoDejaSinNadaALaDeDespues() {
        val v = vista(f(activo(compra, venta), Movimiento.VENTA, "5", 15))
        assertNull(v.operacion); igual("10", v.disponible); assertEquals("Después vendiste más: pon 4 o menos", v.falloCantidad)
        assertNotNull(vista(f(activo(compra, venta), Movimiento.VENTA, "4", 15)).operacion)
    }

    @Test fun corregir() {
        val a = activo(compra, venta); fun con(o: Operacion, f: (FormularioInversion) -> FormularioInversion) = vista(f(formularioDe(a, o.tipo, hoy, o)))
        assertEquals("Después vendiste más: pon 6 o más", con(compra) { it.copy(cantidad = "5") }.falloCantidad)
        assertNotNull(con(compra) { it.copy(cantidad = "6") }.operacion)
        val tarde = con(compra) { it.copy(dia = hoy.minusDays(9)) }; assertNull(tarde.operacion); assertNotNull(tarde.falloDia); assertNull(tarde.falloCantidad)
        assertNotNull(con(compra) { it.copy(dia = hoy.minusDays(10)) }.operacion)
        // lo que se corrige no cuenta como ya vendido
        val v = con(venta) { it.copy(cantidad = "10") }; igual("10", v.disponible); assertEquals("v", v.operacion!!.id)
        assertNull(con(compra) { it.copy(tipo = Movimiento.VENTA) }.operacion)
    }

    @Test fun corregirSinTocarNadaLaDejaIgual() {
        for (o in listOf(
            compra, op("x", 3, Movimiento.COMPRA, "1234.500", "45170.10", 1234), op("x", 3, Movimiento.COMPRA, "1E+3", "0.000012340", 5), op("x", 3, Movimiento.COMPRA, "0.123456789", "33.33333333333333333333333333333333", 100_000_000_00),
            vista(nuevo("3", "100").copy(modo = Modo.TOTAL)).operacion!!,
        )) {
            val a = activo(o); val f = formularioDe(a, Movimiento.COMPRA, hoy, o)
            assertEquals(o, vista(f).operacion); assertEquals(Patrimonio(listOf(a)), apuntar(Patrimonio(listOf(a)), f, hoy, ids()))
        }
        val a = activo(compra, venta); assertEquals(venta, vista(formularioDe(a, Movimiento.COMPRA, hoy, venta)).operacion)
    }

    @Test fun apuntarUnoNuevoYLuegoOtraVez() {
        val id = ids(); val p = apuntar(Patrimonio(), nuevo(), hoy, id); val a = p.activos.single()
        assertEquals(mundo.clave, a.clave); assertEquals("XX0000000001", a.isin); assertEquals("MUNDO", a.sigla); assertEquals(1, a.operaciones.size); assertTrue(a.id != a.operaciones[0].id)
        val q = apuntar(p, nuevo("3"), hoy, id); assertEquals(1, q.activos.size); assertEquals(a.id, q.activos[0].id); assertEquals(2, q.activos[0].operaciones.size); assertEquals(3, (q.activos[0].operaciones.map { it.id } + a.id).distinct().size)
        // vender algo buscado que ya se tiene también vale
        assertEquals(3, apuntar(q, nuevo("5").copy(tipo = Movimiento.VENTA), hoy, id).activos[0].operaciones.size)
    }

    @Test fun apuntarUnoPropio() {
        val a = apuntar(Patrimonio(), nuevo().copy(hallazgo = null, nombre = " Plan ", clase = Clase.OTRO), hoy, ids()).activos.single()
        assertEquals("Plan", a.nombre); assertEquals(Clase.OTRO, a.clase); assertEquals(Fuente.A_MANO, a.fuente); assertNull(a.clave); assertNull(a.aMano)
    }

    @Test fun apuntarCorrigeEnSuSitioYNoHaceNadaSiNoVale() {
        val a = activo(compra, venta); val p = Patrimonio(listOf(a))
        val q = apuntar(p, formularioDe(a, Movimiento.COMPRA, hoy, compra).copy(cantidad = "8"), hoy, ids())
        assertEquals(listOf("c", "v"), q.activos[0].operaciones.map { it.id }); igual("8", q.activos[0].operaciones[0].cantidad)
        assertSame(p, apuntar(p, formularioDe(a, Movimiento.COMPRA, hoy, compra).copy(cantidad = "5"), hoy, ids()))
        // el formulario se abrió con una copia vieja: cuenta lo que hay ahora
        assertSame(p, apuntar(p, f(activo(compra), Movimiento.VENTA, "5"), hoy, ids()))
        assertEquals(Patrimonio(), apuntar(Patrimonio(), f(a, Movimiento.COMPRA, "1"), hoy, ids()))
        val sin = Patrimonio(listOf(activo(compra))); assertSame(sin, apuntar(sin, formularioDe(a, Movimiento.VENTA, hoy, venta), hoy, ids()))
    }

    @Test fun borrar() {
        val a = activo(compra, venta)
        assertNull(sinOperacion(a, "c")); assertEquals(listOf(compra), sinOperacion(a, "v")!!.operaciones)
        assertEquals(2, sinOperacion(activo(compra, venta, op("d", 11, Movimiento.COMPRA, "6")), "c")!!.operaciones.size)
        // cuadra al final, pero el día de la venta aún no se tenía
        assertNull(sinOperacion(activo(compra, venta, op("d", 9, Movimiento.COMPRA, "6")), "c"))
    }
}
