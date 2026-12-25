package com.suscripciones.calendario.cobros

/* Lo que en el móvil es de Java y en el navegador no está. */

internal object Math {
    /** Como el de Java: la mitad sube, y lo que no es un número da 0. */
    fun round(d: Double): Long { val abajo = kotlin.math.floor(d); return (if (d - abajo >= 0.5) abajo + 1 else abajo).toLong() }
    fun floor(d: Double): Double = kotlin.math.floor(d)
    fun abs(d: Double): Double = kotlin.math.abs(d)
    fun floorDiv(a: Long, b: Long): Long = a.floorDiv(b)
}

internal fun String.toByteArray(): ByteArray = encodeToByteArray()

internal fun String.format(n: Number): String {
    val m = Regex("%0(\\d)([dxX])").find(this) ?: throw IllegalArgumentException("Patrón que la web no sabe: $this")
    val (cifras, tipo) = m.destructured
    var t = n.toLong().toString(if (tipo == "d") 10 else 16)
    if (tipo == "X") t = t.uppercase()
    return (substring(0, m.range.first) + t.padStart(cifras.toInt(), '0') + substring(m.range.last + 1)).replace("%%", "%")
}

/** Los caracteres de verdad, sin partir los que ocupan dos (emojis). */
internal fun String.codePoints(): Sequence<Int> = sequence {
    var i = 0
    while (i < length) {
        val a = this@codePoints[i]
        if (a.isHighSurrogate() && i + 1 < length && this@codePoints[i + 1].isLowSurrogate()) { yield(0x10000 + ((a.code - 0xD800) shl 10) + (this@codePoints[i + 1].code - 0xDC00)); i += 2 }
        else { yield(a.code); i++ }
    }
}

internal fun <T, K> Comparator<T>.thenComparing(clave: (T) -> K, orden: Comparator<in K>): Comparator<T> = thenBy(orden, clave)
internal fun <K, V : Any> MutableMap<K, V>.merge(clave: K, valor: V, juntar: (V, V) -> V): V = (get(clave)?.let { juntar(it, valor) } ?: valor).also { put(clave, it) }
