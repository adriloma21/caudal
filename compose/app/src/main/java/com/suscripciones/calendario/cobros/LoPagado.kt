package com.suscripciones.calendario.cobros

import java.time.LocalDate

/** Lo que dice la ficha sobre una sola suscripción. Sin `total`, aún no hay pagos. Sin `ahorro`, quitarla no ahorra nada. */
data class LoPagado(val total: String?, val detalle: String, val ahorro: String?)

fun loPagadoDe(sub: Suscripcion, hoy: LocalDate): LoPagado {
    // también lo que se marcó como pagado antes de su día
    val hasta = sub.marcas.keys.fold(hoy) { a, b -> maxOf(a, b) }
    val pagos = cobrosEntre(sub, sub.tramos[0].desde, hasta, hoy).filter { it.estado == Estado.PAGADO }
    val detalle = if (pagos.isEmpty()) "Todavía no hay ningún pago apuntado."
        else if (pagos.size == 1) "Un pago, el ${largo(pagos[0].dia, hoy)}" else "En ${pagos.size} pagos, desde el ${largo(pagos[0].dia, hoy)}"
    val t = sub.tramo
    val ahorro = if (sub.situacion != Situacion.ACTIVA || t.tipo == Tipo.UNICO) null else {
        val alAno = (if (t.divisa != null) "unos " else "") + dinero(Math.round(alAno(t))) + " al año" + if (t.cada.meses > 12) " de media" else ""
        "${if (enPrueba(sub, hoy)) "Si la cancelas antes del primer cobro" else "Si la das de baja"}, te ahorras $alAno."
    }
    return LoPagado(pagos.takeIf { it.isNotEmpty() }?.let { l -> dinero(l.sumOf { it.centimos }) }, detalle, ahorro)
}
