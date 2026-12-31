package com.suscripciones.calendario.datos

/*
 * Los avisos de versión nueva. Lo que se puede descargar lo dice `sitio/version.json`, que se publica con la web:
 * `ultima`, la que hay; `minima`, desde cuál se puede seguir usando la app; `motivo`, por qué se obliga, si se obliga.
 */

const val DONDE_ESTA_LA_VERSION = "https://caudal.adriloma.com/version.json"
const val DONDE_DESCARGAR = "https://github.com/adriloma21/caudal/releases/latest"
/** Cada cuánto se pregunta. */
private const val UN_DIA = 24 * 60 * 60 * 1000L

data class Publicada(val ultima: String, val minima: String, val motivo: String = "")

enum class Actualizar { NADA, AVISAR, OBLIGAR }

/** «4.10» → 4, 10. Lo de detrás de un guion no cuenta. null: no es una versión. */
private fun numeros(version: String): List<Int>? = version.substringBefore('-').split('.').map { n -> n.takeIf { it.isNotEmpty() && it.all { c -> c in '0'..'9' } }?.toIntOrNull() ?: return null }

/** Número a número: la 4.10 va después de la 4.9, y la 4.9 es la 4.9.0. null: alguna no es una versión. */
fun comparar(una: String, otra: String): Int? {
    val a = numeros(una) ?: return null; val b = numeros(otra) ?: return null
    for (i in 0 until maxOf(a.size, b.size)) { val d = a.getOrElse(i) { 0 }.compareTo(b.getOrElse(i) { 0 }); if (d != 0) return d }
    return 0
}

/** null si no se entiende, o si pide una versión que todavía no se puede descargar: nadie se queda fuera por un archivo mal escrito. */
fun leerPublicada(texto: String?): Publicada? {
    val o = analizar(texto).objeto() ?: return null
    val p = Publicada(o["ultima"].texto() ?: return null, o["minima"].texto() ?: return null, o["motivo"].texto().orEmpty().trim().take(300))
    return p.takeIf { comparar(it.minima, it.ultima).let { d -> d != null && d <= 0 } }
}

/** `noAhora`: la versión a la que ya se ha dicho que no. De una obligatoria no se libra. */
fun queHacer(instalada: String, p: Publicada?, noAhora: String?): Actualizar {
    if (p == null) return Actualizar.NADA
    return when {
        (comparar(instalada, p.minima) ?: return Actualizar.NADA) < 0 -> Actualizar.OBLIGAR
        (comparar(instalada, p.ultima) ?: 0) < 0 && p.ultima != noAhora -> Actualizar.AVISAR
        else -> Actualizar.NADA
    }
}

/** Una vez al día. Si el reloj se ha movido hacia atrás, también. */
fun tocaPreguntarVersion(mirada: String?, ahora: Long): Boolean = mirada?.toLongOrNull().let { it == null || ahora - it !in 0 until UN_DIA }
