package com.suscripciones.calendario.patrimonio

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.InvalidKeyException
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-256-GCM con una clave de Android Keystore, que no puede salir del móvil. Escribe: un byte de versión, el iv y lo cifrado.
 * La clave no pide huella: así no se invalida al cambiarlas; de pedirla se encarga la pantalla.
 */
class CifradorDelMovil(private val nombre: String = "patrimonio") : Cifrador {
    private val llavero by lazy { KeyStore.getInstance(LLAVERO).apply { load(null) } }

    /** De la más nueva a la más antigua. */
    private fun numeros() = llavero.aliases().toList().mapNotNull { if (it.startsWith("$nombre-")) it.substringAfterLast('-').toIntOrNull() else null }.sortedDescending()
    private fun clave(numero: Int) = llavero.getKey("$nombre-$numero", null) as? SecretKey ?: throw UnrecoverableKeyException()
    /** Con otro número y sin borrar la anterior, por si solo fallaba de momento y aún abre lo que cifró. */
    private fun crear(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, LLAVERO).apply {
        init(
            KeyGenParameterSpec.Builder("$nombre-${(numeros().firstOrNull() ?: 0) + 1}", KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build(),
        )
    }.generateKey()

    private fun cifrarCon(clave: SecretKey, claro: ByteArray): ByteArray {
        // el iv lo pone el Keystore, que no deja elegirlo
        val c = Cipher.getInstance(FORMA).apply { init(Cipher.ENCRYPT_MODE, clave) }; val datos = c.doFinal(claro)
        check(c.iv.size == IV)
        return byteArrayOf(VERSION) + c.iv + datos
    }
    @Synchronized override fun cifrar(claro: ByteArray): ByteArray {
        val ultima = numeros().firstOrNull() ?: return cifrarCon(crear(), claro)
        return try { cifrarCon(clave(ultima), claro) }
        catch (_: InvalidKeyException) { cifrarCon(crear(), claro) }
        catch (_: UnrecoverableKeyException) { cifrarCon(crear(), claro) }
    }
    @Synchronized override fun descifrar(cifrado: ByteArray): ByteArray {
        if (cifrado.size <= 1 + IV || cifrado[0] != VERSION) throw GeneralSecurityException()
        for (n in numeros()) try {
            return Cipher.getInstance(FORMA).apply { init(Cipher.DECRYPT_MODE, clave(n), GCMParameterSpec(128, cifrado, 1, IV)) }.doFinal(cifrado, 1 + IV, cifrado.size - 1 - IV)
        } catch (_: GeneralSecurityException) { /* puede ser de una clave anterior */ }
        throw GeneralSecurityException()
    }

    private companion object { const val LLAVERO = "AndroidKeyStore"; const val FORMA = "AES/GCM/NoPadding"; const val IV = 12; const val VERSION: Byte = 1 }
}
