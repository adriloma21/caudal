package com.suscripciones.calendario

import java.util.zip.Flujo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.promise
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlin.js.Promise
import kotlin.math.pow

/* Lo que los tests del móvil necesitan y el navegador no tiene. */

/** Un test que espera a algo: quien los lanza espera a la promesa. */
internal fun enPrueba(hacer: suspend CoroutineScope.() -> Unit): Promise<Unit> = CoroutineScope(Dispatchers.Default).promise(block = hacer)

internal fun String.format(n: Number): String = n.toInt().and(255).toString(16).padStart(2, '0').also { require(this == "%02x") }
internal fun String.toByteArray(): ByteArray = encodeToByteArray()

internal object Math {
    fun pow(a: Double, b: Double): Double = a.pow(b)
    fun nextDown(x: Float): Float = Float.fromBits(x.toBits() - 1)
    fun round(x: Double): Long = kotlin.math.floor(x + 0.5).toLong()
    fun round(x: Float): Int = kotlin.math.floor(x + 0.5f).toInt()
}
internal object Charsets { val UTF_8 = "UTF-8"; val ISO_8859_1 = "ISO-8859-1" }
internal fun String(bytes: ByteArray): String = bytes.decodeToString()
internal fun String(bytes: ByteArray, juego: String): String = if (juego == "UTF-8") bytes.decodeToString() else bytes.map { (it.toInt() and 255).toChar() }.toCharArray().concatToString()
internal fun ByteArray.inputStream() = Flujo(this)

private fun numero(t: String): Double = js("Number(t)")
/** El lector de números de Kotlin se queda a veces a un bit; el del navegador, no. */
internal fun numeroExacto(e: JsonElement?): Double? = e?.jsonPrimitive?.content?.let(::numero)
