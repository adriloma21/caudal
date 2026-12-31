@file:UseSerializers(EnDia::class, EnHora::class)

package com.suscripciones.calendario.datos

import com.suscripciones.calendario.cobros.Cambios
import com.suscripciones.calendario.cobros.HORA
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.patrimonio.Cifrador
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.UseSerializers
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.encodeToJsonElement
import java.time.LocalDate
import java.time.LocalTime

@Serializable
enum class Tema { @SerialName("auto") SISTEMA, @SerialName("light") CLARO, @SerialName("dark") OSCURO }
const val REPASO_CADA = 3

/**
 * Lo que se elige en la app y va en la copia. `hora`: la de los avisos. `tope`: al mes, en céntimos. `bloqueo`: pedir huella o PIN al abrir.
 * `avisarSaldos`: recordar cada mes que se pongan al día los bancos. `repasoCada`: meses entre repasos de las suscripciones, 0 si no se quiere.
 */
@Serializable
data class Ajustes(
    @SerialName("theme") val tema: Tema = Tema.SISTEMA, @SerialName("time") val hora: LocalTime = HORA, @SerialName("budget") val tope: Long? = null,
    @SerialName("lock") val bloqueo: Boolean = false, @SerialName("balanceReminder") val avisarSaldos: Boolean = true,
    @SerialName("reviewEvery") val repasoCada: Int = REPASO_CADA,
)
/** Lo que no se entienda se queda como viene de fábrica, sin perder lo demás: un tema desconocido no debe quitar el bloqueo. */
internal object AjustesSueltos : JsonTransformingSerializer<Ajustes>(Ajustes.serializer()) {
    override fun transformDeserialize(element: JsonElement) = JsonObject(element.objeto().orEmpty().filter { (clave, valor) -> leerJson<Ajustes>(JsonObject(mapOf(clave to valor))) != null })
}
/** `repasoDesde`: desde cuándo se cuentan los repasos. Lo aplazado (la última vez que se dijo «ahora no») es solo de este aparato. */
@Serializable
data class Datos(
    @Transient val subs: List<Suscripcion> = emptyList(), @Transient val ajustes: Ajustes = Ajustes(),
    @SerialName("balanceSnoozed") val saldosAplazados: LocalDate? = null, @SerialName("reviewSince") val repasoDesde: LocalDate? = null,
    @SerialName("reviewSnoozed") val repasoAplazado: LocalDate? = null,
)
/** `danados`: había algo que no se entiende y se ha dejado aparte. */
class Lectura(val datos: Datos, val danados: Boolean)

/** Lo mínimo que hace falta del almacén del móvil, para poder probarlo. */
interface Caja { fun leer(clave: String): String?; fun escribir(clave: String, valor: String?): Boolean }

/** `cifrador`: para las llaves de la copia de Drive, que no se guardan a la vista. */
class Almacen(private val caja: Caja, private val cifrador: Cifrador? = null) {
    /** Todavía no se ha guardado nada en este móvil. */
    val sinEstrenar get() = caja.leer(DATOS) == null
    /** Si algo guardado no se entiende, lo deja aparte antes de seguir, para no perderlo al guardar. */
    fun leer(ahora: Long = System.currentTimeMillis()): Lectura = entender().also { if (it.danados) caja.escribir("$DATOS-damaged-$ahora", caja.leer(DATOS)) }
    /** Para los avisos y el widget: lo que se entienda, sin apartar nada. Null si la app aún no ha guardado. */
    fun mirar(): Datos? = if (sinEstrenar) null else entender().datos
    /** Todo va en el mismo objeto. */
    private fun entender(): Lectura {
        val texto = caja.leer(DATOS)?.takeIf { it.isNotEmpty() } ?: return Lectura(Datos(), false)
        val o = analizar(texto).objeto(); val lista = o?.get(SUBS).lista(); val subs = lista.orEmpty().mapNotNull { leerJson<Suscripcion>(it) }
        return Lectura((leerJson<Datos>(o) ?: Datos()).copy(subs = subs, ajustes = o?.let { JSON.decodeFromJsonElement(AjustesSueltos, it) } ?: Ajustes()), subs.size != lista?.size)
    }
    fun guardar(d: Datos): Boolean = caja.escribir(DATOS, JsonObject(objetoDe(d) + objetoDe(d.ajustes) + (SUBS to JSON.encodeToJsonElement(d.subs))).toString())

    var cambios: Cambios?
        get() = leerJson(caja.leer(CAMBIOS))
        set(c) { caja.escribir(CAMBIOS, c?.let { JSON.encodeToString(it) }) }
    /** Lo que este móvil recuerda de la copia de Drive. */
    var enlace: Enlace?
        get() = leerEnlaceDrive(caja.leer(ENLACE), cifrador)
        set(e) { caja.escribir(ENLACE, e?.let { escribirEnlaceDrive(it, cifrador) }) }

    private companion object { const val DATOS = "data"; const val SUBS = "subs"; const val CAMBIOS = "rates"; const val ENLACE = "backup" }
}
