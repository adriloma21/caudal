package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Cambios
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Divisa
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Ido
import com.suscripciones.calendario.cobros.Pausa
import com.suscripciones.calendario.cobros.Persona
import com.suscripciones.calendario.cobros.Periodo
import com.suscripciones.calendario.cobros.Repaso
import com.suscripciones.calendario.cobros.Reparto
import com.suscripciones.calendario.cobros.Situacion
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.Tipo
import com.suscripciones.calendario.cobros.Tramo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import java.time.LocalDate

/*
 * El mismo formato que escribe la app web, que es el que hay en los móviles y en las copias de Drive.
 * Leer es estricto: ante algo que no se entiende se avisa, nunca se adivina.
 */

private class Ilegible(que: String) : Exception(que)
private fun falla(que: String): Nothing = throw Ilegible(que)

internal fun JsonElement?.objeto() = this as? JsonObject
internal fun JsonElement?.lista() = this as? JsonArray
internal fun JsonElement?.texto() = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
internal fun JsonElement?.numero() = (this as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull?.takeIf { it.isFinite() }
internal fun JsonElement?.entero() = numero()?.takeIf { it == Math.floor(it) && Math.abs(it) < 9e15 }?.toLong()
internal fun JsonElement?.dia() = texto()?.takeIf { it.length == 10 }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
internal fun analizar(texto: String?): JsonElement? = texto?.let { runCatching { Json.parseToJsonElement(it) }.getOrNull() }

/** Puede faltar, pero si está tiene que valer. */
private fun <T : Any> JsonObject.opcional(clave: String, leer: (JsonElement) -> T?): T? = this[clave]?.let { leer(it) ?: falla(clave) }
private fun <T : Any> JsonObject.exige(clave: String, leer: (JsonElement?) -> T?): T = leer(this[clave]) ?: falla(clave)
private fun JsonObject.puedeSerNulo(clave: String): JsonElement? = (this[clave] ?: falla(clave)).takeIf { it != JsonNull }

private val TIPOS = mapOf("once" to Tipo.UNICO, "trial" to Tipo.PRUEBA); private val MARCAS = mapOf("paid" to Estado.PAGADO, "failed" to Estado.FALLIDO)
private val CODIGO = Regex("[A-Z]{3}")

private fun leerTramo(o: JsonObject) = Tramo(
    o.exige("from") { it.dia() }, o.exige("anchor") { it.dia() }, o.exige("every") { Periodo.leer(it.texto()) }, o.exige("cents") { it.entero() },
    o.opcional("kind") { TIPOS[it.texto()] } ?: Tipo.RENUEVA,
    o.opcional("split") { it.objeto() }?.let { r -> Reparto(r.exige("total") { it.entero() }, r.opcional("people") { it.entero()?.takeIf { n -> n > 1 } }?.toInt()) },
    o.opcional("fx") { it.objeto() }?.let { f -> Divisa(f.exige("code") { it.texto()?.takeIf(CODIGO::matches) }, f.exige("cents") { it.entero() }, f.opcional("total") { it.entero() }, f.exige("rate") { it.numero()?.takeIf { n -> n > 0 } }, f.exige("day") { it.dia() }) },
)

private fun leerIdo(o: JsonObject) = Ido(o.exige("from") { it.dia() }, o.exige("to") { it.dia() })
private fun leerPersona(o: JsonObject) = Persona(
    o.exige("name") { it.texto() }, o.exige("from") { it.dia() }, o.exige("paid") { it.lista() }.map { it.dia() ?: falla("paid") }.toSet(),
)

/** null si no se entiende. */
fun leerSub(e: JsonElement): Suscripcion? = try {
    val o = e.objeto() ?: falla("sub"); val a = o.exige("look") { it.objeto() }
    Suscripcion(
        o.exige("id") { it.texto() }, o.exige("name") { it.texto() }, Aspecto(a["brand"].texto(), a["glyph"].texto(), a.exige("color") { it.texto() }),
        o.exige("terms") { it.lista()?.takeIf { l -> l.isNotEmpty() } }.map { leerTramo(it.objeto() ?: falla("term")) },
        o.exige("gaps") { it.lista() }.map { g -> val p = g.objeto() ?: falla("gap"); Pausa(p.exige("from") { it.dia() }, p.puedeSerNulo("to")?.let { it.dia() ?: falla("to") }, if (p["kind"].texto() == "cancelled") Situacion.CANCELADA else Situacion.PAUSADA) },
        o.exige("marks") { it.objeto() }.entries.associate { (dia, m) -> (JsonPrimitive(dia).dia() ?: falla("mark")) to (MARCAS[m.texto()] ?: falla("mark")) },
        o.exige("category") { c -> Categoria.entries.find { it.clave == c.texto() } }, o.puedeSerNulo("remind")?.let { it.entero()?.toInt() ?: falla("remind") },
        o.opcional("account") { it.texto() }, o.opcional("link") { it.texto() }, o.opcional("note") { it.texto() }, o.opcional("paidWith") { it.texto() },
        o.opcional("review") { it.objeto() }?.let { r -> Repaso(r.exige("day") { it.dia() }, r.exige("used") { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.booleanOrNull }) },
        o.opcional("friends") { it.lista() }.orEmpty().map { leerPersona(it.objeto() ?: falla("friend")) },
        o.opcional("mine") { (it as? JsonPrimitive)?.takeIf { v -> !v.isString }?.booleanOrNull },
        o.opcional("left") { it.lista() }.orEmpty().map { leerIdo(it.objeto() ?: falla("left")) },
    )
} catch (_: Ilegible) { null }

/** Sin decimales cuando no los hay, como en JavaScript. */
private fun cifra(n: Double): Number = if (n == Math.floor(n) && Math.abs(n) < 9e15) n.toLong() else n

fun escribirSub(s: Suscripcion): JsonObject = buildJsonObject {
    put("id", s.id); put("name", s.nombre); put("category", s.categoria.clave)
    put("look", buildJsonObject { s.aspecto.marca?.let { put("brand", it) }; s.aspecto.dibujo?.let { put("glyph", it) }; put("color", s.aspecto.color) })
    put("remind", s.aviso); s.cuenta?.let { put("account", it) }; s.web?.let { put("link", it) }; s.notas?.let { put("note", it) }; s.pago?.let { put("paidWith", it) }
    s.repaso?.let { r -> put("review", buildJsonObject { put("day", "${r.dia}"); put("used", r.usa) }) }
    put("terms", JsonArray(s.tramos.map { t ->
        buildJsonObject {
            put("from", "${t.desde}"); put("anchor", "${t.ancla}"); put("every", t.cada.texto); put("cents", t.centimos)
            when (t.tipo) { Tipo.UNICO -> put("kind", "once"); Tipo.PRUEBA -> put("kind", "trial"); Tipo.RENUEVA -> {} }
            t.reparto?.let { r -> put("split", buildJsonObject { put("total", r.total); r.personas?.let { put("people", it) } }) }
            t.divisa?.let { d -> put("fx", buildJsonObject { put("code", d.codigo); put("cents", d.centimos); d.total?.let { put("total", it) }; put("rate", cifra(d.cambio)); put("day", "${d.dia}") }) }
        }
    }))
    put("gaps", JsonArray(s.pausas.map { p -> buildJsonObject { put("kind", p.tipo.clave); put("from", "${p.desde}"); put("to", p.hasta?.toString()) } }))
    if (s.gente.isNotEmpty()) put("friends", JsonArray(s.gente.map { p -> buildJsonObject { put("name", p.nombre); put("from", "${p.desde}"); put("paid", JsonArray(p.pagados.sorted().map { JsonPrimitive("$it") })) } }))
    s.laPago?.let { put("mine", it) }
    if (s.idos.isNotEmpty()) put("left", JsonArray(s.idos.map { i -> buildJsonObject { put("from", "${i.desde}"); put("to", "${i.hasta}") } }))
    put("marks", buildJsonObject { for ((dia, e) in s.marcas) put("$dia", if (e == Estado.FALLIDO) "failed" else "paid") })
}
fun escribirSubs(subs: List<Suscripcion>) = JsonArray(subs.map(::escribirSub))
/** Todas o ninguna. */
fun leerSubs(e: JsonElement?): List<Suscripcion>? = e.lista()?.map { leerSub(it) ?: return null }

private val FECHA = Regex("""time=['"](\d{4}-\d{2}-\d{2})['"]"""); private val CAMBIO = Regex("""currency=['"]([A-Z]{3})['"]\s+rate=['"]([\d.]+)['"]""")
private fun porEuro(o: JsonObject?) = o.orEmpty().mapNotNull { (k, v) -> v.numero()?.takeIf { it > 0 }?.let { k to it } }.toMap()
/** Lee la respuesta del BCE (XML) o de Frankfurter (JSON); null si no es lo que se esperaba. */
fun leerRespuesta(texto: String, ahora: Long): Cambios? {
    if (texto.trimStart().startsWith("{")) {
        val o = analizar(texto).objeto() ?: return null
        return Cambios(o["date"].dia() ?: return null, ahora, porEuro(o["rates"].objeto())).takeIf { o["base"].texto() == "EUR" && "USD" in it.porEuro }
    }
    val dia = FECHA.find(texto)?.groupValues?.get(1)?.let { JsonPrimitive(it).dia() } ?: return null
    val cambios = CAMBIO.findAll(texto).mapNotNull { m -> m.groupValues[2].toDoubleOrNull()?.takeIf { it > 0 }?.let { m.groupValues[1] to it } }.toMap()
    return Cambios(dia, ahora, cambios).takeIf { "USD" in cambios }
}
fun leerCambios(texto: String?): Cambios? {
    val o = analizar(texto).objeto() ?: return null
    return Cambios(o["day"].dia() ?: return null, o["at"].entero() ?: return null, porEuro(o["per"].objeto())).takeIf { "USD" in it.porEuro }
}
fun escribirCambios(c: Cambios): String = buildJsonObject { put("day", "${c.dia}"); put("at", c.consultado); put("per", buildJsonObject { for ((k, v) in c.porEuro) put(k, cifra(v)) }) }.toString()
