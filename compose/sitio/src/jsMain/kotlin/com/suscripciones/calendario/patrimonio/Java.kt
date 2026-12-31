package com.suscripciones.calendario.patrimonio

import java.math.BigDecimal

/* Lo que en el móvil es de Java y en el navegador no está. */

private fun ahoraMs(): Double = js("Date.now()")
internal object System { fun currentTimeMillis(): Long = ahoraMs().toLong() }

internal object Math {
    /** Como el de Java: la mitad sube, y lo que no es un número da 0. */
    fun round(d: Double): Long { val abajo = kotlin.math.floor(d); return (if (d - abajo >= 0.5) abajo + 1 else abajo).toLong() }
    fun floor(d: Double): Double = kotlin.math.floor(d)
    fun abs(d: Double): Double = kotlin.math.abs(d)
    fun floorDiv(a: Long, b: Long): Long = a.floorDiv(b)
}

internal fun String.toByteArray(): ByteArray = encodeToByteArray()

internal fun String(bytes: ByteArray): String = bytes.decodeToString()

/** En el navegador hay un solo hilo: no hace falta esperar turno. */
internal inline fun <T> synchronized(@Suppress("UNUSED_PARAMETER") cerrojo: Any, hacer: () -> T): T = hacer()
internal object Character { fun digit(c: Char, base: Int): Int = c.digitToIntOrNull(base) ?: -1 }
internal fun String.toBigDecimalOrNull(): BigDecimal? = try { BigDecimal(this) } catch (_: NumberFormatException) { null } catch (_: ArithmeticException) { null }
internal fun String.codePointCount(desde: Int, hasta: Int): Int = (desde until hasta).count { !(this[it].isLowSurrogate() && it > desde && this[it - 1].isHighSurrogate()) }
