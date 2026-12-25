package com.suscripciones.calendario.escritorio

import com.sun.jna.platform.win32.Crypt32Util
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.patrimonio.Cifrador
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

/** DPAPI: lo cifrado solo lo abre tu usuario de Windows en este ordenador. No hay ninguna clave que guardar. */
class CifradorDeWindows(nombre: String = "caudal") : Cifrador {
    private val sal = nombre.toByteArray()
    // 1: CRYPTPROTECT_UI_FORBIDDEN, que nunca pregunte nada
    override fun cifrar(claro: ByteArray): ByteArray = Crypt32Util.cryptProtectData(claro, sal, 1, "", null)
    override fun descifrar(cifrado: ByteArray): ByteArray = Crypt32Util.cryptUnprotectData(cifrado, sal, 1, null)
}

/** Lo que devuelve `leer` cuando hay algo guardado que no se puede abrir. No es vacío ni se entiende: la app avisa de que hay datos dañados. */
const val ILEGIBLE = "?"

/**
 * El almacén del ordenador: un archivo por clave, todos cifrados (en el móvil los protege Android, que aquí no está).
 * Lo que no se puede abrir se copia aparte antes de que la app guarde encima.
 */
class CajaDeArchivos(private val carpeta: Path, private val cifrado: Cifrador) : Caja {
    private fun archivo(clave: String): Path {
        require(NOMBRE.matches(clave)) { clave }
        return carpeta.resolve("$clave.dat")
    }
    @Synchronized
    override fun leer(clave: String): String? {
        val f = archivo(clave)
        if (!Files.exists(f)) return null
        val bytes = Files.readAllBytes(f)
        return try { String(cifrado.descifrar(bytes)) } catch (_: Exception) { apartar(clave, bytes); ILEGIBLE }
    }
    private fun apartar(clave: String, bytes: ByteArray) {
        val copia = carpeta.resolve("$clave.ilegible-${bytes.contentHashCode().toUInt().toString(16)}")
        if (!Files.exists(copia)) Files.write(copia, bytes)
    }
    /** false si no se ha guardado. null borra. */
    @Synchronized
    override fun escribir(clave: String, valor: String?): Boolean {
        val f = archivo(clave)
        return try {
            if (valor == null) Files.deleteIfExists(f)
            else {
                Files.createDirectories(carpeta)
                // primero entero a un lado: si se corta la luz, queda lo de antes
                val nuevo = carpeta.resolve("$clave.nuevo")
                Files.newOutputStream(nuevo).use { it.write(cifrado.cifrar(valor.toByteArray())) }
                java.nio.channels.FileChannel.open(nuevo, java.nio.file.StandardOpenOption.WRITE).use { it.force(true) }
                Files.move(nuevo, f, ATOMIC_MOVE, REPLACE_EXISTING)
            }
            true
        } catch (_: Exception) { false }
    }
    private companion object { val NOMBRE = Regex("[A-Za-z0-9_-]+") }
}
