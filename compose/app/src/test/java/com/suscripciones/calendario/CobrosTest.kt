package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** La app web ha calculado estos casos (herramientas.mjs): Kotlin tiene que dar lo mismo, día a día y céntimo a céntimo. */
class CobrosTest {
    private val datos = JSONObject(javaClass.getResource("/casos.json")!!.readText())
    private val hoy = LocalDate.parse(datos.getString("today"))
    private fun JSONArray.objetos() = List(length()) { getJSONObject(it) }
    private fun JSONArray.textos() = List(length()) { getString(it) }
    private fun JSONObject.fecha(k: String) = LocalDate.parse(getString(k))
    private val nombres = mapOf(Estado.PAGADO to "paid", Estado.PENDIENTE to "due", Estado.FALLIDO to "failed", Estado.CADUCA to "ends")

    private fun leer(o: JSONObject) = Suscripcion(
        o.getString("id"), o.getString("name"), Aspecto(),
        o.getJSONArray("terms").objetos().map {
            val tipo = when (it.optString("kind")) { "once" -> Tipo.UNICO; "trial" -> Tipo.PRUEBA; else -> Tipo.RENUEVA }
            Tramo(it.fecha("from"), it.fecha("anchor"), Periodo.de(it.getString("every")), it.getLong("cents"), tipo)
        },
        o.getJSONArray("gaps").objetos().map { Pausa(it.fecha("from"), if (it.isNull("to")) null else it.fecha("to")) },
        o.getJSONObject("marks").let { m -> m.keys().asSequence().associate { LocalDate.parse(it) to if (m.getString(it) == "paid") Estado.PAGADO else Estado.FALLIDO } },
    )

    @Test fun mismosCobrosQueLaAppWeb() {
        var vistos = 0
        datos.getJSONArray("cases").objetos().forEachIndexed { i, caso ->
            val subs = caso.getJSONArray("subs").objetos().map(::leer)
            val meses = caso.getJSONObject("months")
            for (mes in meses.keys()) {
                val esperado = meses.getJSONArray(mes).textos()
                assertEquals("caso $i, $mes", esperado, cobrosDelMes(subs, YearMonth.parse(mes), hoy).map { "${it.clave} ${it.centimos} ${nombres[it.estado]}" })
                vistos += esperado.size
            }
        }
        assert(vistos > 5000) { "solo $vistos cobros comparados" }
    }

    @Test fun mismoDinero() = datos.getJSONArray("money").let { a -> repeat(a.length()) { assertEquals(a.getJSONArray(it).getString(1), dinero(a.getJSONArray(it).getLong(0))) } }

    @Test fun mismasSemanas() = datos.getJSONArray("weeks").let { a ->
        repeat(a.length()) { i -> val (mes, lunes) = a.getJSONArray(i).let { it.getString(0) to it.getJSONArray(1).textos() }; assertEquals(lunes, semanasDe(YearMonth.parse(mes)).map { it[0].toString() }) }
    }

    @Test fun textos() {
        val dia = LocalDate.parse("2026-12-24")
        assertEquals(listOf("diciembre", "24 de diciembre", "jue, 24 dic", "jueves, 24 de diciembre"), listOf(nombreMes(dia), diaYMes(dia), diaFila(dia), diaLargo(dia)))
    }
}
