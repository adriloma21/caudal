package com.suscripciones.calendario.cobros

import java.time.LocalDate

/** Lo que sale del formulario. */
data class Borrador(
    val nombre: String, val categoria: Categoria, val aspecto: Aspecto, val aviso: Int?, val centimos: Long, val cada: Periodo, val dia: LocalDate,
    val tipo: Tipo = Tipo.RENUEVA, val reparto: Reparto? = null, val divisa: Divisa? = null, val cuenta: String? = null, val web: String? = null, val notas: String? = null, val pago: String? = null,
    val gente: List<Persona> = emptyList(), val laPago: Boolean? = null, val idos: List<Ido> = emptyList(),
) {
    internal fun tramo(desde: LocalDate, ancla: LocalDate) = Tramo(desde, ancla, cada, centimos, tipo, reparto, divisa)
    internal fun sobre(sub: Suscripcion) = sub.copy(nombre = nombre, categoria = categoria, aspecto = aspecto, aviso = aviso, cuenta = cuenta, web = web, notas = notas, pago = pago, gente = gente, laPago = laPago, idos = idos)
}

/** Tu parte a partes iguales, redondeada al céntimo. */
fun parteDe(total: Long, personas: Int) = maxOf(1L, Math.round(total.toDouble() / personas))

fun crear(id: String, b: Borrador): Suscripcion = b.sobre(Suscripcion(id, b.nombre, b.aspecto, listOf(b.tramo(b.dia, b.dia))))

/** Los cambios de precio, frecuencia o fecha valen desde hoy: lo ya cobrado no se toca. */
fun editar(sub: Suscripcion, b: Borrador, hoy: LocalDate): Suscripcion {
    val viejo = sub.tramo; val movido = b.dia != proximoDia(sub, hoy)
    // en otra moneda manda lo que dice el recibo: que se mueva el cambio no es un cambio de precio
    val mismoPrecio = if (viejo.divisa != null || b.divisa != null) viejo.divisa?.codigo == b.divisa?.codigo && viejo.divisa?.centimos == b.divisa?.centimos && viejo.divisa?.total == b.divisa?.total
        else viejo.centimos == b.centimos && viejo.reparto?.total == b.reparto?.total
    if (mismoPrecio && viejo.cada == b.cada && !movido && sub.tipo == b.tipo && viejo.reparto?.personas == b.reparto?.personas) return b.sobre(sub)
    if (b.tipo == Tipo.UNICO) {
        // de un pago único se corrige el propio pago; si antes se renovaba, se conserva lo cobrado antes de ese día
        val desde = minOf(b.dia, hoy); val antes = (if (viejo.tipo == Tipo.UNICO) sub.tramos.dropLast(1) else sub.tramos).filter { it.desde < desde }
        return b.sobre(sub).copy(tramos = antes + b.tramo(if (antes.isNotEmpty()) desde else b.dia, b.dia))
    }
    val ancla = if (movido) b.dia else if (b.cada == viejo.cada) viejo.ancla else b.dia
    val quedan = sub.tramos.filter { it.desde < hoy }
    // si todavía no se ha cobrado nada, no hay pasado que conservar
    return b.sobre(sub).copy(tramos = quedan + b.tramo(if (quedan.isNotEmpty()) hoy else ancla, ancla))
}
/** Otro pago único después del anterior, que se queda en el historial. */
fun renovar(sub: Suscripcion, b: Borrador): Suscripcion = b.sobre(sub).copy(tramos = sub.tramos.filter { it.desde < b.dia } + b.tramo(b.dia, b.dia))

fun situar(sub: Suscripcion, situacion: Situacion, hoy: LocalDate): Suscripcion {
    val pausas = sub.pausas.mapNotNull { p -> val hasta = p.hasta ?: hoy; p.copy(hasta = hasta).takeIf { p.desde < hasta } }
    // al reactivarla ya no vale que se dijera que no se usaba
    return if (situacion == Situacion.ACTIVA) sub.copy(pausas = pausas, repaso = sub.repaso?.takeIf { it.usa }) else sub.copy(pausas = pausas + Pausa(hoy, null, situacion))
}
fun marcar(sub: Suscripcion, dia: LocalDate, estado: Estado): Suscripcion = sub.copy(marcas = sub.marcas + (dia to estado))
/** Quita la marca: el cobro vuelve a contar como diga su fecha. */
fun desmarcar(sub: Suscripcion, dia: LocalDate): Suscripcion = sub.copy(marcas = sub.marcas - dia)
/** «Pagado» desde un aviso: solo si ese cobro sigue pendiente, porque el aviso puede haberse quedado antiguo. */
fun saldar(sub: Suscripcion, dia: LocalDate, hoy: LocalDate): Suscripcion =
    if (cobrosEntre(sub, dia, dia, hoy).isNotEmpty() && dia !in sub.marcas) marcar(sub, dia, Estado.PAGADO) else sub
