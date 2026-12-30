package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.patrimonio.Cifrador
import com.suscripciones.calendario.patrimonio.EnlacePatrimonio
import com.suscripciones.calendario.patrimonio.Llave
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.escribirEnlace
import com.suscripciones.calendario.patrimonio.igual
import com.suscripciones.calendario.patrimonio.leerEnlace
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Base64

/*
 * La copia de seguridad: una sola, con las suscripciones, el patrimonio y los ajustes, y siempre cifrada con una contraseña.
 * Es el mismo texto en Drive y en un archivo guardado a mano.
 */

/** Con qué tipo se guarda el archivo. */
const val TIPO_COPIA = "application/octet-stream"
/** Una copia de verdad no llega a esto; un archivo mayor no es una. */
const val TOPE_COPIA = 20 * 1024 * 1024
/** Lo que lleva una copia. Cada parte puede faltar (las de antes traían una sola), y lo que falta no se toca al restaurar. */
data class Contenido(val sello: String, val guardada: String, val subs: List<Suscripcion>?, val patrimonio: Patrimonio?, val anterior: Boolean = false, val ajustes: Ajustes? = null)

/** Lo que las apps anteriores a la 4.6 no conocen y borran al guardar. */
internal val Suscripcion.tieneLoNuevo get() = pago != null || repaso != null || gente.isNotEmpty() || laPago != null || idos.isNotEmpty()

/**
 * Lo de una copia escrita por una app anterior, sin perder lo de aquí: un dato que no trae ninguna de sus suscripciones
 * es que no lo conoce, así que en cada una se queda el que hubiera.
 */
internal fun Contenido.sinPerder(aqui: List<Suscripcion>): Contenido {
    val suyas = subs?.takeIf { anterior } ?: return this
    val mias = aqui.associateBy { it.id }
    val sinPago = suyas.all { it.pago == null }; val sinRepaso = suyas.all { it.repaso == null }
    val sinGente = suyas.all { it.gente.isEmpty() }; val sinQuien = suyas.all { it.laPago == null }; val sinIdos = suyas.all { it.idos.isEmpty() }
    return copy(subs = suyas.map { s ->
        val m = mias[s.id] ?: return@map s
        s.copy(
            pago = if (sinPago) m.pago else s.pago, repaso = if (sinRepaso) m.repaso else s.repaso,
            gente = if (sinGente) m.gente else s.gente, laPago = if (sinQuien) m.laPago else s.laPago, idos = if (sinIdos) m.idos else s.idos,
        )
    })
}

enum class Parte { SUSCRIPCIONES, PATRIMONIO }

/** Siempre con milésimas, aunque sean cero: las versiones se ordenan por este texto. */
private val MOMENTO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)
internal fun momentoDe(i: Instant): String = MOMENTO.format(i)

internal const val UNICA = "caudal.json"; internal const val UNICA_ANTERIOR = "caudal-version-"
/** Los archivos principales de antes de juntarlas. El patrimonio primero: su contraseña es la que se queda. */
internal val ANTIGUAS = listOf("patrimonio.json" to Parte.PATRIMONIO, "suscripciones.json" to Parte.SUSCRIPCIONES)

/** Qué traía una copia anterior. */
enum class Trae { TODO, SUSCRIPCIONES, PATRIMONIO }
/** Una copia anterior, apartada antes de sustituirla. `antigua`: es el archivo principal de antes de juntarlas. */
data class Version(val archivo: String, val guardada: String, val trae: Trae, val antigua: Boolean = false)

private val ANTERIORES = listOf(UNICA_ANTERIOR to Trae.TODO, "version-" to Trae.SUSCRIPCIONES, "patrimonio-version-" to Trae.PATRIMONIO)
    .map { (comienzo, trae) -> Regex("${Regex.escape(comienzo)}(.+)_\\d+\\.json") to trae }
/** null si el archivo no es una copia anterior. */
internal fun versionDe(f: Fichero): Version? {
    ANTIGUAS.find { it.first == f.nombre }?.let { return Version(f.id, f.cambiado.orEmpty(), if (it.second == Parte.PATRIMONIO) Trae.PATRIMONIO else Trae.SUSCRIPCIONES, true) }
    for ((forma, trae) in ANTERIORES) {
        val guardada = forma.matchEntire(f.nombre)?.groupValues?.get(1) ?: continue
        return if (runCatching { Instant.parse(guardada) }.isSuccess) Version(f.id, guardada, trae) else null
    }
    return null
}
/** Cuántas versiones anteriores se conservan en Drive, además de la copia actual. */
const val VERSIONES = 10
/** Las que ya no hacen falta: todas menos las más recientes. `lista` va de la más nueva a la más antigua. */
fun sobrantes(lista: List<Version>): List<Version> = lista - lista.distinctBy { it.guardada }.take(VERSIONES).toSet()

enum class Decision { IGUAL, SUBIR, BAJAR, PREGUNTAR }
/**
 * Qué hacer con una parte según lo que hay en Drive, lo de aquí y lo último que se sabe que tenían igual (`base`).
 * `local` null: aquí no se puede leer, así que ni se sube ni se trae. PREGUNTAR: los dos han cambiado.
 */
internal fun <T : Any> decidir(remota: T?, local: T?, base: T?, vacio: (T) -> Boolean, iguales: (T, T) -> Boolean): Decision = when {
    local == null -> Decision.IGUAL
    remota == null -> Decision.SUBIR
    iguales(remota, local) -> Decision.IGUAL
    base == null -> if (vacio(local)) Decision.BAJAR else if (vacio(remota)) Decision.SUBIR else Decision.PREGUNTAR
    iguales(base, remota) -> Decision.SUBIR
    iguales(base, local) -> Decision.BAJAR
    else -> Decision.PREGUNTAR
}
internal fun mismos(a: Patrimonio?, b: Patrimonio?) = if (a == null || b == null) a == b else igual(a, b)
/** Sin mirar los ajustes: que cambien no merece apartar una versión. */
internal fun mismo(a: Contenido, b: Contenido) = a.subs == b.subs && mismos(a.patrimonio, b.patrimonio)

class Diferencias(val vuelven: List<Suscripcion>, val seVan: List<Suscripcion>, val cambian: List<Suscripcion>)
/** Qué pasaría al cambiar `ahora` por `luego`. */
fun comparar(ahora: List<Suscripcion>, luego: List<Suscripcion>): Diferencias {
    val aqui = ahora.associateBy { it.id }; val alli = luego.map { it.id }.toSet()
    return Diferencias(luego.filter { it.id !in aqui }, ahora.filter { it.id !in alli }, luego.filter { it.id in aqui && aqui[it.id] != it })
}

/**
 * Lo que este aparato recuerda de la copia de Drive. `base`: las suscripciones que tenía (la del patrimonio va en la Boveda).
 * `llave`: la de la contraseña; null si aún no se ha puesto o hay que volver a escribirla.
 * `viejas`: otras que se recuerdan, para abrir copias de antes. `pendiente`: la de un cambio que no se sabe si llegó a Drive.
 * `ajustes`: los que tenía este aparato la última vez; si ahora son otros, es que se han cambiado aquí.
 * `sinAntiguas`: se sigue adelante aunque alguna copia de antes no se pueda abrir. `repasar`: quedan versiones por cerrar con `llave`.
 */
data class Enlace(
    val correo: String, val sello: String? = null, val base: String? = null, val guardada: String? = null,
    val llave: Llave? = null, val viejas: List<Llave> = emptyList(), val pendiente: Llave? = null,
    val sinAntiguas: Boolean = false, val repasar: Boolean = false, val ajustes: Ajustes? = null,
) {
    val llaves get() = listOfNotNull(llave, pendiente) + viejas
    /** Pasa a esta llave, o a ninguna, y guarda las demás. */
    fun con(nueva: Llave?) = copy(llave = nueva, viejas = (viejas + listOfNotNull(llave)).filter { it !== nueva }.takeLast(5), pendiente = null)
}

private fun bien(texto: String?) = analizar(texto).objeto()
private fun abrirLlaves(cifradas: String?, cifrador: Cifrador?): EnlacePatrimonio? =
    cifradas?.let { t -> runCatching { leerEnlace(String(cifrador!!.descifrar(Base64.getDecoder().decode(t)))) }.getOrNull() }

/** Las llaves van cifradas con una clave que no sale del aparato. Si no se pueden abrir, se vuelve a pedir la contraseña. */
internal fun leerEnlaceDrive(texto: String?, cifrador: Cifrador? = null): Enlace? {
    val o = bien(texto) ?: return null
    fun si(clave: String) = (o[clave] as? JsonPrimitive)?.booleanOrNull == true
    val llaves = abrirLlaves(o["keys"].texto(), cifrador)
    return Enlace(o["email"].texto() ?: return null, o["stamp"].texto(), o["base"].texto(), o["savedAt"].texto(), llaves?.llave, llaves?.viejas.orEmpty(), llaves?.pendiente, si("skip"), si("review"), o["settings"].objeto()?.let(::leerAjustes))
}
/** Lo que guardaban hasta la 4.0, cuando la copia era solo de las suscripciones. */
internal fun leerEnlaceAntiguo(texto: String?, cifrador: Cifrador? = null): Enlace? {
    val o = bien(texto) ?: return null
    val claves = listOf("stamp", "base", "savedAt")
    if (claves.any { it !in o || (o[it] != JsonNull && o[it].texto() == null) }) return null
    val (_, base, guardada) = claves.map { o[it].texto() }
    val llaves = abrirLlaves((o["lock"] as JsonElement?).objeto()?.get("keys").texto(), cifrador)
    return Enlace(o["email"].texto() ?: return null, null, base, guardada, llaves?.llave, llaves?.viejas.orEmpty(), llaves?.pendiente)
}
internal fun escribirEnlaceDrive(e: Enlace, cifrador: Cifrador? = null) = buildJsonObject {
    put("email", e.correo); put("stamp", e.sello); put("base", e.base); put("savedAt", e.guardada)
    if (e.sinAntiguas) put("skip", true)
    if (e.repasar) put("review", true)
    e.ajustes?.let { a -> put("settings", buildJsonObject { ponerAjustes(a) }) }
    // si la clave del aparato falla no se escriben: mejor volver a pedir la contraseña que dejarlas a la vista
    if (e.llaves.isNotEmpty()) runCatching { cifrador!!.cifrar(escribirEnlace(EnlacePatrimonio(e.llave, e.viejas, e.pendiente)).toByteArray()) }.getOrNull()?.let { put("keys", Base64.getEncoder().encodeToString(it)) }
}.toString()
