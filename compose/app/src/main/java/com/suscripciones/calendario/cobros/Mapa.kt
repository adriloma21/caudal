package com.suscripciones.calendario.cobros

import java.time.LocalDate

/** Lo que paga cada mes cada suscripción que ya cuesta algo, de más a menos. Suman lo mismo que `gastoMensual`. */
fun gastosAlMes(subs: List<Suscripcion>, hoy: LocalDate): List<Pair<Suscripcion, Double>> =
    subs.filter { it.situacion == Situacion.ACTIVA && !caducada(it, hoy) && !enPrueba(it, hoy) }.map { it to alMes(it.tramo) }.filter { it.second > 0 }.sortedByDescending { it.second }

/** El trozo del mapa que le toca al elemento `i`. */
data class Parcela(val i: Int, val x: Float, val y: Float, val ancho: Float, val alto: Float)

/** Alto del mapa, en dp: con pocas, que no quede enorme; con muchas, que las pequeñas se puedan tocar. */
fun altoDelMapa(cuantas: Int): Float = when (cuantas) { 0 -> 0f; 1 -> 180f; 2 -> 240f; 3 -> 300f; else -> 372f + maxOf(0, cuantas - 10) * 22 }

/** Lo que mide como poco una parcela, con su hueco, para que quepan el nombre y el importe. `letra` es el tamaño de letra del móvil. */
private fun cabenLetras(ancho: Double, alto: Double, letra: Float) = ancho >= 4 + 84 * letra && alto >= 28 + 46 * letra

/** Cuántas parcelas, desde la mayor, llevan nombre e importe. Si en una no caben, las menores tampoco los llevan: parecerían más importantes. */
fun conLetras(parcelas: List<Parcela>, letra: Float): Int = parcelas.takeWhile { cabenLetras(it.ancho + .01, it.alto + .01, letra) }.size

/**
 * Reparte un rectángulo en filas que se leen de más a menos, como un texto. Los valores vienen de más a menos y cada uno ocupa según lo que vale.
 * Si el menor quedaría demasiado pequeño para tocarlo, a todos se les da la misma base y lo demás se reparte según su valor: así uno menor nunca iguala a otro mayor.
 */
@Suppress("CognitiveComplexMethod", "NestedBlockDepth") // busca el mejor corte probándolos todos: partido en trozos se sigue peor
fun repartir(valores: List<Double>, ancho: Float, alto: Float, letra: Float = 1f): List<Parcela> {
    if (valores.isEmpty()) return emptyList()
    val n = valores.size; val total = valores.sum(); val minimo = maxOf(minOf(.16, .45 / n), minOf(.055, .8 / n))
    val menor = valores.last() / total; val base = if (menor < minimo) (minimo - menor) / (1 - n * menor) else 0.0
    val parte = valores.map { base + (1 - n * base) * it / total }
    val hasta = parte.runningFold(0.0) { a, b -> a + b }
    fun altoDe(i: Int, j: Int) = (hasta[j] - hasta[i]) * alto
    fun anchoDe(k: Int, h: Double) = parte[k] * alto / h * ancho
    // lo mala que es la fila que va de i a j: trozos alargados o, lo peor, difíciles de tocar
    fun pega(i: Int, j: Int): Double {
        val h = altoDe(i, j)
        return (i until j).sumOf { k -> val w = anchoDe(k, h); maxOf(w / h, h / w) + if (minOf(w, h) < 40) 1000 else 0 }
    }
    // el mejor corte en filas, de abajo arriba: `mejor[i][j]` es lo que cuesta de i al final si la primera fila acaba en j.
    // Dos veces: la primera sin mirar las letras, que es lo que queda por decidir cuando en una ya no caben (ver conLetras)
    var mejor = emptyArray<DoubleArray>(); val cortes = ArrayList<Array<IntArray>>()
    for (vuelta in 0..1) {
        val sinLetras = mejor; mejor = Array(n) { DoubleArray(n + 1) { Double.MAX_VALUE } }; val sigue = Array(n) { IntArray(n + 1) { n } }; cortes += sigue
        for (i in n - 1 downTo 0) for (j in i + 1..n) {
            val h = altoDe(i, j); val primera = if (vuelta == 0) null else (i until j).firstOrNull { !cabenLetras(anchoDe(it, h), h, letra) }
            val suya = pega(i, j) + if (primera != null) 20 * (n - primera) else 0
            if (j == n) { mejor[i][j] = suya; continue }
            val resto = if (primera != null) sinLetras else mejor
            for (k in j + 1..n) {
                // una fila más alta que la de encima haría parecer mayor lo que vale menos
                val c = suya + resto[j][k] + if (altoDe(j, k) > h * 1.001) 10 else 0
                if (c < mejor[i][j]) { mejor[i][j] = c; sigue[i][j] = k }
            }
        }
    }
    val hechas = ArrayList<Parcela>(n); var i = 0; var j = (1..n).minBy { mejor[0][it] }; var con = 1
    while (true) {
        val h = altoDe(i, j); val y = (hasta[i] * alto).toFloat(); var x = 0.0
        for (k in i until j) { val w = parte[k] * alto / h * ancho; hechas += Parcela(k, x.toFloat(), y, w.toFloat(), h.toFloat()); x += w }
        if (j == n) return hechas
        val k = cortes[con][i][j]; if (!cabenLetras(anchoDe(j - 1, h), h, letra)) con = 0
        i = j; j = k
    }
}
