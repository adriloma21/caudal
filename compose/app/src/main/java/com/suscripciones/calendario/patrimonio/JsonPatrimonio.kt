package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.datos.Contenido
import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.escribirSubs
import com.suscripciones.calendario.datos.leerAjustes
import com.suscripciones.calendario.datos.leerSubs
import com.suscripciones.calendario.datos.ponerAjustes
import com.suscripciones.calendario.datos.dia
import com.suscripciones.calendario.datos.entero
import com.suscripciones.calendario.datos.lista
import com.suscripciones.calendario.datos.objeto
import com.suscripciones.calendario.datos.texto
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.math.BigDecimal
import java.time.Instant
import java.util.Base64

/*
 * El patrimonio, los precios y lo que se recuerda de Drive como texto, siempre para cifrarlo después.
 * Leer es estricto: todo o null. Los decimales van como texto, porque un número de JSON podría perder cifras.
 */

private const val FORMATO = 1L
/** El del patrimonio cuando lleva cuentas: una app anterior las perdería al guardar, así que mejor que no lo lea. */
private const val CON_CUENTAS = 2L
/** El del patrimonio cuando lleva traspasos, por lo mismo. Sin ellos se sigue escribiendo como antes. */
private const val CON_TRASPASOS = 3L
/** El del patrimonio cuando lleva regalos o dónde está cada cripto, por lo mismo. */
private const val CON_LUGARES = 4L
/** El del patrimonio cuando lleva dividendos, mudanzas, aportaciones, objetivos, meta o intereses: una app anterior los perdería. */
private const val CON_NOVEDADES = 5L
/** El del patrimonio cuando lleva deudas: una app anterior las perdería y daría un total que no es. */
private const val CON_DEUDAS = 6L
/**
 * El de la copia entera cuando lleva suscripciones. Hasta la 4.6.1 se escribía 1, y una app anterior borraba al guardar
 * lo que no conocía; con 2 ve que es de una versión más nueva y no la toca.
 */
private const val CON_SUBS = 2L
/** Sin decir qué ni con qué valor: esto podría acabar en un registro. */
private class Ilegible : Exception()
private fun falla(): Nothing = throw Ilegible()
private fun <T> leyendo(texto: String?, hasta: Long = FORMATO, f: (JsonObject) -> T): T? = try {
    analizar(texto).objeto()?.takeIf { it["format"].entero().let { n -> n != null && n in FORMATO..hasta } }?.let(f)
} catch (_: Ilegible) { null }

/** Puede faltar, pero si está tiene que valer. */
private fun <T : Any> JsonObject.opcional(clave: String, leer: (JsonElement) -> T?): T? = this[clave]?.let { leer(it) ?: falla() }
private fun <T : Any> JsonObject.exige(clave: String, leer: (JsonElement?) -> T?): T = leer(this[clave]) ?: falla()
private fun <T> JsonObject.cada(clave: String, leer: (JsonElement) -> T): List<T> = exige(clave) { it.lista() }.map(leer)

/** Sin exponentes y con un largo razonable: «1E+999999999» llenaría la memoria. */
private val DECIMAL = Regex("\\d{1,100}(\\.\\d{1,100})?")
private fun JsonElement?.decimal() = texto()?.takeIf(DECIMAL::matches)?.let(::BigDecimal)
private fun BigDecimal.plano() = toPlainString()
private fun JsonElement?.momento() = texto()?.takeIf { runCatching { Instant.parse(it) }.isSuccess }
private fun JsonElement?.fuente() = texto().let { t -> Fuente.entries.find { it.clave == t } }

fun escribirPatrimonio(p: Patrimonio): String = objetoDe(p).toString()
private fun objetoDe(p: Patrimonio) = buildJsonObject {
    put("format", if (p.deudas.isNotEmpty()) CON_DEUDAS else if (p.conNovedades) CON_NOVEDADES else if (p.activos.any { a -> a.operaciones.any { it.tipo == Movimiento.REGALO || it.lugar != null } }) CON_LUGARES else if (p.activos.any { a -> a.operaciones.any { it.tipo == Movimiento.ENTRADA || it.tipo == Movimiento.SALIDA } }) CON_TRASPASOS else if (p.cuentas.isEmpty()) FORMATO else CON_CUENTAS)
    if (p.cuentas.isNotEmpty()) put("accounts", JsonArray(p.cuentas.map { c -> buildJsonObject { put("id", c.id); c.banco?.let { put("bank", it) }; c.nombre?.let { put("name", it) }; put("balance", c.saldo); put("day", "${c.dia}"); c.tae?.let { put("rate", it.plano()) }
        if (c.antes.isNotEmpty()) put("past", pasados(c.antes))
    } }))
    if (p.deudas.isNotEmpty()) put("debts", JsonArray(p.deudas.map { d -> buildJsonObject { put("id", d.id); put("kind", d.tipo.clave); d.nombre?.let { put("name", it) }; put("balance", d.pendiente); put("day", "${d.dia}")
        if (d.antes.isNotEmpty()) put("past", pasados(d.antes))
    } }))
    p.meta?.let { m -> put("goal", buildJsonObject { put("amount", m.euros); m.fecha?.let { put("day", "$it") }; m.nombre?.let { put("name", it) } }) }
    put("assets", JsonArray(p.activos.map { a ->
        buildJsonObject {
            put("id", a.id); put("name", a.nombre); put("class", a.clase.clave); put("source", a.fuente.clave)
            a.codigo?.let { put("code", it) }; a.isin?.let { put("isin", it) }; a.sigla?.let { put("ticker", it) }; a.nota?.let { put("note", it) }
            a.aMano?.let { m -> put("manual", buildJsonObject { put("day", "${m.dia}"); put("price", m.precio.plano()) }) }
            if (a.dividendos.isNotEmpty()) put("dividends", JsonArray(a.dividendos.map { d -> buildJsonObject { put("id", d.id); put("day", "${d.dia}"); put("net", d.neto); put("tax", d.retencion) } }))
            if (a.mudanzas.isNotEmpty()) put("transfers", JsonArray(a.mudanzas.map { t -> buildJsonObject { put("id", t.id); put("day", "${t.dia}"); put("amount", t.cantidad.plano()); put("fee", t.comision.plano()); t.de?.let { put("from", objetoDe(it)) }; t.a?.let { put("to", objetoDe(it)) } } }))
            a.plan?.let { x -> put("plan", buildJsonObject { put("amount", x.euros); put("dayOfMonth", x.diaDelMes); put("since", "${x.desde}"); x.saltado?.let { put("skipped", "$it") } }) }
            a.objetivo?.let { put("target", it) }
            put("moves", JsonArray(a.operaciones.map { o ->
                buildJsonObject {
                    put("id", o.id); put("day", "${o.dia}"); put("kind", o.tipo.clave); put("amount", o.cantidad.plano()); put("price", o.precio.plano()); put("fee", o.comision); o.cotizado?.let { put("quoted", it.plano()) }
                    o.lugar?.let { put("place", objetoDe(it)) }
                    if (o.origen.isNotEmpty()) put("origin", JsonArray(o.origen.map { c -> buildJsonObject { put("day", "${c.dia}"); put("amount", c.cantidad.plano()); put("cost", c.coste.plano()) } }))
                }
            }))
        }
    }))
}
private fun pasados(antes: List<Saldo>) = JsonArray(antes.map { s -> buildJsonObject { put("day", "${s.dia}"); put("balance", s.saldo) } })
private fun JsonObject.pasados() = if ("past" !in this) emptyList() else cada("past") { p -> val s = p.objeto() ?: falla(); Saldo(s.exige("day") { it.dia() }, s.exige("balance") { it.natural() }) }
private fun objetoDe(l: Lugar) = buildJsonObject { put("id", l.clave); l.nombre?.let { put("name", it) } }
private fun lugarDe(o: JsonObject) = Lugar(o.exige("id") { it.texto() }, o.opcional("name") { it.texto() })
private fun JsonElement?.natural() = entero()?.takeIf { it >= 0 }
/** null si no se entiende entero o es de una versión más nueva. */
fun leerPatrimonio(texto: String?): Patrimonio? = leyendo(texto, CON_DEUDAS, ::patrimonioDe)
private fun patrimonioDe(raiz: JsonObject) = Patrimonio(raiz.cada("assets") { e ->
    val a = e.objeto() ?: falla()
    // hasta la 3.3 se guardaban como los abrevia Yahoo
    fun nombre(n: String): String { val clase = Clase.entries.find { it.clave == a["class"].texto() }; return if (clase != null && a["source"].fuente() == Fuente.YAHOO) nombreEntero(n, clase) else n }
    Activo(
        a.exige("id") { it.texto() }, nombre(a.exige("name") { it.texto() }), a.exige("class") { c -> Clase.entries.find { it.clave == c.texto() } }, a.exige("source") { it.fuente() },
        a.opcional("code") { it.texto() }, a.opcional("isin") { it.texto() }, a.opcional("ticker") { it.texto() },
        a.cada("moves") { m ->
            val o = m.objeto() ?: falla()
            val tipo = o.exige("kind") { k -> Movimiento.entries.find { it.clave == k.texto() } }
            // una entrada sin sus compras contaría como dinero nuevo
            if ((tipo == Movimiento.ENTRADA) != ("origin" in o)) falla()
            Operacion(
                o.exige("id") { it.texto() }, o.exige("day") { it.dia() }, tipo,
                o.exige("amount") { it.decimal() }, o.exige("price") { it.decimal() }, o.exige("fee") { f -> f.entero()?.takeIf { it >= 0 } }, o.opcional("quoted") { q -> q.decimal()?.takeIf { it.signum() > 0 } },
                if (tipo != Movimiento.ENTRADA) emptyList() else o.cada("origin") { e -> val c = e.objeto() ?: falla(); Origen(c.exige("day") { it.dia() }, c.exige("amount") { q -> q.decimal()?.takeIf { it.signum() > 0 } }, c.exige("cost") { it.decimal() }) }.ifEmpty { falla() },
                o.opcional("place") { it.objeto() }?.let(::lugarDe),
            )
        },
        a.opcional("manual") { it.objeto() }?.let { m -> PrecioAMano(m.exige("day") { it.dia() }, m.exige("price") { it.decimal() }) }, a.opcional("note") { it.texto() },
        if ("dividends" !in a) emptyList() else a.cada("dividends") { e -> val d = e.objeto() ?: falla(); Dividendo(d.exige("id") { it.texto() }, d.exige("day") { it.dia() }, d.exige("net") { it.natural() }, d.exige("tax") { it.natural() }) },
        if ("transfers" !in a) emptyList() else a.cada("transfers") { e ->
            val t = e.objeto() ?: falla()
            Mudanza(t.exige("id") { it.texto() }, t.exige("day") { it.dia() }, t.exige("amount") { q -> q.decimal()?.takeIf { it.signum() > 0 } }, t.opcional("from") { it.objeto() }?.let(::lugarDe), t.opcional("to") { it.objeto() }?.let(::lugarDe), t.exige("fee") { it.decimal() })
        },
        a.opcional("plan") { it.objeto() }?.let { x -> Plan(x.exige("amount") { it.natural() }, x.exige("dayOfMonth") { d -> d.entero()?.takeIf { it in 1..31 }?.toInt() }, x.exige("since") { it.dia() }, x.opcional("skipped") { it.dia() }) },
        a.opcional("target") { t -> t.entero()?.takeIf { it in 0..100 }?.toInt() },
    )
}, if ("accounts" !in raiz) emptyList() else raiz.cada("accounts") { e ->
    val c = e.objeto() ?: falla()
    Cuenta(
        c.exige("id") { it.texto() }, c.opcional("bank") { it.texto() }, c.opcional("name") { it.texto() }, c.exige("balance") { it.natural() }, c.exige("day") { it.dia() }, c.opcional("rate") { it.decimal() },
        c.pasados(),
    )
}, raiz.opcional("goal") { it.objeto() }?.let { m -> Meta(m.exige("amount") { it.natural() }, m.opcional("day") { it.dia() }, m.opcional("name") { it.texto() }) },
    if ("debts" !in raiz) emptyList() else raiz.cada("debts") { e ->
        val d = e.objeto() ?: falla()
        Deuda(d.exige("id") { it.texto() }, d.exige("kind") { k -> TipoDeuda.entries.find { it.clave == k.texto() } }, d.opcional("name") { it.texto() }, d.exige("balance") { it.natural() }, d.exige("day") { it.dia() }, d.pasados())
    })
/** Por lo que se guardaría: para BigDecimal «1E+2» y «100» no son iguales, y tras guardarlo parecería un cambio. */
internal fun igual(a: Patrimonio, b: Patrimonio) = a == b || escribirPatrimonio(a) == escribirPatrimonio(b)

fun escribirMercado(m: Mercado): String = buildJsonObject {
    fun clave(c: Clave, f: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit) = buildJsonObject { put("source", c.fuente.clave); put("code", c.codigo); f() }
    put("format", FORMATO); put("at", m.consultado)
    put("quotes", JsonArray(m.cotizaciones.map { (c, q) -> clave(c) { put("price", q.precio.plano()); put("currency", q.divisa); put("moment", q.momento); q.anterior?.let { put("previous", it.plano()) } } }))
    put("series", JsonArray(m.series.map { (c, s) -> clave(c) { put("currency", s.divisa); put("points", JsonArray(s.puntos.map { p -> buildJsonArray { add(JsonPrimitive("${p.dia}")); add(JsonPrimitive(p.precio.plano())) } })) } }))
}.toString()
fun leerMercado(texto: String?): Mercado? = leyendo(texto) { raiz ->
    fun <T> porClave(cual: String, leer: (JsonObject) -> T) = raiz.cada(cual) { e -> val o = e.objeto() ?: falla(); Clave(o.exige("source") { it.fuente() }, o.exige("code") { it.texto() }) to leer(o) }.toMap()
    Mercado(
        raiz.exige("at") { it.entero() },
        porClave("quotes") { o -> Cotizacion(o.exige("price") { it.decimal() }, o.exige("currency") { it.texto() }, o.exige("moment") { it.entero() }, o.opcional("previous") { it.decimal() }) },
        porClave("series") { o ->
            Serie(o.exige("currency") { it.texto() }, o.cada("points") { p -> val par = p.lista()?.takeIf { it.size == 2 } ?: falla(); Punto(par[0].dia() ?: falla(), par[1].decimal() ?: falla()) })
        },
    )
}

/** Lo que va dentro del sobre. Las de antes de juntarlas tienen esta misma forma, con una sola de las dos partes. */
internal fun escribirContenido(c: Contenido): String = buildJsonObject {
    // una leída de una app anterior sigue marcada como tal hasta que se junte con lo de aquí
    put("format", if (c.subs != null && !c.anterior) CON_SUBS else FORMATO); put("stamp", c.sello); put("savedAt", c.guardada)
    c.subs?.let { put("subs", escribirSubs(it)) }; c.patrimonio?.let { put("wealth", objetoDe(it)) }
    // las versiones hasta la 4.7 no los miran
    c.ajustes?.let { a -> put("settings", buildJsonObject { ponerAjustes(a) }) }
}.toString()
/** null si no se entiende entera: mejor parar que guardar encima. */
internal fun leerContenido(texto: String): Contenido? = leyendo(texto, CON_SUBS) { o ->
    val subs = o.opcional("subs") { leerSubs(it) }
    val patrimonio = o.opcional("wealth") { w -> w.objeto()?.takeIf { it["format"].entero().let { n -> n != null && n in FORMATO..CON_DEUDAS } } }?.let(::patrimonioDe)
    if (subs == null && patrimonio == null) falla()
    Contenido(o.exige("stamp") { it.texto() }, o.exige("savedAt") { it.momento() }, subs, patrimonio, o["format"].entero() == FORMATO, o["settings"].objeto()?.let(::leerAjustes))
}

/**
 * Lo que este móvil recuerda de la copia de Drive. `llave`: null si la contraseña se cambió en otro móvil y hay que volver a pedirla.
 * `viejas`: las de antes, mientras quede alguna versión anterior cifrada con ellas.
 * `pendiente`: la de un cambio de contraseña que no se sabe si llegó a Drive.
 */
data class EnlacePatrimonio(
    val llave: Llave? = null, val viejas: List<Llave> = emptyList(), val pendiente: Llave? = null,
    val sello: String? = null, val base: Patrimonio? = null, val guardada: String? = null,
)
private fun objetoDe(l: Llave) = buildJsonObject { put("salt", Base64.getEncoder().encodeToString(l.sal)); put("iterations", l.iteraciones); put("key", Base64.getEncoder().encodeToString(l.bytes)) }
private fun JsonElement?.bytes(cuantos: Int) = texto()?.let { runCatching { Base64.getDecoder().decode(it) }.getOrNull() }?.takeIf { it.size == cuantos }
private fun JsonElement?.llave() = objeto()?.let { o -> Llave(o.exige("salt") { it.bytes(SAL) }, o.exige("iterations") { n -> n.entero()?.takeIf { it in ITERACIONES } }.toInt(), o.exige("key") { it.bytes(LLAVE) }) }
internal fun escribirEnlace(e: EnlacePatrimonio): String = buildJsonObject {
    put("format", FORMATO); e.llave?.let { put("key", objetoDe(it)) }; put("old", JsonArray(e.viejas.map { objetoDe(it) })); e.pendiente?.let { put("next", objetoDe(it)) }
    e.sello?.let { put("stamp", it) }; e.base?.let { put("base", objetoDe(it)) }; e.guardada?.let { put("savedAt", it) }
}.toString()
internal fun leerEnlace(texto: String?): EnlacePatrimonio? = leyendo(texto) { o ->
    EnlacePatrimonio(
        o.opcional("key") { it.llave() }, o.cada("old") { it.llave() ?: falla() }, o.opcional("next") { it.llave() },
        o.opcional("stamp") { it.texto() }, o.opcional("base") { it.objeto() }?.let(::patrimonioDe), o.opcional("savedAt") { it.momento() },
    )
}
