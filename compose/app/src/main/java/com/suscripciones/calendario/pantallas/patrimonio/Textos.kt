package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Deuda
import com.suscripciones.calendario.patrimonio.EnEuros
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.Operacion
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.textoCantidad
import com.suscripciones.calendario.patrimonio.textoPrecio
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Lo que se ve en lugar de un importe o una cantidad con el ojo cerrado. */
const val TAPADO = "•••"

fun euros(centimos: Long, tapado: Boolean = false): String = if (tapado) TAPADO else if (centimos < 0) "-${dinero(-centimos)}" else dinero(centimos)
/** «+12,30 €», «-12,30 €», «0,00 €» */
fun eurosConSigno(centimos: Long, tapado: Boolean = false): String = if (!tapado && centimos > 0) "+${euros(centimos)}" else euros(centimos, tapado)
fun cantidadDe(n: BigDecimal, tapado: Boolean): String = if (tapado) TAPADO else textoCantidad(n)
fun precioDe(n: BigDecimal, tapado: Boolean): String = if (tapado) TAPADO else textoPrecio(n)
/** Una cantidad para dejarla escrita en un campo: sin puntos de miles, que al leerla podrían parecer decimales. */
fun escrita(n: BigDecimal): String = if (n.signum() == 0) "0" else n.stripTrailingZeros().toPlainString().replace('.', ',')

/** De tanto por uno a «+12,30 %». El signo es el de lo ya redondeado: nunca «-0,00 %». */
fun tanto(parte: Double, decimales: Int = 2, signo: Boolean = true): String {
    if (!parte.isFinite()) return "—"
    val n = BigDecimal(parte).movePointRight(2).setScale(decimales, RoundingMode.HALF_UP); val trozos = n.abs().toPlainString().split('.')
    val enteros = trozos[0].let { if (it.length < 5) it else it.reversed().chunked(3).joinToString(".").reversed() }
    return (if (!signo) "" else when (n.signum()) { 1 -> "+"; -1 -> "-"; else -> "" }) + enteros + (trozos.getOrNull(1)?.let { ",$it" } ?: "") + "\u00a0%"
}
/** Lo que pesa algo en el total. */
fun peso(parte: Double): String = if (parte > 0 && parte < .001) "<0,1\u00a0%" else tanto(parte, 1, signo = false)

/** 1 si sube, -1 si baja y 0 si se queda igual. */
fun sentido(centimos: Long?, parte: Double?): Int = centimos?.compareTo(0)?.coerceIn(-1, 1) ?: parte?.takeIf { it.isFinite() }?.compareTo(0.0)?.coerceIn(-1, 1) ?: 0
/** «+12,30 € (+4,50 %)» */
fun textoVariacion(centimos: Long?, parte: Double?, tapado: Boolean): String {
    val importe = centimos?.let { eurosConSigno(it, tapado) }; val tanto = parte?.let { tanto(it) }
    return if (importe == null) tanto.orEmpty() else if (tanto == null) importe else "$importe ($tanto)"
}
/** Lo mismo, dicho por un lector de pantalla, que se salta los signos y no ve la flecha. */
fun variacionLeida(centimos: Long?, parte: Double?, tapado: Boolean): String {
    val s = sentido(centimos, parte); if (s == 0) return "Sin cambios"
    val cuanto = listOfNotNull(centimos?.takeIf { !tapado }?.let { euros(abs(it)) }, parte?.let { tanto(abs(it), signo = false) })
    return (if (s > 0) "Ganancia" else "Pérdida") + if (cuanto.isEmpty()) "" else " de ${cuanto.joinToString(", ")}"
}
/** El cambio de hoy, en tanto por uno de lo que valía ayer. */
fun parteDeHoy(valor: Long, hoy: Long): Double? = (valor - hoy).takeIf { it > 0 }?.let { hoy.toDouble() / it }

/** Un fin de semana o un festivo no son noticia; más días, sí. */
fun atrasado(dia: LocalDate, hoy: LocalDate) = ChronoUnit.DAYS.between(dia, hoy) > 4
fun cuandoEs(dia: LocalDate, hoy: LocalDate): String = when (ChronoUnit.DAYS.between(dia, hoy)) { in Long.MIN_VALUE..0L -> "de hoy"; 1L -> "de ayer"; else -> "del ${diaCorto(dia)}${if (dia.year != hoy.year) " ${dia.year}" else ""}" }
fun textoDelPrecio(p: EnEuros, hoy: LocalDate): String = "Precio ${if (p.aMano) "que pusiste, " else ""}${cuandoEs(p.dia, hoy)}"
fun inversiones(n: Int) = if (n == 1) "1 inversión" else "$n inversiones"
fun contenidoDe(p: Patrimonio): String {
    val partes = listOfNotNull(
        inversiones(p.activos.size), p.cuentas.size.takeIf { it > 0 }?.let { if (it == 1) "1 cuenta" else "$it cuentas" }, p.deudas.size.takeIf { it > 0 }?.let { if (it == 1) "1 deuda" else "$it deudas" },
    )
    return if (partes.size == 1) partes[0] else partes.dropLast(1).joinToString(", ") + " y " + partes.last()
}

/** Lo que se pagó o se cobró, ya con la comisión, en céntimos. */
fun totalDe(o: Operacion): Long {
    val bruto = (o.cantidad * o.precio).movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
    return if (o.tipo.suma) bruto + o.comision else bruto - o.comision
}
/** Lo que costó en su día lo que llegó en un traspaso, en céntimos. */
fun costeDe(o: Operacion): Long = o.origen.fold(BigDecimal.ZERO) { s, c -> s + c.coste }.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
/** El fallo de una venta puede decir cuánto se tiene: con los importes tapados, no. */
fun falloTapado(fallo: String?, tapado: Boolean): String? = if (tapado && fallo != null && fallo.any(Char::isDigit)) "Ese día no tenías tantas." else fallo

/** Cómo se llama en las listas: lo que haya escrito la persona o, si no, qué es. */
fun nombreDe(d: Deuda): String = d.nombre ?: d.tipo.nombre

/** Se fue entera a otro fondo: ni se ganó ni se perdió nada. */
fun soloTraspasada(a: Activo) = a.operaciones.any { it.tipo == Movimiento.SALIDA } && a.operaciones.none { it.tipo == Movimiento.VENTA }
/** «Compra», «Venta», «Traspaso desde Fondo A». `otro`: el nombre del otro fondo, si está en la app. */
fun queEs(o: Operacion, otro: String?): String = when (o.tipo) {
    Movimiento.COMPRA -> "Compra"; Movimiento.VENTA -> "Venta"; Movimiento.REGALO -> "Regalo"
    Movimiento.ENTRADA -> "Traspaso desde ${otro ?: "otro fondo"}"; Movimiento.SALIDA -> "Traspaso a ${otro ?: "otro fondo"}"
}

/** «Compras y ventas», «Compras, ventas y regalos»… según lo que haya. */
fun tituloDelHistorial(ops: List<Operacion>): String {
    val partes = listOfNotNull("Compras", "ventas", "traspasos".takeIf { ops.any { it.tipo == Movimiento.ENTRADA || it.tipo == Movimiento.SALIDA } }, "regalos".takeIf { ops.any { it.tipo == Movimiento.REGALO } })
    return partes.dropLast(1).joinToString(", ") + " y " + partes.last()
}

/** Los años de los que se puede mirar qué se vendió o se regaló: desde lo primero hasta este. */
fun anosDeVentas(p: Patrimonio, hoy: LocalDate): IntRange {
    val primero = p.activos.flatMap { it.operaciones }.filter { it.tipo == Movimiento.VENTA || it.tipo == Movimiento.REGALO }.minOfOrNull { it.dia.year } ?: hoy.year
    return minOf(primero, hoy.year)..hoy.year
}

/** Una inversión o una cuenta, para decir cuál es. */
data class Cosa(val id: String, val nombre: String)
class Diferencias(val vuelven: List<Cosa>, val seVan: List<Cosa>, val cambian: List<Cosa>) { val ninguna get() = vuelven.isEmpty() && seVan.isEmpty() && cambian.isEmpty() }
/** Qué pasaría al cambiar `ahora` por `luego`. */
fun comparar(ahora: Patrimonio, luego: Patrimonio): Diferencias {
    fun cosas(p: Patrimonio): Map<Cosa, Any> = p.activos.associateBy { Cosa(it.id, it.nombre) } + p.cuentas.associateBy { Cosa(it.id, nombreDe(it)) } + p.deudas.associateBy { Cosa(it.id, nombreDe(it)) }
    val antes = cosas(ahora).entries.associate { it.key.id to it }; val despues = cosas(luego).entries.associate { it.key.id to it }
    return Diferencias(despues.filterKeys { it !in antes }.values.map { it.key }, antes.filterKeys { it !in despues }.values.map { it.key }, despues.filter { (id, e) -> antes[id]?.let { it.value != e.value } == true }.values.map { it.key })
}
