package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.patrimonio.Cifrador
import com.suscripciones.calendario.patrimonio.Llave
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.igual
import kotlinx.serialization.Required
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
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
private const val FORMATO = 2

/** Lo que lleva una copia. Cada parte puede faltar, y lo que falta no se toca al restaurar. */
@Serializable
data class Contenido(
    @SerialName("stamp") val sello: String, @SerialName("savedAt") @Serializable(EnMomento::class) val guardada: String,
    val subs: List<Suscripcion>? = null, @SerialName("wealth") val patrimonio: Patrimonio? = null,
    @SerialName("settings") @Serializable(AjustesSueltos::class) val ajustes: Ajustes? = null,
) {
    @Required @SerialName("format") private val formato = FORMATO
    init { require(formato in 1..FORMATO && (subs != null || patrimonio != null)) }
}
internal fun escribirContenido(c: Contenido): String = JSON.encodeToString(c)
/** null si no se entiende entera: mejor parar que guardar encima. */
internal fun leerContenido(texto: String?): Contenido? = leerJson<Contenido>(texto)?.takeIf { it.patrimonio?.cuadra != false }

enum class Parte { SUSCRIPCIONES, PATRIMONIO }

/** Siempre con milésimas, aunque sean cero: las versiones se ordenan por este texto. */
private val MOMENTO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)
internal fun momentoDe(i: Instant): String = MOMENTO.format(i)

internal const val UNICA = "caudal.json"; private const val ANTERIOR = "caudal-version-"
/** Una copia anterior, apartada antes de sustituirla. */
data class Version(val archivo: String, val guardada: String)
internal fun nombreDeVersion(guardada: String) = "$ANTERIOR${guardada}_0.json"
private val FORMA = Regex("$ANTERIOR(\\d.+Z)_\\d+\\.json")
/** null si el archivo no es una copia anterior. */
internal fun versionDe(f: Fichero): Version? = FORMA.matchEntire(f.nombre)?.let { Version(f.id, it.groupValues[1]) }
/** Cuántas versiones anteriores se conservan en Drive, además de la copia actual. */
const val VERSIONES = 10
/** Las que ya no hacen falta: todas menos las más recientes. `lista` va de la más nueva a la más antigua. */
fun sobrantes(lista: List<Version>): List<Version> = lista - lista.distinctBy { it.guardada }.take(VERSIONES).toSet()

/** Con qué se queda una parte de la copia. NADIE: los dos lados han cambiado y hay que preguntar. */
enum class Manda { AQUI, DRIVE, NADIE }
/**
 * Compara lo que hay en Drive, lo de aquí y lo último que se sabe que tenían igual (`base`).
 * `local` null: aquí no se puede leer, así que ni se sube ni se trae.
 */
internal fun <T : Any> decidir(remota: T?, local: T?, base: T?, vacio: (T) -> Boolean, iguales: (T, T) -> Boolean): Manda = when {
    local == null || remota == null || iguales(remota, local) -> Manda.AQUI
    base == null -> if (vacio(local)) Manda.DRIVE else if (vacio(remota)) Manda.AQUI else Manda.NADIE
    iguales(base, remota) -> Manda.AQUI
    iguales(base, local) -> Manda.DRIVE
    else -> Manda.NADIE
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
 * Las llaves que recuerda este aparato. `actual`: la de la contraseña; null si aún no se ha puesto o hay que volver a escribirla.
 * `viejas`: abren las versiones que aún no se han pasado a la nueva. `pendiente`: la de un cambio que no se sabe si llegó a Drive.
 */
@Serializable
data class Llaves(@SerialName("key") val actual: Llave? = null, @Required @SerialName("old") val viejas: List<Llave> = emptyList(), @SerialName("next") val pendiente: Llave? = null) {
    /** Hasta la 4.10.1 no se leían sin él. */
    @Required @SerialName("format") private val formato = 1
    val todas get() = listOfNotNull(actual, pendiente) + viejas
    /** Pasa a esta, o a ninguna, y guarda las demás. */
    fun con(nueva: Llave?) = Llaves(nueva, (viejas + listOfNotNull(actual)).filter { it !== nueva }.takeLast(5))
}
/**
 * Lo que este aparato recuerda de la copia de Drive. `base`: las suscripciones que tenía (la del patrimonio va en la Boveda).
 * `ajustes`: los que tenía este aparato la última vez; si ahora son otros, es que se han cambiado aquí.
 * `repasar`: quedan versiones por cerrar con la llave actual.
 */
@Serializable
data class Enlace(
    @SerialName("email") val correo: String, @SerialName("stamp") val sello: String? = null, val base: String? = null,
    @SerialName("savedAt") val guardada: String? = null, @Transient val llaves: Llaves = Llaves(),
    @SerialName("review") val repasar: Boolean = false,
    @SerialName("settings") @Serializable(AjustesSueltos::class) val ajustes: Ajustes? = null,
)

private const val LLAVES = "keys"
/** Las llaves van cifradas con una clave que no sale del aparato. Si no se pueden abrir, se vuelve a pedir la contraseña. */
internal fun leerEnlaceDrive(texto: String?, cifrador: Cifrador?): Enlace? {
    val o = analizar(texto).objeto()
    val llaves = o?.get(LLAVES).texto()?.let { t -> runCatching { leerJson<Llaves>(cifrador?.descifrar(Base64.getDecoder().decode(t))?.decodeToString()) }.getOrNull() }
    return leerJson<Enlace>(o)?.copy(llaves = llaves ?: Llaves())
}
internal fun escribirEnlaceDrive(e: Enlace, cifrador: Cifrador?): String {
    // si la clave del aparato falla no se escriben: mejor volver a pedir la contraseña que dejarlas a la vista
    val llaves = runCatching { cifrador?.cifrar(JSON.encodeToString(e.llaves).encodeToByteArray()) }.getOrNull() ?: return JSON.encodeToString(e)
    return JsonObject(objetoDe(e) + (LLAVES to JsonPrimitive(enBase64(llaves)))).toString()
}
