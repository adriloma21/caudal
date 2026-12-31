package com.suscripciones.calendario

import com.suscripciones.calendario.datos.numero
import com.suscripciones.calendario.patrimonio.Cifrador
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/* Lo que los tests necesitan distinto en la web: allí está en sitio/src/jsTest. */

/** Un test que espera a algo. */
internal fun enPrueba(hacer: suspend CoroutineScope.() -> Unit) = runBlocking(block = hacer)
internal fun numeroExacto(e: JsonElement?): Double? = e.numero()

/** AES de verdad, con la clave en memoria en vez de en el Keystore. */
internal class CifradorDePrueba : Cifrador {
    var clave = nueva(); var roto = false
    private fun nueva() = ByteArray(32).also { SecureRandom().nextBytes(it) }
    fun otraClave() { clave = nueva() }
    private fun con(modo: Int, iv: ByteArray) = Cipher.getInstance("AES/GCM/NoPadding").apply { if (roto) throw GeneralSecurityException(); init(modo, SecretKeySpec(clave, "AES"), GCMParameterSpec(128, iv)) }
    override fun cifrar(claro: ByteArray): ByteArray { val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }; return iv + con(Cipher.ENCRYPT_MODE, iv).doFinal(claro) }
    override fun descifrar(cifrado: ByteArray): ByteArray = con(Cipher.DECRYPT_MODE, cifrado.copyOf(12)).doFinal(cifrado, 12, cifrado.size - 12)
}
