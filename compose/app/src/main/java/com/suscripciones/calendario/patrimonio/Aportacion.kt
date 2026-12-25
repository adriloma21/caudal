package com.suscripciones.calendario.patrimonio

import java.time.LocalDate

/*
 * La aportación de cada mes: cuándo toca, cuándo deja de avisar y con qué se rellena la compra.
 * Aquí no se compra ni se mueve nada: solo se recuerda.
 */

/** Una compra hecha hasta estos días antes ya vale por la aportación: hay quien se adelanta. */
private const val ADELANTO = 7L

/** El día que toca en el mes de `mes`: el elegido o, si el mes no llega, el último. */
private fun enEseMes(mes: LocalDate, diaDelMes: Int): LocalDate = mes.withDayOfMonth(diaDelMes.coerceAtMost(mes.lengthOfMonth()))

/** La última fecha en la que tocaba, contando hoy. null: desde que se puso el aviso no ha tocado ninguna. */
fun ultimaAportacion(plan: Plan, hoy: LocalDate): LocalDate? =
    enEseMes(hoy, plan.diaDelMes).let { if (it <= hoy) it else enEseMes(hoy.minusMonths(1), plan.diaDelMes) }.takeIf { it >= plan.desde }

/** La siguiente, después de hoy. */
fun proximaAportacion(plan: Plan, hoy: LocalDate): LocalDate {
    val empieza = maxOf(hoy.plusDays(1), plan.desde)
    return enEseMes(empieza, plan.diaDelMes).let { if (it >= empieza) it else enEseMes(empieza.plusMonths(1), plan.diaDelMes) }
}

/** La fecha de la aportación de la que hay que avisar; null si no hay ninguna. Solo la última: las que se pasaron no se acumulan. */
fun aportacionPendiente(a: Activo, hoy: LocalDate): LocalDate? {
    val plan = a.plan ?: return null; val toca = ultimaAportacion(plan, hoy) ?: return null
    if (plan.saltado?.let { it >= toca } == true) return null
    return toca.takeUnless { a.operaciones.any { it.tipo == Movimiento.COMPRA && it.dia >= toca.minusDays(ADELANTO) } }
}

/** Las que están por apuntar, empezando por la que lleva más esperando. */
fun aportacionesPendientes(p: Patrimonio, hoy: LocalDate): List<Pair<Activo, LocalDate>> =
    p.activos.mapNotNull { a -> aportacionPendiente(a, hoy)?.let { a to it } }.sortedBy { it.second }

/** Con el aviso puesto o cambiado. Si se cambia de día, cuenta desde hoy: no avisa de fechas ya pasadas. */
fun Activo.conPlan(euros: Long, diaDelMes: Int, hoy: LocalDate): Activo =
    copy(plan = plan?.takeIf { it.diaDelMes == diaDelMes }?.copy(euros = euros) ?: Plan(euros, diaDelMes, hoy))

/**
 * La compra ya rellena: el día que tocaba, lo que se pide invertir y, si se sabe en euros, el precio de ese día.
 * La cantidad sale de dividir, cortando sin redondear, como hace el banco. Todo se puede corregir antes de guardar.
 */
fun FormularioInversion.conAportacion(euros: Long, dia: LocalDate, serie: Serie?): FormularioInversion = copy(
    dia = dia, modo = Modo.CALCULADA,
    importe = enEuros(euros).toPlainString().replace('.', ','),
    otro = precioDelDia(serie, dia)?.stripTrailingZeros()?.toPlainString()?.replace('.', ',').orEmpty(),
)
