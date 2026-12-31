package com.suscripciones.calendario.cobros

import java.time.LocalDate

/*
 * Lo compartido: tú pagas el recibo y los demás te devuelven su parte. Se apunta quiénes son y qué cobros te han devuelto ya.
 */

/** Cuántas personas se pueden apuntar en una suscripción. */
const val MAXIMO_GENTE = 10

/** Lo que te debe alguien de un cobro. */
data class Deuda(val dia: LocalDate, val centimos: Long)

/** Lo que le toca a cada apuntado, siendo `apuntados`, en un cobro con estas condiciones. 0 si no se compartía. */
fun cuotaDe(tramo: Tramo, apuntados: Int): Long {
    val r = tramo.reparto ?: return 0
    if (apuntados == 0) return 0
    // nunca se pide entre todos más de lo que no pagas tú
    return if (r.personas != null && apuntados < r.personas) parteDe(r.total, r.personas) else Math.round((r.total - tramo.centimos).toDouble() / apuntados)
}

/** Los cobros desde que se apuntó que aún no ha devuelto, del más antiguo al más reciente. */
fun deudasDe(sub: Suscripcion, persona: Persona, hoy: LocalDate): List<Deuda> {
    // también lo que se marcó como pagado antes de su día
    val hasta = sub.marcas.filterValues { it == Estado.PAGADO }.keys.fold(hoy) { a, b -> maxOf(a, b) }
    return cobrosEntre(sub, persona.desde, hasta, hoy)
        .filter { it.estado != Estado.FALLIDO && (it.dia <= hoy || it.estado == Estado.PAGADO) && it.dia !in persona.pagados }
        .mapNotNull { c -> Deuda(c.dia, cuotaDe(sub.tramos.lastOrNull { it.desde <= c.dia } ?: sub.tramos[0], apuntados(sub, c.dia))).takeIf { it.centimos > 0 } }
}

/** Entre cuántos se repartió el cobro de ese día: quien se apuntó después no contaba, y quien se quitó luego, sí. */
private fun apuntados(sub: Suscripcion, dia: LocalDate) = sub.gente.count { it.desde <= dia } + sub.idos.count { dia >= it.desde && dia < it.hasta }

/** La pagas tú y los demás te devuelven su parte. Quien tenía nombres apuntados antes de preguntarlo, también. */
val Suscripcion.pagoYo get() = laPago ?: gente.isNotEmpty()

/** Lo que sale de tu cuenta por un cobro: si la pagas tú, sale el recibo entero y luego te devuelven lo suyo. */
fun saleDeTuCuenta(cobro: Cobro): Long {
    if (!cobro.sub.pagoYo) return cobro.centimos
    return (cobro.sub.tramos.lastOrNull { it.desde <= cobro.dia } ?: cobro.sub.tramos[0]).reparto?.total ?: cobro.centimos
}

/** Apunta que la persona de esa posición ha devuelto esos cobros, o lo deshace. */
fun cobrar(sub: Suscripcion, persona: Int, dias: Collection<LocalDate>, pagado: Boolean): Suscripcion =
    sub.copy(gente = sub.gente.mapIndexed { i, p -> if (i != persona) p else p.copy(pagados = if (pagado) p.pagados + dias else p.pagados - dias.toSet()) })

/** El mensaje para pedírselo. Lo envía quien usa la app, con la aplicación que elija. */
fun mensajePara(sub: Suscripcion, nombre: String, deudas: List<Deuda>, hoy: LocalDate): String {
    val cuales = when {
        deudas.size == 1 -> "del cobro del ${largo(deudas[0].dia, hoy)}"
        deudas.size <= 3 -> "de los cobros " + deudas.map { "del ${largo(it.dia, hoy)}" }.let { it.dropLast(1).joinToString(", ") + " y " + it.last() }
        else -> "de ${deudas.size} cobros desde el ${largo(deudas[0].dia, hoy)}"
    }
    return "Hola, $nombre: me debes ${dinero(deudas.sumOf { it.centimos })} de ${sub.nombre}, $cuales. ¿Me los pasas cuando puedas? ¡Gracias!\nCuentas llevadas con Caudal."
}

/** Las respuestas a «¿Quién la paga?». */
enum class QuienPaga(val nombre: String) { YO("La pago yo"), OTRO("Otra persona") }

/** Un nombre en el formulario. `antes`: quien ya estaba apuntado, para no perder lo que había devuelto. */
data class Nombrada(val nombre: String, val antes: Persona? = null)

/** Cuántos caben en el formulario, según cómo se comparta. */
private fun caben(f: Formulario) = when (f.comparte) { Comparte.NO -> 0; Comparte.OTRA -> MAXIMO_GENTE; else -> maxOf((f.comparte.personas ?: 1) - 1, f.gente.size) }

/** Las casillas de nombre que se enseñan: los apuntados y una vacía para el siguiente. */
fun camposDeNombre(f: Formulario): List<String> {
    if (f.comparte == Comparte.NO || f.paga != QuienPaga.YO) return emptyList()
    val hay = f.gente.map { it.nombre }
    return if ((hay.isEmpty() || hay.last().isNotBlank()) && hay.size < caben(f)) hay + "" else hay
}

/** Lo escrito en una casilla. Las vacías no se quitan hasta guardar, para poder reescribir un nombre sin perder sus pagos. */
fun Formulario.conNombre(casilla: Int, nombre: String): Formulario =
    copy(gente = if (casilla < gente.size) gente.mapIndexed { i, n -> if (i == casilla) n.copy(nombre = nombre) else n } else gente + Nombrada(nombre))

/** Los que se guardan. `desde`: el primer cobro que se le cuenta a quien se apunta ahora. */
internal fun genteDe(f: Formulario, desde: LocalDate): List<Persona> {
    val compartida = f.comparte != Comparte.NO
    // si la paga otra persona, nadie te debe nada
    if (compartida && f.paga == QuienPaga.OTRO) return emptyList()
    return f.gente
        // sin compartirla, se queda quien ya estaba: lo que te deben no se pierde
        .filter { it.nombre.isNotBlank() && ((compartida && f.paga == QuienPaga.YO) || it.antes != null) }
        .map { it.antes?.copy(nombre = it.nombre.trim()) ?: Persona(it.nombre.trim(), desde) }
}

/**
 * Quienes se han quitado, contando los de antes. `desde`: el último cobro pasado, que aún se repartió con ellos salvo que
 * entre otro en su sitio. Quien se quita antes de su segundo cobro sin haber pagado era un error: no deja rastro.
 */
internal fun idosDe(f: Formulario, desde: LocalDate): List<Ido> {
    val sub = f.sub ?: return emptyList()
    // si la paga otra persona, se olvida todo
    if (f.comparte != Comparte.NO && f.paga == QuienPaga.OTRO) return emptyList()
    val quedan = genteDe(f, desde)
    val fuera = sub.gente.toMutableList()
    for (n in f.gente) if (n.nombre.isNotBlank()) n.antes?.let { fuera.remove(it) }
    val todos = sub.idos + fuera.filter { it.desde < desde || it.pagados.isNotEmpty() }.map { Ido(it.desde, (it.pagados + desde).max().plusDays(1)) }
    val entra = quedan.size > sub.gente.size - fuera.size
    return if (entra) todos.map { it.copy(hasta = minOf(it.hasta, desde)) }.filter { it.desde < it.hasta } else todos
}

internal fun laPagoDe(f: Formulario): Boolean? = f.paga?.takeIf { f.comparte != Comparte.NO }?.let { it == QuienPaga.YO }
