package com.suscripciones.calendario.escritorio

import com.suscripciones.calendario.patrimonio.Cifrador
import java.security.GeneralSecurityException
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class CajaTest {
    @get:Rule val temporal = TemporaryFolder()
    // en Windows cifra la cuenta del usuario; aquí, algo reconocible y reversible
    private var cerrojo: Byte = 0x5a
    private val cifrado = object : Cifrador {
        override fun cifrar(claro: ByteArray) = byteArrayOf(cerrojo) + claro.map { (it.toInt() xor cerrojo.toInt()).toByte() }
        override fun descifrar(cifrado: ByteArray): ByteArray {
            if (cifrado.firstOrNull() != cerrojo) throw GeneralSecurityException()
            return cifrado.drop(1).map { (it.toInt() xor cerrojo.toInt()).toByte() }.toByteArray()
        }
    }
    private fun caja() = CajaDeArchivos(temporal.root.toPath(), cifrado)
    private fun archivos() = temporal.root.listFiles()!!.map { it.name }.sorted()

    @Test fun guardaCifradoYLoVuelveALeer() {
        assertNull(caja().leer("data"))
        assertTrue(caja().escribir("data", "Netflix 12,99 €"))
        assertEquals("Netflix 12,99 €", caja().leer("data"))
        assertEquals(listOf("data.dat"), archivos())
        assertFalse("Netflix" in temporal.root.resolve("data.dat").readText(Charsets.ISO_8859_1))
    }
    @Test fun sinValorSeBorra() {
        caja().escribir("cloud", "x"); assertTrue(caja().escribir("cloud", null))
        assertNull(caja().leer("cloud")); assertTrue(archivos().isEmpty())
    }
    @Test fun loQueNoSePuedeAbrirSeApartaYNoPareceVacio() {
        caja().escribir("data", "de otra cuenta"); val antes = temporal.root.resolve("data.dat").readBytes()
        cerrojo = 0x11
        // ni null («todavía no hay nada», y se guardaría encima) ni vacío: algo que la app entienda como dañado
        assertEquals(ILEGIBLE, caja().leer("data"))
        val aparte = temporal.root.listFiles()!!.single { it.name.startsWith("data.ilegible-") }
        assertArrayEquals(antes, aparte.readBytes())
        caja().leer("data"); assertEquals(1, archivos().count { it.startsWith("data.ilegible-") })
    }
    @Test fun siNoSePuedeEscribirLoDice() {
        val archivo = temporal.newFile("no-es-carpeta")
        assertFalse(CajaDeArchivos(archivo.toPath(), cifrado).escribir("data", "x"))
    }
    @Test fun unaClaveNoPuedeSalirseDeLaCarpeta() { assertThrows(IllegalArgumentException::class.java) { caja().leer("../fuera") } }
}
