package com.suscripciones.calendario.ui

/* Lo que en el móvil es de Java y en el navegador no está. */

internal fun String.format(n: Number): String {
    val m = Regex("%0(\\d)([dxX])").find(this) ?: throw IllegalArgumentException("Patrón que la web no sabe: $this")
    val (cifras, tipo) = m.destructured
    var t = n.toLong().toString(if (tipo == "d") 10 else 16)
    if (tipo == "X") t = t.uppercase()
    return (substring(0, m.range.first) + t.padStart(cifras.toInt(), '0') + substring(m.range.last + 1)).replace("%%", "%")
}
