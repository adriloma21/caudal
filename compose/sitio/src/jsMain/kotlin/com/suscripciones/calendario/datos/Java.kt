package com.suscripciones.calendario.datos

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
