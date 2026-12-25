package com.suscripciones.calendario.patrimonio

import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/* El cifrado del sobre en el móvil y en Windows. La web pone el suyo, con las mismas firmas. */

internal fun azar(cuantos: Int) = ByteArray(cuantos).also { SecureRandom().nextBytes(it) }

/** PBKDF2-HMAC-SHA256. */
internal suspend fun pbkdf2(contrasena: String, sal: ByteArray, iteraciones: Int, bytes: Int): ByteArray {
    val letras = contrasena.toCharArray(); val datos = PBEKeySpec(letras, sal, iteraciones, bytes * 8)
    try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(datos).encoded }
    finally { datos.clearPassword(); letras.fill('\u0000') }
}

private fun gcm(modo: Int, clave: ByteArray, iv: ByteArray, autenticado: ByteArray) = Cipher.getInstance("AES/GCM/NoPadding").apply {
    init(modo, SecretKeySpec(clave, "AES"), GCMParameterSpec(128, iv)); updateAAD(autenticado)
}
/** AES-256-GCM, con la etiqueta de 16 bytes al final. */
internal suspend fun cifrarGcm(clave: ByteArray, iv: ByteArray, autenticado: ByteArray, claro: ByteArray): ByteArray = gcm(Cipher.ENCRYPT_MODE, clave, iv, autenticado).doFinal(claro)
/** null si la clave no es esa o se ha tocado algo. */
internal suspend fun descifrarGcm(clave: ByteArray, iv: ByteArray, autenticado: ByteArray, cifrado: ByteArray): ByteArray? =
    try { gcm(Cipher.DECRYPT_MODE, clave, iv, autenticado).doFinal(cifrado) } catch (_: GeneralSecurityException) { null }
