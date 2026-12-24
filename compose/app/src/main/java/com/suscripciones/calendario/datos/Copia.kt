package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Suscripcion
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** La copia que hay en Drive. `sello` cambia cada vez que se guarda. */
data class Copia(val archivo: String, val sello: String, val guardada: String, val subs: List<Suscripcion>)
/** Lo que este móvil recuerda de la última copia: sirve para saber quién ha cambiado desde entonces. */
data class Enlace(val correo: String, val sello: String?, val base: String?, val guardada: String?)
/** Una copia anterior, que se apartó justo antes de sustituirla. */
data class Version(val archivo: String, val guardada: String, val cuantas: Int)

/** null si no se entiende entera: mejor parar que guardar encima. */
fun leerCopia(archivo: String, texto: String): Copia? {
    val o = analizar(texto).objeto() ?: return null
    if (o["format"].entero() != 1L) return null
    return Copia(archivo, o["stamp"].texto() ?: return null, o["savedAt"].texto() ?: return null, leerSubs(o["subs"]) ?: return null)
}
fun escribirCopia(sello: String, guardada: String, subs: List<Suscripcion>): String =
    buildJsonObject { put("format", 1); put("stamp", sello); put("savedAt", guardada); put("subs", escribirSubs(subs)) }.toString()

enum class Decision { IGUAL, SUBIR, BAJAR, PREGUNTAR }
/**
 * Qué hacer con lo que hay a cada lado. PREGUNTAR: los dos han cambiado y solo puede decidir la persona.
 * Se comparan los datos y no el texto, porque la app web los escribía en otro orden y parecerían cambios.
 */
fun decidir(remota: Copia?, subs: List<Suscripcion>, enlace: Enlace): Decision = when {
    remota == null -> Decision.SUBIR
    remota.subs == subs -> Decision.IGUAL
    enlace.sello == null || enlace.base == null -> if (subs.isEmpty()) Decision.BAJAR else if (remota.subs.isEmpty()) Decision.SUBIR else Decision.PREGUNTAR
    remota.sello == enlace.sello -> Decision.SUBIR
    leerSubs(analizar(enlace.base)) == subs -> Decision.BAJAR
    else -> Decision.PREGUNTAR
}
class Diferencias(val vuelven: List<Suscripcion>, val seVan: List<Suscripcion>, val cambian: List<Suscripcion>)
/** Qué pasaría al cambiar `ahora` por `luego`. */
fun comparar(ahora: List<Suscripcion>, luego: List<Suscripcion>): Diferencias {
    val aqui = ahora.associateBy { it.id }; val alli = luego.map { it.id }.toSet()
    return Diferencias(luego.filter { it.id !in aqui }, ahora.filter { it.id !in alli }, luego.filter { it.id in aqui && aqui[it.id] != it })
}
/** Las que ya no hacen falta: se quedan las 10 últimas y la última de cada día, hasta 30 días. `lista` va de la más nueva a la más antigua. */
fun sobrantes(lista: List<Version>): List<Version> {
    val vistas = HashSet<String>(); val dias = HashSet<String>()
    return lista.filter { v ->
        if (!vistas.add(v.guardada)) return@filter true
        val primera = dias.size < 30 && dias.add(v.guardada.take(10))
        vistas.size > 10 && !primera
    }
}
fun enlazar(correo: String, c: Copia) = Enlace(correo, c.sello, escribirSubs(c.subs).toString(), c.guardada)

internal fun leerEnlaceDrive(texto: String?): Enlace? {
    val o = analizar(texto).objeto() ?: return null
    val claves = listOf("stamp", "base", "savedAt")
    if (claves.any { it !in o || (o[it] != JsonNull && o[it].texto() == null) }) return null
    val (sello, base, guardada) = claves.map { o[it].texto() }
    return Enlace(o["email"].texto() ?: return null, sello, base, guardada)
}
internal fun escribirEnlaceDrive(e: Enlace) = buildJsonObject { put("email", e.correo); put("stamp", e.sello); put("base", e.base); put("savedAt", e.guardada) }.toString()
