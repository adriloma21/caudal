package com.suscripciones.calendario

import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.objeto
import com.suscripciones.calendario.datos.texto
import com.suscripciones.calendario.patrimonio.*
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.Base64

class PatrimonioSobreTest {
    private val claro = "IE00B4L5Y983 ñ €"; private val llave = runBlocking { nuevaLlave("contraseña larga", 1000) }; private val sobre = runBlocking { cerrar(claro, llave) }
    private inline fun falla(f: () -> Unit) = try { f(); null } catch (e: FalloSobre) { e.que }
    private fun con(clave: String, valor: JsonElement) = JsonObject(analizar(sobre).objeto()!! + (clave to valor)).toString()
    /** Como lo abriría quien solo sabe la contraseña. */
    private suspend fun abrir(texto: String, contrasena: String = "contraseña larga") = leerSobre(texto).let { it.abrir(derivar(contrasena, it.sal, it.iteraciones)) }

    @Test fun idaYVuelta(): Unit = runBlocking<Unit> { assertEquals(claro, leerSobre(sobre).abrir(llave)); assertEquals(claro, abrir(sobre)); assertFalse("IE00" in sobre) }
    @Test fun cadaVezEsDistinto(): Unit = runBlocking<Unit> {
        val varios = List(50) { analizar(cerrar(claro, llave)).objeto()!! }; assertEquals(50, varios.map { it["iv"].texto() }.toSet().size); assertEquals(50, varios.map { it["data"].texto() }.toSet().size)
        assertFalse(nuevaLlave("contraseña larga", 1000).sal.contentEquals(llave.sal))
    }
    /** Un caso conocido (los de RFC 6070, pasados a SHA-256), para que otro móvil u otra versión de Android saque lo mismo. */
    @Test fun laClaveEsLaDelEstandar(): Unit = runBlocking<Unit> { assertEquals("348c89dbcbd32b2f32d814b8116e84cf2b17347ebc1800181c4e2a1fb8dd53e1", derivar("passwordPASSWORDpassword", "saltSALTsaltSALTsaltSALTsaltSALTsalt".toByteArray(), 4096).bytes.joinToString("") { "%02x".format(it) }) }
    @Test fun contrasenaMala(): Unit = runBlocking<Unit> { assertEquals(Rotura.NO_ABRE, falla { abrir(sobre, "contraseña Larga") }); assertEquals(Rotura.NO_ABRE, falla { leerSobre(sobre).abrir(nuevaLlave("contraseña larga", 1000)) }) }
    @Test fun laEneEsLaMismaEnTodosLosTeclados(): Unit = runBlocking<Unit> { assertEquals(claro, abrir(sobre, "contrasen\u0303a larga")); assertTrue(esCorta("n\u0303".repeat(9))); assertFalse(esCorta("ñ".repeat(10))); assertTrue(esCorta("123456789")) }
    @Test fun nadaSePuedeTocar(): Unit = runBlocking<Unit> {
        for (clave in listOf("salt", "iv", "data")) {
            val b = Base64.getDecoder().decode(analizar(sobre).objeto()!![clave].texto())
            for (i in b.indices) { val otro = b.copyOf().also { it[i] = (it[i].toInt() xor 1).toByte() }; assertEquals("$clave $i", Rotura.NO_ABRE, falla { abrir(con(clave, JsonPrimitive(Base64.getEncoder().encodeToString(otro)))) }) }
            assertEquals(clave, Rotura.ILEGIBLE, falla { abrir(con(clave, JsonPrimitive("%%"))) }); assertEquals(clave, Rotura.ILEGIBLE, falla { abrir(con(clave, JsonPrimitive(""))) })
        }
        assertEquals(Rotura.NO_ABRE, falla { abrir(con("iterations", JsonPrimitive(1001))) })
        // aunque se tenga la clave buena, las iteraciones de fuera tienen que ser las suyas
        assertEquals(Rotura.NO_ABRE, falla { leerSobre(con("iterations", JsonPrimitive(2000))).abrir(Llave(llave.sal, 2000, llave.bytes)) })
        for (n in listOf(999L, 0L, -1L, 5_000_001L, 4_294_968_296L)) assertEquals(Rotura.ILEGIBLE, falla { leerSobre(con("iterations", JsonPrimitive(n))) })
        assertEquals(Rotura.ILEGIBLE, falla { leerSobre(con("kdf", JsonPrimitive("PBKDF2-HMAC-SHA1"))) }); assertEquals(Rotura.ILEGIBLE, falla { leerSobre(con("format", JsonPrimitive(0))) })
    }
    @Test fun unoMasNuevoSeDistingue(): Unit = runBlocking<Unit> { assertEquals(Rotura.MAS_NUEVO, falla { leerSobre(con("format", JsonPrimitive(2))) }); assertEquals(Rotura.MAS_NUEVO, falla { leerSobre("""{"format":7}""") }) }
    @Test fun loQueNoEsUnSobre(): Unit = runBlocking<Unit> { for (t in listOf("", "{", "[]", "{}", """{"format":1}""", sobre.dropLast(1))) assertEquals(Rotura.ILEGIBLE, falla { leerSobre(t) }) }
}
