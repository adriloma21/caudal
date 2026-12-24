package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.time.LocalDateTime
import java.time.LocalTime

/** Lo demás que calcula la app web, con suscripciones completas. */
class CompletoTest {
    private val datos = recurso("completo.json"); private val hoy = datos["today"].dia()!!
    private val grupos = datos["groups"].lista()!!.map { it.objeto()!! }
    private fun JsonElement?.subs() = leerSubs(this)!!
    private fun JsonElement?.filas() = lista()!!.map { it.lista()!!.map(::llano) }
    /** Para comparar listas mezcladas. */
    private fun llano(e: JsonElement): Any? = if (e == JsonNull) null else e.texto() ?: e.entero() ?: e.numero() ?: (e as JsonPrimitive).booleanOrNull
    private fun cadaGrupo(prueba: (String, JsonObject, List<Suscripcion>) -> Unit) = grupos.forEachIndexed { i, g -> prueba("grupo $i", g, g["subs"].subs()) }

    private fun borrador(o: JsonObject): Borrador {
        // el borrador lleva las condiciones sueltas: se leen como si fueran un tramo
        val dia = o.getValue("day"); val tramo = JsonObject((o - "kind") + mapOf("from" to dia, "anchor" to dia))
        val s = leerSub(JsonObject(o + mapOf("id" to JsonPrimitive("x"), "terms" to kotlinx.serialization.json.JsonArray(listOf(tramo)), "gaps" to kotlinx.serialization.json.JsonArray(emptyList()), "marks" to JsonObject(emptyMap()))))!!
        val tipo = when (o["kind"].texto()) { "once" -> Tipo.UNICO; "trial" -> Tipo.PRUEBA; else -> Tipo.RENUEVA }
        return Borrador(s.nombre, s.categoria, s.aspecto, s.aviso, s.tramo.centimos, s.tramo.cada, dia.dia()!!, tipo, s.tramo.reparto, s.tramo.divisa, s.cuenta, s.web, s.notas)
    }

    @Test fun cadaSuscripcion() = cadaGrupo { donde, g, subs ->
        g["each"].lista()!!.forEachIndexed { i, e ->
            val o = e.objeto()!!; val s = subs[i]; val t = s.tramo
            assertEquals("$donde $i", listOf(o["state"].texto(), o["next"].texto(), o["nextDay"].dia(), o["last"].dia(), o["expiry"].dia(), llano(o["expired"]!!), llano(o["trial"]!!), o["monthly"].numero()),
                listOf(s.situacion.clave, proximoCobro(s, hoy)?.clave, proximoDia(s, hoy), ultimoCobrado(s, hoy), caducidad(s), caducada(s, hoy), enPrueba(s, hoy), alMes(t)))
            assertEquals("$donde $i", o["texts"].lista()!!.map { it.texto() }, listOf(precio(t), coste(t), textoPeriodo(t.cada), textoFrecuencia(t.cada), textoDuracion(t.cada), t.reparto?.let { textoReparto(it, t.divisa) } ?: ""))
        }
    }

    @Test fun losCambios() = cadaGrupo { donde, g, subs ->
        val e = g["edits"].objeto()!!; val s = subs[0]; val b = borrador(g["draft"].objeto()!!); val cerca = g["near"].dia()!!; val t = s.tramo
        fun igual(clave: String, sale: Suscripcion) = assertEquals("$donde, $clave", leerSub(e[clave]!!)!!, sale)
        igual("edit", editar(s, b, hoy)); igual("editSame", editar(s, b.copy(dia = cerca), hoy)); igual("renew", renovar(s, b))
        igual("untouched", editar(s, b.copy(centimos = t.centimos, cada = t.cada, dia = cerca, tipo = t.tipo, reparto = t.reparto, divisa = t.divisa), hoy))
        igual("paused", situar(s, Situacion.PAUSADA, hoy)); igual("cancelled", situar(s, Situacion.CANCELADA, hoy)); igual("active", situar(s, Situacion.ACTIVA, hoy))
        igual("paid", marcar(s, cerca, Estado.PAGADO)); igual("unmarked", desmarcar(s, s.marcas.keys.firstOrNull() ?: cerca)); igual("settled", saldar(s, cerca, hoy))
    }

    @Test fun lasCuentas() = cadaGrupo { donde, g, subs ->
        val tope = g["budget"].entero()!!; val b = borrador(g["draft"].objeto()!!); val a = ajusteAl(subs, tope, hoy); val f = g["fit"].objeto()!!
        assertEquals(donde, g["monthly"].lista()!!.map { it.entero() }, listOf(gastoMensual(subs, hoy), gastoMensual(subs, hoy, true)))
        assertEquals(donde, listOf("spent", "left", "over", "later").map { f[it].entero() }, listOf(a.gastado, a.queda, a.pasado, a.luego))
        assertEquals(donde, g["over"].lista()!!.map { it.entero() }, listOf(excesoCon(subs, crear("nueva", b), tope, hoy), excesoCon(subs, editar(subs[0], b, hoy), tope, hoy)))
        for ((clave, mes) in listOf("spent" to null, "spentMonth" to g["month"].entero()!!.toInt())) {
            val o = g[clave].objeto()!!; val p = pagadoEn(subs, g["year"].entero()!!.toInt(), mes, hoy)
            assertEquals(donde, listOf(o["total"].entero(), o["months"].lista()!!.map { it.entero() }, o["subs"].filas(), o["categories"].filas()), listOf(p.total, p.meses, p.subs.map { listOf(it.first.id, it.second) }, p.categorias.map { listOf(it.first.clave, it.second) }))
        }
        assertEquals(donde, g["first"].entero(), primerAno(subs, hoy).toLong())
        assertEquals(donde, g["prices"].filas(), cambiosDePrecio(subs).map { listOf(it.sub.id, "${it.dia}", it.antes, it.ahora, it.moneda, it.cada.texto) })
    }

    @Test fun losAvisosConSuMismoNumeroYElWidget() = cadaGrupo { donde, g, subs ->
        assertEquals(donde, g["reminders"].filas(), planearAvisos(subs, hoy, LocalDateTime.of(2026, 12, 24, 9, 0), LocalTime.parse(g["time"].texto())).map { listOf(it.id.toLong(), "${it.cuando}", it.titulo, it.texto, it.sub, "${it.dia}", it.cobro) })
        assertEquals(donde, g["widget"].filas(), lineasWidget(subs, hoy).map { listOf(it.sub, "${it.dia}", it.nombre, it.centimos, it.pieza.clave) })
    }

    @Test fun lasMonedas() {
        val cambios = leerCambios(datos["rates"].toString())!!
        assertEquals(cambios, leerCambios(escribirCambios(cambios)))
        cadaGrupo { donde, g, subs -> assertEquals(donde, g["refreshed"].subs(), ponerAlDia(subs, cambios, hoy)) }
        for (f in datos["answers"].lista()!!) { val (texto, sale) = f.lista()!!; assertEquals(texto.texto(), if (sale == JsonNull) null else leerCambios(sale.toString()), leerRespuesta(texto.texto()!!, 5)) }
    }

    @Test fun loEscritoAMano() {
        for (f in datos["amounts"].filas()) assertEquals("«${f[0]}»", f[1], leerImporte(f[0] as String))
        for (f in datos["links"].filas()) assertEquals("«${f[0]}»", f[1], leerEnlace(f[0] as String))
        for (f in datos["searches"].filas()) assertEquals(f[1], buscarComoCancelar(f[0] as String))
        for (f in datos["customs"].filas()) assertEquals("$f", f[2], Periodo.propio(f[0] as String, Unidad.entries.first { it.clave == (f[1] as String)[0] })?.texto)
    }

    /** Lo que escribe Kotlin lo comprueba luego la app web (compose/vuelta.mjs). */
    @Test fun guardarYLeerNoCambiaNada() {
        val todas = grupos.flatMap { it["subs"].subs() }
        assertEquals(todas, leerSubs(escribirSubs(todas)))
        File("build/vuelta.json").writeText(escribirCopia("sello", "2026-12-24T10:00:00.000Z", todas))
        assertEquals(todas, leerCopia("f", File("build/vuelta.json").readText())!!.subs)
    }

    @Test fun lasVersionesQueSobran() = assertEquals(
        datos["surplus"].lista()!!.map { it.texto() }, sobrantes(datos["versions"].lista()!!.map { val o = it.objeto()!!; Version(o["file"].texto()!!, o["savedAt"].texto()!!, o["count"].entero()!!.toInt()) }).map { it.archivo })
}
