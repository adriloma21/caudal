package com.suscripciones.calendario.pantallas

/* Lo que en el móvil es de Java y en el navegador no está. */

internal object Math {
    /** Como el de Java: la mitad sube, y lo que no es un número da 0. */
    fun round(d: Double): Long { val abajo = kotlin.math.floor(d); return (if (d - abajo >= 0.5) abajo + 1 else abajo).toLong() }
    fun floor(d: Double): Double = kotlin.math.floor(d)
    fun abs(d: Double): Double = kotlin.math.abs(d)
    fun floorDiv(a: Long, b: Long): Long = a.floorDiv(b)
}
