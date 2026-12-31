package com.suscripciones.calendario.patrimonio

import kotlin.math.abs
import kotlin.math.floor

/*
 * El reparto que la persona quiere: un porcentaje de lo invertido para cada inversión, los bancos aparte.
 * Aquí solo se hacen cuentas con esos porcentajes; no se recomienda nada.
 */

/** Una inversión frente a lo que se quiere que pese. `peso` de 0 a 1, null si no tiene precio. `objetivo` de 0 a 100, null: sin porcentaje. */
data class Desvio(val activo: Activo, val valor: Long?, val peso: Double?, val objetivo: Int?) {
    /** En puntos de porcentaje: por encima de cero es que sobra y por debajo, que falta. */
    val puntos: Double? get() = if (peso == null || objetivo == null) null else peso * 100 - objetivo
}

/** `total`: lo que valen las que tienen precio, en céntimos. */
data class RepartoObjetivo(val filas: List<Desvio>, val total: Long) {
    val suma get() = filas.sumOf { it.objetivo ?: 0 }
    /** Las que se quiere tener y no se sabe cuánto pesan. */
    val sinPrecio get() = filas.filter { (it.objetivo ?: 0) > 0 && it.valor == null }.map { it.activo }
    /** Se puede decir dónde meter dinero. */
    val sirve get() = suma == 100 && sinPrecio.isEmpty()
    /** Ya está como se quiere, con menos de un punto de diferencia. Lo que no tiene porcentaje, se quiere a cero. */
    val cuadrado get() = sirve && total > 0 && filas.all { abs((it.peso ?: 0.0) * 100 - (it.objetivo ?: 0)) < 1 }
}

/** Cuánto meter en una inversión, en céntimos, y lo que pesaría después. */
data class Aporte(val activo: Activo, val meter: Long, val peso: Double)

fun porcentajesDe(p: Patrimonio): Map<String, Int> = p.activos.mapNotNull { a -> a.objetivo?.let { a.id to it } }.toMap()

/** Las que se tienen y las ya vendidas a las que se les puso porcentaje, en el orden del resumen: así no saltan al cambiar un número. */
fun repartoObjetivo(r: Resumen, porcentajes: Map<String, Int>): RepartoObjetivo {
    val filas = (r.abiertas + r.cerradas.filter { it.activo.id in porcentajes }).map { p ->
        val valor = if (p.cerrada) 0L else p.valor
        Desvio(p.activo, valor, valor?.let { if (r.valor > 0) it.toDouble() / r.valor else 0.0 }, porcentajes[p.activo.id])
    }
    return RepartoObjetivo(filas, r.valor)
}

/** Lo que le falta a cada una para pesar lo suyo cuando haya `cuanto` más, en céntimos. */
private fun faltas(o: RepartoObjetivo, cuanto: Long) = o.filas.filter { (it.objetivo ?: 0) > 0 }
    .map { it to (o.total + cuanto) * (it.objetivo ?: 0) / 100.0 - (it.valor ?: 0L) }
    .sortedByDescending { it.second }

/**
 * Cómo repartir `cuanto` céntimos sin vender nada para quedar lo más cerca posible: primero a lo que más le falta,
 * y según llega para más, se van igualando las que quedan cortas. Vacío si los porcentajes no suman 100 o falta un precio.
 */
fun dondeMeter(o: RepartoObjetivo, cuanto: Long): List<Aporte> {
    if (!o.sirve || cuanto <= 0) return emptyList()
    val faltas = faltas(o, cuanto)
    // `corta`: lo que les seguirá faltando, igual, a todas las que reciben algo
    var suma = 0.0; var corta = 0.0; var cuantas = 0
    for ((_, falta) in faltas) {
        val si = (suma + falta - cuanto) / (cuantas + 1)
        if (falta <= si) break
        suma += falta; corta = si; cuantas++
    }
    val reciben = faltas.take(cuantas)
    val enteros = reciben.map { floor(it.second - corta).toLong().coerceAtLeast(0) }.toMutableList()
    // los céntimos que se han perdido al redondear, de uno en uno
    var quedan = cuanto - enteros.sum(); var i = 0
    while (quedan != 0L && enteros.isNotEmpty()) {
        val paso = if (quedan > 0) 1L else -1L
        if (paso > 0 || enteros[i % enteros.size] > 0) { enteros[i % enteros.size] += paso; quedan -= paso }
        i++
    }
    return reciben.zip(enteros).filter { it.second > 0 }.map { (fila, meter) ->
        Aporte(fila.first.activo, meter, ((fila.first.valor ?: 0L) + meter).toDouble() / (o.total + cuanto))
    }
}

/** A la que más dinero le falta ahora mismo. null si ya está como se quiere o no se puede saber. */
fun siguienteDe(o: RepartoObjetivo): Desvio? = if (!o.sirve || o.cuadrado) null else faltas(o, 0).firstOrNull()?.takeIf { it.second > 0 }?.first

/** Deja en cada inversión el porcentaje que venga en `porcentajes`, y sin él a las demás. */
fun ponerObjetivos(p: Patrimonio, porcentajes: Map<String, Int>) = p.copy(activos = p.activos.map { it.copy(objetivo = porcentajes[it.id]) })

private val PORCENTAJE = Regex("""\d{1,3}""")
/** Un entero de 0 a 100; null si no se ha escrito o no lo es. */
fun leerPorcentaje(texto: String): Int? = texto.trim().takeIf { PORCENTAJE.matches(it) }?.toInt()?.takeIf { it <= 100 }
