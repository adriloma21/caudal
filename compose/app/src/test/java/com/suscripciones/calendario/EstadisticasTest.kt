package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import org.junit.Assert.assertEquals
import org.junit.Test

/** Lo que enseña la app web en las estadísticas y al poner un tope. */
class EstadisticasTest {
    private val datos = recurso("estadisticas.json"); private val completo = recurso("completo.json"); private val hoy = completo["today"].dia()!!
    private val grupos = completo["groups"].lista()!!.map { leerJson<List<Suscripcion>>(it.objeto()!!["subs"])!! }

    @Test fun mismasEstadisticas() = datos["stats"].lista()!!.forEachIndexed { n, e ->
        val o = e.objeto()!!; val subs = grupos[o["group"].entero()!!.toInt()]; val ano = o["year"].entero()!!.toInt(); val mes = o["month"].entero()?.toInt()
        val v = estadisticasDe(subs, ano, mes, hoy); val cambios = lineasDeCambios(subs, hoy); val donde = "$n: $ano, mes $mes"
        val texto = listOf("$ano", v.total, v.rotulo) + (if (v.barras.isEmpty()) emptyList() else listOf(v.maximo) + v.barras.map { it.letra } + "Ver todo el año") +
            (v.vacio?.let(::listOf) ?: (listOf("Por categoría") + v.categorias.flatMap { listOf(it.first.nombre, it.second) } + "Por suscripción" + v.subs.flatMap { listOf(it.first.nombre, it.second) })) + "Cambios de precio" +
            if (cambios.isEmpty()) listOf("Ninguna ha cambiado de precio. Cuando una suba, edita su importe y quedará apuntado aquí.") else cambios.flatMap { listOf(it.sub.nombre, it.precios, it.desde, it.sentido, it.porcentaje) }
        assertEquals(donde, o["text"].lista()!!.map { it.texto() }, texto)
        assertEquals(donde, o["arrows"].lista()!!.map { (it as JsonPrimitive).boolean }, listOf(v.hayAntes, v.hayDespues))
        val barras = o["bars"].lista()!!.map { it.lista()!! }
        assertEquals(donde, barras.map { listOf(it[0].texto(), (it[2] as JsonPrimitive).boolean, (it[5] as JsonPrimitive).boolean) }, v.barras.map { listOf(it.texto, it.llego, it.lleno == 0f) })
        barras.zip(v.barras).forEach { (w, b) -> assertEquals(donde, w[1].numero()!!, b.lleno * 100.0, .001) }
    }

    @Test fun mismoTope() = datos["budgets"].lista()!!.forEach { e ->
        val o = e.objeto()!!; val tope = o["budget"].entero(); val escrito = o["amount"]?.texto() ?: topeEscrito(tope)
        assertEquals(o["start"].texto(), topeEscrito(tope))
        val mal = (o["tried"] as JsonPrimitive).boolean && leerImporte(escrito) == null
        assertEquals(o["text"].lista()!!.map { it.texto() }, listOf("€", "al mes") + listOfNotNull("Escribe un importe, por ejemplo 50".takeIf { mal }, notaDelTope(o["spent"].entero()!!), "Guardar tope", "Quitar tope".takeIf { tope != null }))
    }
}
