package com.suscripciones.calendario

import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.patrimonio.*
import org.junit.Assert.*
import org.junit.Test
import java.math.BigDecimal
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.time.LocalDate
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private val DIA = LocalDate.of(2026, 12, 1)
internal val FONDO = Activo(
    "a1", "Fondo «Mundo» ñ", Clase.FONDO, Fuente.YAHOO, "IWDA.AS", "IE00B4L5Y983", "IWDA",
    listOf(Operacion("o1", DIA, Movimiento.COMPRA, BigDecimal("12.3456789012345678901234567890"), BigDecimal("14.50"), 199), Operacion("o2", DIA.plusDays(3), Movimiento.VENTA, BigDecimal("1E+2"), BigDecimal("0.00000000000000001234"))),
    PrecioAMano(DIA, BigDecimal("15")), "una nota",
)
internal val MONEDA = Activo("a2", "Bitcoin", Clase.CRIPTO, Fuente.COINGECKO, "bitcoin")

/** AES de verdad, con la clave en memoria en vez de en el Keystore. */
internal class CifradorDePrueba : Cifrador {
    var clave = nueva(); var roto = false
    private fun nueva() = ByteArray(32).also { SecureRandom().nextBytes(it) }
    fun otraClave() { clave = nueva() }
    private fun con(modo: Int, iv: ByteArray) = Cipher.getInstance("AES/GCM/NoPadding").apply { if (roto) throw GeneralSecurityException(); init(modo, SecretKeySpec(clave, "AES"), GCMParameterSpec(128, iv)) }
    override fun cifrar(claro: ByteArray): ByteArray { val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }; return iv + con(Cipher.ENCRYPT_MODE, iv).doFinal(claro) }
    override fun descifrar(cifrado: ByteArray): ByteArray = con(Cipher.DECRYPT_MODE, cifrado.copyOf(12)).doFinal(cifrado, 12, cifrado.size - 12)
}
private class CajaDePrueba : Caja {
    val cosas = LinkedHashMap<String, String>(); var llena: (String) -> Boolean = { false }
    override fun leer(clave: String) = cosas[clave]
    override fun escribir(clave: String, valor: String?): Boolean { if (llena(clave)) return false; if (valor == null) cosas.remove(clave) else cosas[clave] = valor; return true }
}

class PatrimonioBovedaTest {
    private val caja = CajaDePrueba(); private val cifrador = CifradorDePrueba(); private val boveda = Boveda(caja, cifrador)
    private val p = Patrimonio(listOf(FONDO, MONEDA))
    private val mercado = Clave(Fuente.YAHOO, "IWDA.AS").let { c ->
        Mercado(1_766_000_000_123, mapOf(c to Cotizacion(BigDecimal("101.25"), "USD", 1_766_000_000_000, BigDecimal("100")), Clave(Fuente.COINGECKO, "bitcoin") to Cotizacion(BigDecimal("80000.1"), "EUR", 5)), mapOf(c to Serie("USD", listOf(Punto(DIA, BigDecimal("99.10")), Punto(DIA.plusDays(1), BigDecimal("100"))))))
    }

    @Test fun elPrimerUsoNoEsIlegible() { val l = boveda.leer(); assertEquals(Patrimonio(), l.patrimonio); assertFalse(l.ilegible); assertEquals(Mercado(), boveda.leerMercado()); assertNull(boveda.leerEnlace()) }
    @Test fun idaYVuelta() {
        assertTrue(boveda.guardar(p)); assertTrue(boveda.guardarMercado(mercado)); assertTrue(boveda.guardarEnlace("secreto"))
        val l = Boveda(caja, cifrador).leer(); assertFalse(l.ilegible); assertEquals(escribirPatrimonio(p), escribirPatrimonio(l.patrimonio))
        // 1E+2 vuelve como 100: para BigDecimal no son iguales, para quien compara copias sí
        assertNotEquals(p, l.patrimonio); assertTrue(igual(p, l.patrimonio)); assertEquals(MONEDA, l.patrimonio.activos[1])
        val o = l.patrimonio.activos[0].operaciones; assertEquals(FONDO.operaciones[0], o[0]); assertEquals(0, o[1].cantidad.compareTo(BigDecimal(100))); assertEquals(FONDO.operaciones[1].precio, o[1].precio)
        assertEquals(mercado, boveda.leerMercado()); assertEquals("secreto", boveda.leerEnlace())
        assertTrue(boveda.guardarEnlace(null)); assertNull(boveda.leerEnlace())
    }
    @Test fun loGuardadoNoSeLee() {
        boveda.guardar(p); boveda.guardarMercado(mercado); boveda.guardarEnlace("IE00B4L5Y983")
        assertEquals(setOf("wealth", "wealth-market", "wealth-cloud"), caja.cosas.keys)
        for (t in caja.cosas.values) for (forma in listOf(t, String(java.util.Base64.getDecoder().decode(t), Charsets.ISO_8859_1))) for (secreto in listOf("Mundo", "IE00B4L5Y983", "IWDA", "Bitcoin", "bitcoin", "assets")) assertFalse(secreto in forma)
        val antes = caja.cosas["wealth"]; boveda.guardar(p); assertNotEquals(antes, caja.cosas["wealth"])
    }
    @Test fun loIlegibleNoSePisa() {
        boveda.guardar(p); val antes = caja.cosas.toMap(); cifrador.roto = true
        assertTrue(boveda.leer().ilegible); assertFalse(boveda.guardar(Patrimonio())); assertEquals(antes, caja.cosas)
        // solo fallaba de momento
        cifrador.roto = false; assertFalse(boveda.leer().ilegible); assertTrue(boveda.guardar(Patrimonio()))
        cifrador.otraClave(); val otro = caja.cosas.toMap(); assertTrue(boveda.leer().ilegible)
        assertFalse(boveda.guardar(p)); assertFalse(boveda.guardarMercado(mercado)); assertFalse(boveda.guardarEnlace("x")); assertEquals(otro, caja.cosas)
        for (malo in listOf("no es base64", "AAAA")) { caja.cosas["wealth"] = malo; assertTrue(boveda.leer().ilegible); assertFalse(boveda.guardar(p)); assertEquals(malo, caja.cosas["wealth"]) }
    }
    @Test fun unMercadoIlegibleSeDescarta() { boveda.guardar(p); caja.cosas["wealth-market"] = "AAAA"; assertEquals(Mercado(), boveda.leerMercado()); assertTrue(boveda.guardarMercado(mercado)); assertEquals(mercado, boveda.leerMercado()) }
    @Test fun siNoHaySitioSeDice() { boveda.guardar(p); val antes = caja.cosas.toMap(); caja.llena = { true }; assertFalse(boveda.guardar(Patrimonio())); assertEquals(antes, caja.cosas) }
    @Test fun loQueNoSePodriaLeerNoSeGuarda() { boveda.guardar(p); val mala = MONEDA.copy(operaciones = listOf(FONDO.operaciones[0].copy(precio = BigDecimal("-1")))); assertFalse(boveda.guardar(Patrimonio(listOf(mala)))); assertTrue(igual(p, boveda.leer().patrimonio)) }

    @Test fun apartarDejaElOriginalYEmpiezaDeNuevo() {
        boveda.guardar(p); boveda.guardarMercado(mercado); boveda.guardarEnlace("x"); val original = caja.cosas["wealth"]; val vieja = cifrador.clave
        cifrador.otraClave(); assertTrue(boveda.apartar())
        val aparte = caja.cosas.keys.single(); assertTrue(Regex("wealth-damaged-\\d+").matches(aparte)); assertEquals(original, caja.cosas[aparte])
        assertFalse(boveda.leer().ilegible); assertEquals(Patrimonio(), boveda.leer().patrimonio); assertTrue(boveda.guardar(Patrimonio(listOf(MONEDA)))); assertEquals(listOf(MONEDA), boveda.leer().patrimonio.activos)
        // otra vez, y la primera sigue
        cifrador.otraClave(); assertTrue(boveda.apartar()); assertEquals(2, caja.cosas.size); assertEquals(original, caja.cosas[aparte])
        cifrador.clave = vieja; caja.cosas["wealth"] = original!!; assertTrue(igual(p, boveda.leer().patrimonio))
    }
    @Test fun siNoSePuedeApartarNoSeVaciaNada() {
        boveda.guardar(p); boveda.guardarEnlace("x"); assertFalse(boveda.apartar()); assertEquals(2, caja.cosas.size)
        cifrador.otraClave(); val antes = caja.cosas.toMap(); caja.llena = { "damaged" in it }; assertFalse(boveda.apartar()); assertEquals(antes, caja.cosas)
        // si se corta a medias, el enlace ya no está y lo ilegible sigue
        caja.llena = { it == "wealth" }; assertFalse(boveda.apartar()); assertFalse("wealth-cloud" in caja.cosas); assertTrue(boveda.leer().ilegible)
    }

    @Test fun leerEsEstricto() {
        val bueno = escribirPatrimonio(p); assertNotNull(leerPatrimonio(bueno))
        fun cambia(de: String, a: String) { assertTrue(de, de in bueno); assertNull("$de -> $a", leerPatrimonio(bueno.replaceFirst(de, a))) }
        cambia("\"format\":1", "\"format\":4"); cambia("\"format\":1", "\"format\":\"1\""); cambia("\"fund\"", "\"bond\""); cambia("\"yahoo\"", "\"otra\""); cambia("\"buy\"", "\"gift\""); cambia("2026-12-01", "2026-13-01")
        cambia("\"14.50\"", "14.50"); cambia("\"14.50\"", "\"1E+999999999\""); cambia("\"14.50\"", "\"-1\""); cambia("\"14.50\"", "\"\""); cambia("\"fee\":199", "\"fee\":1.5"); cambia("\"isin\":\"IE00B4L5Y983\"", "\"isin\":7"); cambia("\"id\":\"a1\",", "")
        for (malo in listOf(null, "", "{", "[]", "{}", """{"format":1}""", bueno.dropLast(1))) assertNull(leerPatrimonio(malo))
        assertEquals(Patrimonio(), leerPatrimonio(escribirPatrimonio(Patrimonio()))); assertNull(leerMercado(escribirMercado(mercado).replace("99.10", "NaN"))); assertNull(leerMercado(escribirMercado(mercado).replace("\"format\":1", "\"format\":2")))
    }
}
