package com.suscripciones.calendario

import java.io.File
import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** La app web ha calculado estos casos (herramientas.mjs): Kotlin tiene que dar lo mismo, día a día y céntimo a céntimo. */
class CobrosTest {
    private val datos = recurso("casos.json")
    private val hoy = datos["today"].dia()!!
    private val nombres = mapOf(Estado.PAGADO to "paid", Estado.PENDIENTE to "due", Estado.FALLIDO to "failed", Estado.CADUCA to "ends")

    @Test fun mismosCobrosQueLaAppWeb() {
        var vistos = 0
        datos["cases"].lista()!!.forEachIndexed { i, caso ->
            // estos casos solo traen lo que hace falta para calcular
            val subs = caso.objeto()!!["subs"].lista()!!.map { leerJson<Suscripcion>(JsonObject(it.objeto()!! + BASE))!! }
            for ((mes, esperado) in caso.objeto()!!["months"].objeto()!!) {
                assertEquals("caso $i, $mes", esperado.lista()!!.map { it.texto() }, cobrosDelMes(subs, YearMonth.parse(mes), hoy).map { "${it.clave} ${it.centimos} ${nombres[it.estado]}" })
                vistos += esperado.lista()!!.size
            }
        }
        assertTrue("solo $vistos cobros comparados", vistos > 5000)
    }
    private val BASE = analizar("""{"category":"other","look":{"color":"#000"},"remind":null}""").objeto()!!

    @Test fun mismoDinero() = datos["money"].lista()!!.forEach { val (c, texto) = it.lista()!!; assertEquals(texto.texto(), dinero(c.entero()!!)) }

    @Test fun mismasSemanas() = datos["weeks"].lista()!!.forEach { val (mes, lunes) = it.lista()!!; assertEquals(lunes.lista()!!.map { l -> l.texto() }, semanasDe(YearMonth.parse(mes.texto())).map { s -> s[0].toString() }) }

    @Test fun textos() {
        val dia = LocalDate.parse("2026-12-24")
        assertEquals(listOf("diciembre", "24 de diciembre", "jue, 24 dic", "jueves, 24 de diciembre"), listOf(nombreMes(dia), diaYMes(dia), diaFila(dia), diaLargo(dia)))
    }
}
internal fun recurso(nombre: String) = analizar(File("src/test/resources/$nombre").readText()).objeto()!!

/** Cómo se guarda un valor suelto. */
internal inline fun <reified T> enJson(valor: T): String = JSON.encodeToJsonElement(valor).texto()!!
