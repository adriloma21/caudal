package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.datos.EnBase64
import com.suscripciones.calendario.datos.JSON
import com.suscripciones.calendario.datos.enBase64
import com.suscripciones.calendario.datos.leerJson
import kotlinx.serialization.Required
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.text.Normalizer

/*
 * El sobre en el que viaja la copia: AES-256-GCM con una clave sacada de la contraseña (PBKDF2).
 * Lo que va a la vista (formato, iteraciones, sal e iv) está autenticado: si alguien lo cambia, no se abre.
 */

internal const val SAL = 16; internal const val LLAVE = 32; private const val IV = 12; private const val ETIQUETA = 16
/** Menos sería una clave floja y más dejaría el móvil parado: un archivo de fuera no decide eso. */
internal val ITERACIONES = 1_000..5_000_000
private const val FORMATO = 1; private const val KDF = "PBKDF2-HMAC-SHA256"; private const val MINIMO = 10

private typealias Bytes = @Serializable(EnBase64::class) ByteArray

/** La clave que sale de una contraseña con una sal. No es data class para que nunca se escriba al enseñarla. */
@Serializable
class Llave(@SerialName("salt") val sal: Bytes, @SerialName("iterations") val iteraciones: Int, @SerialName("key") val bytes: Bytes) {
    /** Es la del sobre; con otra sal sería otra contraseña, o la misma puesta de nuevo. */
    fun sirve(s: Sobre) = iteraciones == s.iteraciones && sal.contentEquals(s.sal)
}

/** Una misma letra con acento puede ser uno o dos caracteres según el teclado: aquí siempre es lo mismo. */
private fun normal(contrasena: String) = Normalizer.normalize(contrasena, Normalizer.Form.NFC)
fun esCorta(contrasena: String) = normal(contrasena).let { it.codePointCount(0, it.length) } < MINIMO

/** Tarda a propósito: fuera de la pantalla. */
suspend fun derivar(contrasena: String, sal: ByteArray, iteraciones: Int): Llave = Llave(sal, iteraciones, pbkdf2(normal(contrasena), sal, iteraciones, LLAVE))
suspend fun nuevaLlave(contrasena: String, iteraciones: Int) = derivar(contrasena, azar(SAL), iteraciones)

private fun autenticado(iteraciones: Int, sal: ByteArray, iv: ByteArray) = "$FORMATO|$KDF|$iteraciones|${enBase64(sal)}|${enBase64(iv)}".encodeToByteArray()

@Serializable
class Sobre(@SerialName("iterations") val iteraciones: Int, @SerialName("salt") val sal: Bytes, private val iv: Bytes, @SerialName("data") private val datos: Bytes) {
    @Required @SerialName("format") private val formato = FORMATO
    @Required private val kdf = KDF
    init { require(formato == FORMATO && kdf == KDF && iteraciones in ITERACIONES && sal.size == SAL && iv.size == IV && datos.size >= ETIQUETA) }

    /** null: la llave no es esa o lo han tocado; no se puede distinguir. */
    suspend fun abrir(llave: Llave): String? =
        if (!llave.sirve(this)) null else descifrarGcm(llave.bytes, iv, autenticado(iteraciones, sal, iv), datos)?.decodeToString()
    /** La llave de esta contraseña, o null si no lo abre. */
    suspend fun llaveDe(contrasena: String): Llave? = derivar(contrasena, sal, iteraciones).takeIf { abrir(it) != null }
}
/** Cada vez con otro iv: repetirlo con la misma clave rompería el cifrado. */
suspend fun cerrar(claro: String, llave: Llave): String {
    val iv = azar(IV)
    return JSON.encodeToString(Sobre(llave.iteraciones, llave.sal, iv, cifrarGcm(llave.bytes, iv, autenticado(llave.iteraciones, llave.sal, iv), claro.encodeToByteArray())))
}
/** null si no es un sobre, o es de una versión más nueva. */
fun leerSobre(texto: String): Sobre? = leerJson(texto)
