package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.cobros.HojaExcel
import com.suscripciones.calendario.cobros.alfabeto
import com.suscripciones.calendario.cobros.empaquetar
import com.suscripciones.calendario.pantallas.patrimonio.queEs
import com.suscripciones.calendario.pantallas.patrimonio.totalDe

/** Si hay algo que poner en el archivo. Los saldos de los bancos no van. */
fun hayQueExportar(p: Patrimonio) = p.activos.any { it.operaciones.isNotEmpty() || it.dividendos.isNotEmpty() }

/** Compras, ventas y dividendos, de lo más reciente a lo más antiguo. */
fun hojasDelPatrimonio(p: Patrimonio): List<HojaExcel> {
    val porNombre = p.activos.sortedWith { a, b -> alfabeto.compare(a.nombre, b.nombre) }
    val movimientos = porNombre.flatMap { a -> enOrden(a.operaciones).map { a to it } }.sortedByDescending { it.second.dia }
    val anos = movimientos.filter { it.second.tipo == Movimiento.VENTA }.map { it.second.dia.year }.distinct()
    val ventas = anos.flatMap { ventasDe(p, it) }.sortedWith { a, b -> b.dia.compareTo(a.dia).takeIf { it != 0 } ?: alfabeto.compare(a.activo.nombre, b.activo.nombre) }
    val dividendos = porNombre.flatMap { a -> a.dividendos.map { a to it } }.sortedByDescending { it.second.dia }
    return listOf(
        HojaExcel("Compras y ventas", listOf("Fecha" to 12, "Inversión" to 44, "Clase" to 9, "Movimiento" to 34, "Cantidad" to 16, "Precio por unidad (€)" to 22, "Comisión" to 12, "Importe" to 14, "Dónde está" to 18, "ISIN" to 16), movimientos.map { (a, o) ->
            // un traspaso son dos operaciones con el mismo id: el otro fondo es el que tiene la pareja
            val otro = if (o.tipo == Movimiento.ENTRADA || o.tipo == Movimiento.SALIDA) p.activos.find { x -> x.id != a.id && x.operaciones.any { it.id == o.id } }?.nombre else null
            listOf(o.dia, a.nombre, a.clase.nombre, queEs(o, otro), o.cantidad, o.visto, o.comision, totalDe(o), o.lugar?.let(::nombreDe), a.isin)
        }),
        HojaExcel("Ganado al vender", listOf("Fecha" to 12, "Inversión" to 44, "Cantidad vendida" to 18, "Cobrado" to 14, "Había costado" to 16, "Ganancia o pérdida" to 20, "ISIN" to 16), ventas.map {
            listOf(it.dia, it.activo.nombre, it.cantidad, it.cobrado, it.coste, it.ganancia, it.activo.isin)
        }),
        HojaExcel("Dividendos", listOf("Fecha" to 12, "Inversión" to 44, "Te llegó" to 14, "Retención" to 12, "Antes de la retención" to 22, "ISIN" to 16), dividendos.map { (a, d) ->
            listOf(d.dia, a.nombre, d.neto, d.retencion, d.neto + d.retencion, a.isin)
        }),
    )
}

fun libroDelPatrimonio(p: Patrimonio): ByteArray = empaquetar(hojasDelPatrimonio(p))
