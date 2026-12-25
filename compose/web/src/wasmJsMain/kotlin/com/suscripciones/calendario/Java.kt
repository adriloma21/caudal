package com.suscripciones.calendario

/* Lo que en el móvil es de Java y en el navegador no está. */

private fun ahoraMs(): Double = js("Date.now()")
internal object System { fun currentTimeMillis(): Long = ahoraMs().toLong() }
