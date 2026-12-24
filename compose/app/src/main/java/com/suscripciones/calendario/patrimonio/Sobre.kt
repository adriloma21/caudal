package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.entero
import com.suscripciones.calendario.datos.objeto
import com.suscripciones.calendario.datos.texto
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.text.Normalizer
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/*
 * El sobre en el que viaja el patrimonio a Drive: AES-256-GCM con una clave sacada de la contraseña (PBKDF2).
 * Lo que va a la vista (formato, iteraciones, sal e iv) está autenticado: si alguien lo cambia, no se abre.
 */

internal const val SAL = 16; internal const val LLAVE = 32; private const val IV = 12; private const val ETIQUETA = 16
/** Menos sería una clave floja y más dejaría el móvil parado: un archivo de fuera no decide eso. */
internal val ITERACIONES = 1_000L..5_000_000L
private const val FORMATO = 1L; private const val KDF = "PBKDF2-HMAC-SHA256"; private const val MINIMO = 10

/** NO_ABRE: la contraseña no es esa o lo han tocado; no se puede distinguir. MAS_NUEVO: lo escribió una versión posterior de la app. */
enum class Rotura { NO_ABRE, ILEGIBLE, MAS_NUEVO }
class FalloSobre(val que: Rotura) : Exception("$que")

/** La clave que sale de una contraseña con una sal. No es data class para que nunca se escriba al enseñarla. */
class Llave(val sal: ByteArray, val iteraciones: Int, val bytes: ByteArray) {
    /** Es la del sobre; con otra sal sería otra contraseña, o la misma puesta de nuevo. */
    fun sirve(s: Sobre) = es(s.sal, s.iteraciones)
    fun es(otraSal: ByteArray, otras: Int) = iteraciones == otras && sal.contentEquals(otraSal)
}

/** Una misma letra con acento puede ser uno o dos caracteres según el teclado: aquí siempre es lo mismo. */
private fun normal(contrasena: String) = Normalizer.normalize(contrasena, Normalizer.Form.NFC)
fun esCorta(contrasena: String) = normal(contrasena).let { it.codePointCount(0, it.length) } < MINIMO

private fun azar(cuantos: Int) = ByteArray(cuantos).also { SecureRandom().nextBytes(it) }
/** Tarda a propósito: fuera de la pantalla. */
fun derivar(contrasena: String, sal: ByteArray, iteraciones: Int): Llave {
    val letras = normal(contrasena).toCharArray(); val datos = PBEKeySpec(letras, sal, iteraciones, LLAVE * 8)
    try { return Llave(sal, iteraciones, SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(datos).encoded) }
    finally { datos.clearPassword(); letras.fill('\u0000') }
}
fun nuevaLlave(contrasena: String, iteraciones: Int) = derivar(contrasena, azar(SAL), iteraciones)

private fun base64(b: ByteArray) = Base64.getEncoder().encodeToString(b)
private fun autenticado(iteraciones: Int, sal: ByteArray, iv: ByteArray) = "$FORMATO|$KDF|$iteraciones|${base64(sal)}|${base64(iv)}".toByteArray()
private fun cifra(modo: Int, llave: Llave, iv: ByteArray) = Cipher.getInstance("AES/GCM/NoPadding").apply {
    init(modo, SecretKeySpec(llave.bytes, "AES"), GCMParameterSpec(ETIQUETA * 8, iv)); updateAAD(autenticado(llave.iteraciones, llave.sal, iv))
}

class Sobre(val iteraciones: Int, val sal: ByteArray, private val iv: ByteArray, private val datos: ByteArray) {
    fun abrir(llave: Llave): String {
        if (!llave.sirve(this)) throw FalloSobre(Rotura.NO_ABRE)
        return try { String(cifra(Cipher.DECRYPT_MODE, llave, iv).doFinal(datos)) } catch (_: GeneralSecurityException) { throw FalloSobre(Rotura.NO_ABRE) }
    }
}
/** Cada vez con otro iv: repetirlo con la misma clave rompería el cifrado. */
fun cerrar(claro: String, llave: Llave): String {
    val iv = azar(IV); val datos = cifra(Cipher.ENCRYPT_MODE, llave, iv).doFinal(claro.toByteArray())
    return buildJsonObject { put("format", FORMATO); put("kdf", KDF); put("iterations", llave.iteraciones); put("salt", base64(llave.sal)); put("iv", base64(iv)); put("data", base64(datos)) }.toString()
}
fun leerSobre(texto: String): Sobre {
    fun roto(): Nothing = throw FalloSobre(Rotura.ILEGIBLE)
    val o = analizar(texto).objeto() ?: roto(); val formato = o["format"].entero() ?: roto()
    if (formato > FORMATO) throw FalloSobre(Rotura.MAS_NUEVO)
    if (formato != FORMATO || o["kdf"].texto() != KDF) roto()
    // solo se acepta la forma exacta que se escribe: base64 permite varias para los mismos bytes
    fun bytes(clave: String) = o[clave].texto()?.let { t -> runCatching { Base64.getDecoder().decode(t) }.getOrNull()?.takeIf { base64(it) == t } } ?: roto()
    val iteraciones = o["iterations"].entero()?.takeIf { it in ITERACIONES } ?: roto()
    return Sobre(iteraciones.toInt(), bytes("salt").also { if (it.size != SAL) roto() }, bytes("iv").also { if (it.size != IV) roto() }, bytes("data").also { if (it.size < ETIQUETA) roto() })
}
