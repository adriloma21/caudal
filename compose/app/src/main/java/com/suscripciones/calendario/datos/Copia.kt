package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.patrimonio.Cifrador
import com.suscripciones.calendario.patrimonio.EnlacePatrimonio
import com.suscripciones.calendario.patrimonio.Llave
import com.suscripciones.calendario.patrimonio.escribirEnlace
import com.suscripciones.calendario.patrimonio.leerEnlace
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.util.Base64

/** La copia que hay en Drive. `sello` cambia cada vez que se guarda. `llave`: con la que está cifrada; null si está en claro. */
data class Copia(val archivo: String, val sello: String, val guardada: String, val subs: List<Suscripcion>, val llave: Llave? = null)
/**
 * Con qué se cierran las copias de Drive. `puesto`: van cifradas, y entonces nunca se sube nada en claro.
 * `llave`: null si está puesto pero este móvil no tiene la contraseña, y hay que pedirla.
 * `viejas`: las de antes, mientras quede alguna versión cerrada con ellas. `pendiente`: la de un cambio que no se sabe si llegó a Drive.
 * `repasar`: puede quedar en Drive alguna versión anterior cerrada de otra forma, o sin cerrar.
 */
data class Candado(val puesto: Boolean = false, val llave: Llave? = null, val viejas: List<Llave> = emptyList(), val pendiente: Llave? = null, val repasar: Boolean = false) {
    val llaves get() = listOfNotNull(llave, pendiente) + viejas
    /** Pasa a esta, o a ninguna, y guarda las demás para lo que quede por repasar. */
    fun con(nueva: Llave?, puesto: Boolean = nueva != null) = Candado(puesto, nueva, (viejas + listOfNotNull(llave)).filter { it !== nueva }.takeLast(5), null, true)
}
/** Lo que este móvil recuerda de la última copia: sirve para saber quién ha cambiado desde entonces. */
data class Enlace(val correo: String, val sello: String?, val base: String?, val guardada: String?, val candado: Candado = Candado())
/** Una copia anterior, que se apartó justo antes de sustituirla. `cuantas`: 0 si va cifrada, porque el nombre del archivo está a la vista. */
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
/** Cuántas versiones anteriores se conservan en Drive, además de la copia actual. */
const val VERSIONES = 5
/** Las que ya no hacen falta: todas menos las más recientes. `lista` va de la más nueva a la más antigua. */
fun sobrantes(lista: List<Version>): List<Version> = lista - lista.distinctBy { it.guardada }.take(VERSIONES).toSet()
fun enlazar(e: Enlace, c: Copia) = e.copy(sello = c.sello, base = escribirSubs(c.subs).toString(), guardada = c.guardada)

/** Las llaves van cifradas con una clave que no sale del móvil. Si no se pueden abrir, se vuelve a pedir la contraseña. */
internal fun leerEnlaceDrive(texto: String?, cifrador: Cifrador? = null): Enlace? {
    val o = analizar(texto).objeto() ?: return null
    val claves = listOf("stamp", "base", "savedAt")
    if (claves.any { it !in o || (o[it] != JsonNull && o[it].texto() == null) }) return null
    val (sello, base, guardada) = claves.map { o[it].texto() }
    return Enlace(o["email"].texto() ?: return null, sello, base, guardada, leerCandado(o["lock"], cifrador))
}
private fun leerCandado(e: JsonElement?, cifrador: Cifrador?): Candado {
    // si hay candado pero no se entiende, está puesto: con la duda no se sube nada en claro
    val o = (e ?: return Candado()).objeto(); fun si(clave: String) = (o?.get(clave) as? JsonPrimitive)?.booleanOrNull
    val llaves = o?.get("keys").texto()?.let { t -> runCatching { leerEnlace(String(cifrador!!.descifrar(Base64.getDecoder().decode(t)))) }.getOrNull() }
    return Candado(si("on") != false, llaves?.llave, llaves?.viejas.orEmpty(), llaves?.pendiente, si("review") != false)
}
internal fun escribirEnlaceDrive(e: Enlace, cifrador: Cifrador? = null) = buildJsonObject {
    put("email", e.correo); put("stamp", e.sello); put("base", e.base); put("savedAt", e.guardada)
    val c = e.candado
    if (c != Candado()) put("lock", buildJsonObject {
        put("on", c.puesto); put("review", c.repasar)
        // si la clave del móvil falla no se escriben: mejor volver a pedir la contraseña que dejarlas a la vista
        if (c.llaves.isNotEmpty()) runCatching { cifrador!!.cifrar(escribirEnlace(EnlacePatrimonio(c.llave, c.viejas, c.pendiente)).toByteArray()) }.getOrNull()?.let { put("keys", Base64.getEncoder().encodeToString(it)) }
    })
}.toString()
