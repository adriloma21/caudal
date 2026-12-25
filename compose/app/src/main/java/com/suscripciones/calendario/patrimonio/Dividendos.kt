package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.cobros.leerImporte
import java.time.LocalDate

/*
 * Los dividendos e intereses cobrados por una inversión. Cuentan en la rentabilidad: en la ganancia «en total» (aquí)
 * y en el «al año» (ver flujosDe en Cuentas). `ganancia` sigue siendo solo lo que vale menos lo que costó.
 */

/** Lo que ha llegado en dividendos, en céntimos. */
val Posicion.dividendos: Long get() = activo.dividendos.sumOf { it.neto }
val Posicion.gananciaConDividendos: Long? get() = ganancia?.plus(dividendos)
val Posicion.rentabilidadConDividendos: Double? get() = gananciaConDividendos?.takeIf { puesto > 0 }?.let { it.toDouble() / puesto }

/** Como en el resto del resumen, solo cuentan las inversiones que aún se tienen y tienen precio. */
val Resumen.dividendos: Long get() = abiertas.filter { it.valor != null }.sumOf { it.dividendos }
val Resumen.gananciaConDividendos: Long get() = ganancia + dividendos
val Resumen.rentabilidadConDividendos: Double? get() = if (puesto > 0) gananciaConDividendos.toDouble() / puesto else null

/** Cómo está lo escrito en el formulario. `dividendo`: null mientras haya algún fallo. */
class VistaDividendo(val falloDia: String?, val falloNeto: String?, val falloRetencion: String?, val dividendo: Dividendo?)

/**
 * `antes`: el que se está corrigiendo. `tapado`: con los importes ocultos no se escriben los que había,
 * así que un campo en blanco los deja como estaban.
 */
fun vistaDividendo(a: Activo, dia: LocalDate, neto: String, retencion: String, hoy: LocalDate, id: String, antes: Dividendo? = null, tapado: Boolean = false): VistaDividendo {
    val primera = a.operaciones.minOfOrNull { o -> o.origen.minOfOrNull { it.dia } ?: o.dia }
    val falloDia = when {
        dia > hoy -> "Ese día aún no ha llegado."
        primera != null && dia < primera -> "Ese día aún no la tenías."
        else -> null
    }
    val guardado = antes?.takeIf { tapado }
    val llega = if (neto.isBlank()) guardado?.neto else leerImporte(neto)
    val quitado = if (retencion.isBlank()) guardado?.retencion ?: 0L else leerSaldo(retencion)
    return VistaDividendo(
        falloDia,
        if (llega == null) "Escribe lo que te llegó, por ejemplo 12,50" else null,
        if (quitado == null) "Escribe la retención, por ejemplo 2,40, o déjala en blanco" else null,
        if (falloDia != null || llega == null || quitado == null) null else Dividendo(id, dia, llega, quitado),
    )
}

/** Lo apunta o, si ya había uno con su `id`, lo cambia. */
fun conDividendo(p: Patrimonio, activo: String, d: Dividendo): Patrimonio =
    p.copy(activos = p.activos.map { a -> if (a.id != activo) a else a.copy(dividendos = if (a.dividendos.any { it.id == d.id }) a.dividendos.map { if (it.id == d.id) d else it } else a.dividendos + d) })
fun sinDividendo(p: Patrimonio, activo: String, id: String): Patrimonio =
    p.copy(activos = p.activos.map { a -> if (a.id != activo) a else a.copy(dividendos = a.dividendos.filter { it.id != id }) })

/** Lo cobrado en un año por una inversión, en céntimos. `cobros`: cuántas veces. */
data class CobradoDe(val activo: Activo, val neto: Long, val retencion: Long, val cobros: Int)
/** Lo cobrado ese año, de la inversión que más dio a la que menos. */
fun dividendosDe(p: Patrimonio, ano: Int): List<CobradoDe> = p.activos.mapNotNull { a ->
    a.dividendos.filter { it.dia.year == ano }.takeIf { it.isNotEmpty() }?.let { l -> CobradoDe(a, l.sumOf { it.neto }, l.sumOf { it.retencion }, l.size) }
}.sortedByDescending { it.neto }

/** El primer año con algún dividendo apuntado; null si no hay ninguno. */
fun primerAnoConDividendos(p: Patrimonio): Int? = p.activos.flatMap { it.dividendos }.minOfOrNull { it.dia.year }
