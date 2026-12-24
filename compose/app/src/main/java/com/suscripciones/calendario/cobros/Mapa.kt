package com.suscripciones.calendario.cobros

import java.time.LocalDate

/** Lo que paga cada mes cada suscripción que ya cuesta algo, de más a menos. Suman lo mismo que `gastoMensual`. */
fun gastosAlMes(subs: List<Suscripcion>, hoy: LocalDate): List<Pair<Suscripcion, Double>> =
    subs.filter { it.situacion == Situacion.ACTIVA && !caducada(it, hoy) && !enPrueba(it, hoy) }.map { it to alMes(it.tramo) }.filter { it.second > 0 }.sortedByDescending { it.second }

/** El trozo del mapa que le toca al elemento `i`. */
data class Parcela(val i: Int, val x: Float, val y: Float, val ancho: Float, val alto: Float)

/** Alto del mapa, en dp: con pocas, que no quede enorme; con muchas, que las pequeñas se puedan tocar. */
fun altoDelMapa(cuantas: Int): Float = when (cuantas) { 0 -> 0f; 1 -> 180f; 2 -> 240f; 3 -> 300f; else -> 372f + maxOf(0, cuantas - 10) * 22 }

/** Reparte un rectángulo según lo que vale cada uno, con trozos lo más cuadrados posible. Los valores van de más a menos. Los muy pequeños salen algo mayores, para poder tocarlos. */
fun repartir(valores: List<Double>, ancho: Float, alto: Float): List<Parcela> {
    if (valores.isEmpty()) return emptyList()
    // medido con repartos al azar: con esto ningún trozo baja de 36 dp de lado, de 1 a 40 suscripciones
    val n = valores.size; val minimo = valores.sum() * maxOf(minOf(.16, .45 / n), minOf(.055, .8 / n))
    val v = valores.map { maxOf(it, minimo) }; val porUno = ancho.toDouble() * alto / v.sum()
    val hechas = ArrayList<Parcela>(v.size)
    var x = 0.0; var y = 0.0; var w = ancho.toDouble(); var h = alto.toDouble(); var i = 0
    while (i < v.size) {
        // una tira en el lado corto: crece mientras sus trozos se acerquen al cuadrado
        val lado = minOf(w, h); var van = 0; var suma = 0.0; var mejor = Double.MAX_VALUE
        while (i + van < v.size) {
            val s = suma + v[i + van]; val grueso = s * porUno / lado
            val peor = (i..i + van).maxOf { k -> val largo = v[k] * porUno / grueso; maxOf(largo / grueso, grueso / largo) }
            if (peor > mejor) break
            mejor = peor; suma = s; van++
        }
        val grueso = suma * porUno / lado; var o = 0.0; val columna = w >= h
        repeat(van) { k ->
            val largo = v[i + k] * porUno / grueso
            hechas += if (columna) Parcela(i + k, x.toFloat(), (y + o).toFloat(), grueso.toFloat(), largo.toFloat()) else Parcela(i + k, (x + o).toFloat(), y.toFloat(), largo.toFloat(), grueso.toFloat())
            o += largo
        }
        if (columna) { x += grueso; w -= grueso } else { y += grueso; h -= grueso }
        i += van
    }
    return hechas
}
