package com.suscripciones.calendario

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.math.pow
import java.util.zip.Flujo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonPrimitive

/** Una prueba que espera de verdad, con el reloj de verdad. */
fun enPrueba(hacer: suspend CoroutineScope.() -> Unit): TestResult = runTest { withContext(Dispatchers.Default) { hacer() } }

/** Para lo que se llama sin poder esperar: con el Drive y la red de mentira todo acaba en el acto. */
fun <T> enElActo(hacer: suspend () -> T): T {
    var salida: Result<T>? = null
    hacer.startCoroutine(Continuation(EmptyCoroutineContext) { salida = it })
    return (salida ?: error("la prueba se ha quedado esperando")).getOrThrow()
}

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
fun numeroExacto(e: JsonElement?): Double? = e?.jsonPrimitive?.content?.let(::numero)
