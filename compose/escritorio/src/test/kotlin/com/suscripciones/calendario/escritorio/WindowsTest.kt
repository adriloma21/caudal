package com.suscripciones.calendario.escritorio

import java.security.GeneralSecurityException
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Lo que solo se puede probar en un Windows de verdad; en otro sistema se salta. */
class WindowsTest {
    @get:Rule val temporal = TemporaryFolder()

    @Test fun dpapiCifraYSoloAbreLoSuyo() {
        assumeTrue(enWindows)
        val cifrado = CifradorDeWindows("patrimonio")
        val claro = "Netflix 12,99 €".toByteArray()
        val cerrado = cifrado.cifrar(claro)
        assertFalse(String(cerrado, Charsets.ISO_8859_1).contains("Netflix"))
        assertArrayEquals(claro, cifrado.descifrar(cerrado))
        // otra sal no lo abre, ni se abre si se toca un byte
        assertTrue(runCatching { CifradorDeWindows("otra").descifrar(cerrado) }.isFailure)
        cerrado[cerrado.size - 1] = (cerrado.last() + 1).toByte()
        assertTrue(runCatching { cifrado.descifrar(cerrado) }.isFailure)
    }
    @Test fun laCajaGuardaEnElDiscoDeWindows() {
        assumeTrue(enWindows)
        val caja = CajaDeArchivos(temporal.root.toPath(), CifradorDeWindows())
        assertTrue(caja.escribir("data", "uno")); assertTrue(caja.escribir("data", "dos"))
        assertEquals("dos", caja.leer("data"))
    }
}
